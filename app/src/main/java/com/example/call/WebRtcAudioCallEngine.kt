package com.example.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.data.remote.IceCandidateDoc
import com.example.domain.model.CallSignalingConfig
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

/**
 * Real Android WebRTC audio peer engine backed by io.getstream:stream-webrtc-android
 * and Firestore SDP + trickle ICE signaling.
 */
class WebRtcAudioCallEngine(
    context: Context,
    private val onLocalSdpCreated: (type: SessionDescription.Type, sdp: String) -> Unit,
    private val onLocalIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.IceConnectionState) -> Unit,
    private val onError: (String) -> Unit,
    private val onRelayCandidateDiscovered: (Boolean) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private val iceLock = Any()
    private var remoteDescriptionApplied = false
    private val pendingRemoteIce = mutableListOf<IceCandidate>()
    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var disposed = false

    fun start(isCaller: Boolean) {
        if (disposed) return
        try {
            configureAudioRouting(speakerOn = false)
            ensureFactoryInitialized()
            val rtcFactory = factory ?: return

            val specs = CallSignalingConfig.buildIceServerSpecs()
            val iceServers = specs.map { spec ->
                val builder = PeerConnection.IceServer.builder(spec.urls)
                if (spec.username.isNotBlank()) builder.setUsername(spec.username)
                if (spec.password.isNotBlank()) builder.setPassword(spec.password)
                builder.createIceServer()
            }
            Log.i(
                TAG,
                "Starting WebRTC PeerConnection with ${iceServers.size} ICE entries (turnRelay=${CallSignalingConfig.hasTurnRelay()}, turnIncomplete=${CallSignalingConfig.isTurnPartiallyConfigured()})"
            )

            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                iceTransportsType = PeerConnection.IceTransportsType.ALL
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }

            peerConnection = rtcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    if (newState != null && !disposed) {
                        onConnectionStateChanged(newState)
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !disposed) {
                        if (candidate.sdp.contains("typ relay", ignoreCase = true)) {
                            onRelayCandidateDiscovered(true)
                        }
                        onLocalIceCandidate(
                            candidate.sdpMid ?: "audio",
                            candidate.sdpMLineIndex,
                            candidate.sdp
                        )
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) = Unit
                override fun onRemoveStream(stream: MediaStream?) = Unit
                override fun onDataChannel(dataChannel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    receiver?.track()?.setEnabled(true)
                }
            })

            if (peerConnection == null) {
                onError("Unable to initialize WebRTC PeerConnection")
                return
            }

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            }
            audioSource = rtcFactory.createAudioSource(audioConstraints)
            localAudioTrack = rtcFactory.createAudioTrack("ARDAMSa0", audioSource)?.apply {
                setEnabled(true)
                peerConnection?.addTrack(this, listOf("ARDAMS"))
            }

            if (isCaller) {
                createOffer()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed starting WebRTC audio engine", t)
            onError(t.message ?: "WebRTC initialization failed")
        }
    }

    private fun createOffer() {
        val pc = peerConnection ?: return
        val sdpConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        pc.createOffer(object : SimpleSdpObserver("createOffer") {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null || disposed) return
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer") {
                    override fun onSetSuccess() {
                        if (!disposed) onLocalSdpCreated(sdp.type, sdp.description)
                    }
                    override fun onSetFailure(err: String?) {
                        if (!disposed) onError("Offer SDP error: ${err.orEmpty()}")
                    }
                }, sdp)
            }

            override fun onCreateFailure(err: String?) {
                if (!disposed) onError("Create offer failed: ${err.orEmpty()}")
            }
        }, sdpConstraints)
    }

    fun applyRemoteOfferAndCreateAnswer(offerSdp: String) {
        val pc = peerConnection ?: return
        synchronized(iceLock) {
            if (remoteDescriptionApplied || disposed || offerSdp.isBlank()) return
        }
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
            override fun onSetSuccess() {
                if (disposed) return
                flushPendingIce()
                val answerConstraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                }
                pc.createAnswer(object : SimpleSdpObserver("createAnswer") {
                    override fun onCreateSuccess(answerSdp: SessionDescription?) {
                        if (answerSdp == null || disposed) return
                        pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer") {
                            override fun onSetSuccess() {
                                if (!disposed) onLocalSdpCreated(answerSdp.type, answerSdp.description)
                            }
                            override fun onSetFailure(err: String?) {
                                if (!disposed) onError("Answer SDP error: ${err.orEmpty()}")
                            }
                        }, answerSdp)
                    }

                    override fun onCreateFailure(err: String?) {
                        if (!disposed) onError("Create answer failed: ${err.orEmpty()}")
                    }
                }, answerConstraints)
            }

            override fun onSetFailure(err: String?) {
                if (!disposed) onError("Remote offer error: ${err.orEmpty()}")
            }
        }, remoteOffer)
    }

    fun applyRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        synchronized(iceLock) {
            if (remoteDescriptionApplied || disposed || answerSdp.isBlank()) return
        }
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
            override fun onSetSuccess() {
                if (disposed) return
                flushPendingIce()
            }

            override fun onSetFailure(err: String?) {
                if (!disposed) onError("Remote answer error: ${err.orEmpty()}")
            }
        }, remoteAnswer)
    }

    fun addRemoteIceCandidate(doc: IceCandidateDoc) {
        if (disposed || doc.candidate.isBlank()) return
        val ice = IceCandidate(doc.sdpMid.ifBlank { "audio" }, doc.sdpMLineIndex.toInt(), doc.candidate)
        val pc = synchronized(iceLock) {
            val currentPc = peerConnection
            if (currentPc != null && remoteDescriptionApplied) {
                currentPc
            } else {
                pendingRemoteIce.add(ice)
                null
            }
        }
        pc?.addIceCandidate(ice)
    }

    private fun flushPendingIce() {
        val toFlush: List<IceCandidate>
        val pc: PeerConnection?
        synchronized(iceLock) {
            remoteDescriptionApplied = true
            pc = peerConnection
            if (pc == null || pendingRemoteIce.isEmpty()) return
            toFlush = pendingRemoteIce.toList()
            pendingRemoteIce.clear()
        }
        toFlush.forEach { pc?.addIceCandidate(it) }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setSpeakerphone(speakerOn: Boolean) {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    am.setCommunicationDevice(device)
                } else if (!speakerOn) {
                    am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = speakerOn
            }
        } catch (_: Throwable) {
        }
    }

    fun dispose() {
        if (disposed) return
        disposed = true
        try {
            localAudioTrack?.setEnabled(false)
            localAudioTrack?.dispose()
        } catch (_: Throwable) {
        }
        try {
            audioSource?.dispose()
        } catch (_: Throwable) {
        }
        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Throwable) {
        }
        try {
            factory?.dispose()
        } catch (_: Throwable) {
        }
        restoreAudioRouting()
        synchronized(iceLock) {
            remoteDescriptionApplied = false
            pendingRemoteIce.clear()
        }
        localAudioTrack = null
        audioSource = null
        peerConnection = null
        factory = null
    }

    private fun ensureFactoryInitialized() {
        if (!factoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            factoryInitialized = true
        }
        if (factory == null) {
            factory = PeerConnectionFactory.builder().createPeerConnectionFactory()
        }
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        try {
            val am = audioManager ?: return
            if (previousAudioMode == null) previousAudioMode = am.mode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            localAudioTrack?.setEnabled(false)
                        }
                    }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && previousSpeakerphone == null) {
                @Suppress("DEPRECATION")
                previousSpeakerphone = am.isSpeakerphoneOn
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphone(speakerOn)
        } catch (_: Throwable) {
        }
    }

    private fun restoreAudioRouting() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                previousSpeakerphone?.let { am.isSpeakerphoneOn = it }
            }
            previousAudioMode?.let { am.mode = it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Throwable) {
        }
    }

    private open class SimpleSdpObserver(private val tag: String) : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(err: String?) {
            Log.w(TAG, "$tag create failure: $err")
        }

        override fun onSetFailure(err: String?) {
            Log.w(TAG, "$tag set failure: $err")
        }
    }

    companion object {
        private const val TAG = "WebRtcAudioCallEngine"
        @Volatile
        private var factoryInitialized = false
    }
}
