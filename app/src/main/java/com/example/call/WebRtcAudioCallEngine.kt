package com.example.call

import android.content.Context
import android.media.AudioManager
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
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var remoteDescriptionApplied = false
    private val pendingRemoteIce = mutableListOf<IceCandidate>()
    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null
    private var disposed = false

    fun start(isCaller: Boolean) {
        if (disposed) return
        try {
            configureAudioRouting(speakerOn = false)
            ensureFactoryInitialized()
            val rtcFactory = factory ?: return

            val iceServers = buildList {
                add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
                add(PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer())
                val turnUrl = CallSignalingConfig.configuredTurnUrl()
                if (turnUrl.isNotBlank()) {
                    val builder = PeerConnection.IceServer.builder(turnUrl)
                    val user = CallSignalingConfig.configuredTurnUsername()
                    val pass = CallSignalingConfig.configuredTurnPassword()
                    if (user.isNotBlank()) builder.setUsername(user)
                    if (pass.isNotBlank()) builder.setPassword(pass)
                    add(builder.createIceServer())
                }
            }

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
        if (remoteDescriptionApplied || disposed || offerSdp.isBlank()) return
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer") {
            override fun onSetSuccess() {
                if (disposed) return
                remoteDescriptionApplied = true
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
        if (remoteDescriptionApplied || disposed || answerSdp.isBlank()) return
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer") {
            override fun onSetSuccess() {
                if (disposed) return
                remoteDescriptionApplied = true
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
        val pc = peerConnection
        if (pc != null && remoteDescriptionApplied) {
            pc.addIceCandidate(ice)
        } else {
            pendingRemoteIce.add(ice)
        }
    }

    private fun flushPendingIce() {
        val pc = peerConnection ?: return
        if (pendingRemoteIce.isEmpty()) return
        pendingRemoteIce.forEach { pc.addIceCandidate(it) }
        pendingRemoteIce.clear()
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setSpeakerphone(speakerOn: Boolean) {
        try {
            audioManager?.isSpeakerphoneOn = speakerOn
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
        localAudioTrack = null
        audioSource = null
        peerConnection = null
        factory = null
        pendingRemoteIce.clear()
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
            if (previousSpeakerphone == null) previousSpeakerphone = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = speakerOn
        } catch (_: Throwable) {
        }
    }

    private fun restoreAudioRouting() {
        try {
            val am = audioManager ?: return
            previousAudioMode?.let { am.mode = it }
            previousSpeakerphone?.let { am.isSpeakerphoneOn = it }
        } catch (_: Throwable) {
        }
    }

    private open class SimpleSdpObserver(private val tag: String) : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(p0: String?) {
            Log.w(TAG, "$tag create failure: $p0")
        }

        override fun onSetFailure(p0: String?) {
            Log.w(TAG, "$tag set failure: $p0")
        }
    }

    companion object {
        private const val TAG = "WebRtcAudioCallEngine"
        @Volatile
        private var factoryInitialized = false
    }
}
