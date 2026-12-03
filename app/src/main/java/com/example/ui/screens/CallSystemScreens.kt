package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.call.WebRtcAudioCallEngine
import com.example.data.remote.CallSessionDoc
import com.example.data.remote.IceCandidateDoc
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.webrtc.PeerConnection
import org.webrtc.SessionDescription
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun CallScreen(
    peerId: String,
    peerName: String,
    direction: CallDirection,
    state: ClubUiState,
    callIdArg: String = "",
    isFirebaseAvailable: Boolean = false,
    observeCallSession: (String) -> Flow<CallSessionDoc?> = { flowOf(null) },
    observeCallIceCandidates: (String) -> Flow<List<IceCandidateDoc>> = { flowOf(emptyList()) },
    onCreateCallSession: (callId: String, calleeId: String, callerName: String, calleeName: String, sdpOffer: String?) -> Unit = { _, _, _, _, _ -> },
    onUpdateCallOffer: (callId: String, sdpOffer: String) -> Unit = { _, _ -> },
    onAnswerCallSession: (callId: String, sdpAnswer: String) -> Unit = { _, _ -> },
    onSendIceCandidate: (callId: String, participantUids: List<String>, sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit = { _, _, _, _, _ -> },
    onUpdateCallStatus: (callId: String, status: String, endReason: String?) -> Unit = { _, _, _ -> },
    onLogCallRecord: (peerId: String, peerName: String, direction: CallDirection, status: CallStatus, durationSec: Int, error: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isAr = state.language == AppLanguage.AR
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(false) }
    val legacySignalingReady = remember { CallSignalingConfig.isConfigured() }
    val firestoreSignalingReady = remember(isFirebaseAvailable, state.cloudAuthUid) {
        CallSignalingConfig.isFirestoreSignalingReady(isFirebaseAvailable, state.cloudAuthUid)
    }
    val signalingReady = firestoreSignalingReady || legacySignalingReady
    var acceptedIncoming by remember(direction) { mutableStateOf(direction == CallDirection.OUTGOING) }
    var callStatus by remember(direction) {
        mutableStateOf(if (direction == CallDirection.INCOMING) CallStatus.RINGING else CallStatus.CONNECTING)
    }
    var loggedOutcome by remember { mutableStateOf(false) }
    var callError by remember { mutableStateOf<String?>(null) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var sessionCreated by remember { mutableStateOf(false) }

    val activeCallId = remember(callIdArg, peerId) {
        callIdArg.ifBlank { "call_${System.currentTimeMillis()}_${(100..999).random()}" }
    }
    val myUid = state.cloudAuthUid ?: state.currentUser?.id.orEmpty()
    val myName = state.remotePublicProfile?.username ?: state.currentUser?.username ?: "Player"

    var rtcEngine by remember { mutableStateOf<WebRtcAudioCallEngine?>(null) }
    val processedIceIds = remember(activeCallId) { mutableSetOf<String>() }
    var turnRelayCandidateSeen by remember(activeCallId) { mutableStateOf(false) }
    var iceDisconnectedSince by remember(activeCallId) { mutableStateOf<Long?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
    }

    val remoteSession by remember(activeCallId, firestoreSignalingReady) {
        if (firestoreSignalingReady) observeCallSession(activeCallId) else flowOf(null)
    }.collectAsState(initial = null)

    val remoteIceCandidates by remember(activeCallId, firestoreSignalingReady) {
        if (firestoreSignalingReady) observeCallIceCandidates(activeCallId) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    // Honest missing-signaling fallback (used when offline/Robolectric without signaling)
    LaunchedEffect(peerId, direction, hasMicPermission, signalingReady) {
        if (direction == CallDirection.OUTGOING && hasMicPermission && !signalingReady && !loggedOutcome) {
            callStatus = CallStatus.FAILED_NO_SIGNALING
            loggedOutcome = true
            onLogCallRecord(
                peerId,
                peerName,
                direction,
                CallStatus.FAILED_NO_SIGNALING,
                0,
                "Missing WebRTC Signaling WSS URL and TURN Server credentials."
            )
        }
    }

    // Start Firestore call_sessions + WebRTC audio engine when ready
    LaunchedEffect(activeCallId, hasMicPermission, acceptedIncoming, firestoreSignalingReady) {
        if (!firestoreSignalingReady || !hasMicPermission || !acceptedIncoming) return@LaunchedEffect
        if (rtcEngine != null) return@LaunchedEffect

        if (direction == CallDirection.OUTGOING && !sessionCreated) {
            sessionCreated = true
            callStatus = CallStatus.RINGING
            onCreateCallSession(activeCallId, peerId, myName, peerName, null)
        } else if (direction == CallDirection.INCOMING) {
            callStatus = CallStatus.CONNECTING
        }

        val engine = WebRtcAudioCallEngine(
            context = context,
            onLocalSdpCreated = { type, sdp ->
                mainHandler.post {
                    when (type) {
                        SessionDescription.Type.OFFER -> onUpdateCallOffer(activeCallId, sdp)
                        SessionDescription.Type.ANSWER -> onAnswerCallSession(activeCallId, sdp)
                        else -> Unit
                    }
                }
            },
            onLocalIceCandidate = { sdpMid, sdpMLineIndex, candidate ->
                mainHandler.post {
                    onSendIceCandidate(activeCallId, listOf(myUid, peerId), sdpMid, sdpMLineIndex, candidate)
                }
            },
            onConnectionStateChanged = { iceState ->
                mainHandler.post {
                    when (iceState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            iceDisconnectedSince = null
                            callStatus = CallStatus.CONNECTED
                            callError = null
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            if (callStatus == CallStatus.CONNECTED || callStatus == CallStatus.CONNECTING) {
                                if (iceDisconnectedSince == null) {
                                    iceDisconnectedSince = System.currentTimeMillis()
                                }
                                callStatus = CallStatus.CONNECTING
                            }
                        }
                        PeerConnection.IceConnectionState.FAILED,
                        PeerConnection.IceConnectionState.CLOSED -> {
                            iceDisconnectedSince = null
                            callError = if (CallSignalingConfig.hasTurnRelay()) {
                                if (isAr) "تعذر استمرار اتصال الصوت عبر الشبكة." else "Peer audio ICE connection failed."
                            } else {
                                if (isAr) {
                                    "فشل اتصال الصوت عبر الشبكة (قد تتطلب الشبكة إعداد TURN كامل)."
                                } else {
                                    "Peer audio ICE connection failed (strict NAT may require complete TURN relay credentials)."
                                }
                            }
                            callStatus = CallStatus.ENDED
                            if (!loggedOutcome) {
                                loggedOutcome = true
                                onLogCallRecord(peerId, peerName, direction, CallStatus.ENDED, elapsedSec, callError.orEmpty())
                            }
                            onUpdateCallStatus(activeCallId, "ENDED", "ICE $iceState")
                        }
                        else -> Unit
                    }
                }
            },
            onError = { err ->
                mainHandler.post {
                    callError = err
                }
            },
            onRelayCandidateDiscovered = { detected ->
                if (detected) {
                    mainHandler.post { turnRelayCandidateSeen = true }
                }
            }
        )
        rtcEngine = engine
        engine.start(isCaller = (direction == CallDirection.OUTGOING))
    }

    // Apply remote SDP Offer/Answer and remote hangup status
    LaunchedEffect(
        remoteSession?.sdpOffer,
        remoteSession?.sdpAnswer,
        remoteSession?.status,
        rtcEngine,
        acceptedIncoming
    ) {
        val sess = remoteSession ?: return@LaunchedEffect
        val engine = rtcEngine
        if (direction == CallDirection.OUTGOING && !sess.sdpAnswer.isNullOrBlank() && engine != null) {
            engine.applyRemoteAnswer(sess.sdpAnswer)
        }
        if (direction == CallDirection.INCOMING && acceptedIncoming && !sess.sdpOffer.isNullOrBlank() && engine != null) {
            engine.applyRemoteOfferAndCreateAnswer(sess.sdpOffer)
        }
        when (sess.status) {
            "ANSWERED" -> if (callStatus == CallStatus.RINGING) callStatus = CallStatus.CONNECTING
            "REJECTED" -> {
                callStatus = CallStatus.REJECTED
                if (!loggedOutcome) {
                    loggedOutcome = true
                    onLogCallRecord(peerId, peerName, direction, CallStatus.REJECTED, elapsedSec, sess.endReason.orEmpty())
                }
                rtcEngine?.dispose()
                rtcEngine = null
            }
            "ENDED", "MISSED" -> {
                val finalStatus = if (sess.status == "MISSED") CallStatus.MISSED else CallStatus.ENDED
                callStatus = finalStatus
                if (!loggedOutcome) {
                    loggedOutcome = true
                    onLogCallRecord(peerId, peerName, direction, finalStatus, elapsedSec, sess.endReason.orEmpty())
                }
                rtcEngine?.dispose()
                rtcEngine = null
            }
        }
    }

    // Apply remote trickle ICE candidates
    LaunchedEffect(remoteIceCandidates, rtcEngine) {
        val engine = rtcEngine ?: return@LaunchedEffect
        remoteIceCandidates.forEach { doc ->
            val key = doc.id.ifBlank { "${doc.senderId}_${doc.candidate.hashCode()}" }
            if (doc.senderId != myUid && processedIceIds.add(key)) {
                engine.addRemoteIceCandidate(doc)
            }
        }
    }

    // Sync mute / speaker toggle with active engine
    LaunchedEffect(isMuted, rtcEngine) {
        rtcEngine?.setMuted(isMuted)
    }
    LaunchedEffect(isSpeaker, rtcEngine) {
        rtcEngine?.setSpeakerphone(isSpeaker)
    }

    // 45s timeout for unanswered outgoing RINGING call
    LaunchedEffect(activeCallId, direction, callStatus, firestoreSignalingReady) {
        if (firestoreSignalingReady && direction == CallDirection.OUTGOING && callStatus == CallStatus.RINGING) {
            delay(45_000L)
            if (callStatus == CallStatus.RINGING) {
                callStatus = CallStatus.MISSED
                if (!loggedOutcome) {
                    loggedOutcome = true
                    onLogCallRecord(peerId, peerName, direction, CallStatus.MISSED, 0, "No answer")
                }
                onUpdateCallStatus(activeCallId, "MISSED", "No answer timeout")
                rtcEngine?.dispose()
                rtcEngine = null
            }
        }
    }

    // 12s recovery grace window after transient ICE DISCONNECTED
    LaunchedEffect(iceDisconnectedSince, activeCallId) {
        val since = iceDisconnectedSince ?: return@LaunchedEffect
        delay(12_000L)
        if (iceDisconnectedSince == since && callStatus == CallStatus.CONNECTING) {
            callError = if (isAr) "انقطع اتصال الصوت ولم تعد الشبكة خلال 12 ثانية." else "Audio connection interrupted and could not recover."
            callStatus = CallStatus.ENDED
            if (!loggedOutcome) {
                loggedOutcome = true
                onLogCallRecord(peerId, peerName, direction, CallStatus.ENDED, elapsedSec, callError.orEmpty())
            }
            if (firestoreSignalingReady) {
                onUpdateCallStatus(activeCallId, "ENDED", "ICE disconnect timeout")
            }
            rtcEngine?.dispose()
            rtcEngine = null
        }
    }

    // Live call duration timer
    LaunchedEffect(callStatus) {
        if (callStatus == CallStatus.CONNECTED) {
            while (callStatus == CallStatus.CONNECTED) {
                delay(1_000L)
                elapsedSec += 1
            }
        }
    }

    DisposableEffect(activeCallId) {
        onDispose {
            rtcEngine?.dispose()
            rtcEngine = null
            if (firestoreSignalingReady && !loggedOutcome && (sessionCreated || acceptedIncoming)) {
                onUpdateCallStatus(activeCallId, "ENDED", "Hangup")
            }
        }
    }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp)
                .testTag("voice_call_screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            SubScreenTopBar(
                title = if (isAr) "نظام الاتصال الصوتي" else "Voice Call",
                onBack = {
                    if (firestoreSignalingReady && !loggedOutcome) {
                        val endStatus = if (direction == CallDirection.INCOMING && !acceptedIncoming) "REJECTED" else "ENDED"
                        onUpdateCallStatus(activeCallId, endStatus, "Hangup")
                        loggedOutcome = true
                        onLogCallRecord(peerId, peerName, direction, CallStatus.ENDED, elapsedSec, "")
                    }
                    rtcEngine?.dispose()
                    rtcEngine = null
                    onBack()
                }
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = peerName.take(3).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(peerName, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                StatusBadge(
                    text = if (callStatus == CallStatus.CONNECTED) {
                        val mm = elapsedSec / 60
                        val ss = elapsedSec % 60
                        "${if (isAr) callStatus.titleAr else callStatus.titleEn} • %02d:%02d".format(Locale.US, mm, ss)
                    } else {
                        if (isAr) callStatus.titleAr else callStatus.titleEn
                    },
                    color = when (callStatus) {
                        CallStatus.CONNECTED -> EmeraldWin
                        CallStatus.FAILED_NO_SIGNALING, CallStatus.REJECTED, CallStatus.MISSED -> CrimsonAlert
                        else -> AmberGold
                    }
                )

                if (firestoreSignalingReady) {
                    when {
                        CallSignalingConfig.hasTurnRelay() -> {
                            StatusBadge(
                                text = when {
                                    turnRelayCandidateSeen && isAr -> "WebRTC • مرحّل Metered TURN نشط"
                                    turnRelayCandidateSeen -> "WebRTC • Metered TURN Relay Active"
                                    isAr -> "WebRTC عبر Firestore + Metered TURN"
                                    else -> "WebRTC • Firestore + Metered TURN (UDP/TCP/TLS)"
                                },
                                color = if (turnRelayCandidateSeen) EmeraldWin else ElectricCyan,
                                modifier = Modifier.testTag("call_turn_relay_badge")
                            )
                        }
                        CallSignalingConfig.isTurnPartiallyConfigured() -> {
                            StatusBadge(
                                text = if (isAr) {
                                    "إعدادات TURN غير مكتملة — تحقق من URL والبيانات"
                                } else {
                                    "TURN Incomplete • Set URL, Username & Password"
                                },
                                color = AmberGold,
                                modifier = Modifier.testTag("call_stun_p2p_badge")
                            )
                        }
                        else -> {
                            StatusBadge(
                                text = if (isAr) {
                                    "WebRTC P2P عبر Firestore + STUN (TURN غير مهيأ)"
                                } else {
                                    "WebRTC P2P • Firestore + STUN (TURN not configured)"
                                },
                                color = ElectricCyan,
                                modifier = Modifier.testTag("call_stun_p2p_badge")
                            )
                        }
                    }
                }

                val signalingDiagState = remember(isFirebaseAvailable, state.cloudAuthUid) {
                    CallSignalingConfig.signalingState(isFirebaseAvailable, state.cloudAuthUid)
                }
                val turnDiagState = remember { CallSignalingConfig.turnState() }
                GlassCard(
                    accentColor = when {
                        signalingDiagState == SignalingTransportState.FIRESTORE_READY && turnDiagState == TurnConfigurationState.CONFIGURED -> EmeraldWin
                        signalingDiagState == SignalingTransportState.FIREBASE_UNAVAILABLE -> CrimsonAlert
                        else -> AmberGold
                    },
                    modifier = Modifier.fillMaxWidth().testTag("call_webrtc_diagnostics_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isAr) "تشخيص شبكة WebRTC والإشارة" else "WebRTC & Network Diagnostics",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAr) "ناقل الإشارة" else "Signaling Transport",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when (signalingDiagState) {
                                    SignalingTransportState.FIRESTORE_READY -> if (isAr) "Firestore جاهز" else "FIRESTORE_READY"
                                    SignalingTransportState.SIGN_IN_REQUIRED -> if (isAr) "يتطلب تسجيل Google" else "SIGN_IN_REQUIRED"
                                    SignalingTransportState.FIREBASE_UNAVAILABLE -> if (isAr) "Firebase غير متاح" else "FIREBASE_UNAVAILABLE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (signalingDiagState) {
                                    SignalingTransportState.FIRESTORE_READY -> EmeraldWin
                                    SignalingTransportState.SIGN_IN_REQUIRED -> AmberGold
                                    SignalingTransportState.FIREBASE_UNAVAILABLE -> CrimsonAlert
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAr) "حالة مرحّل TURN" else "TURN Relay State",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when (turnDiagState) {
                                    TurnConfigurationState.CONFIGURED -> if (isAr) "مهيأ" else "CONFIGURED"
                                    TurnConfigurationState.INCOMPLETE -> if (isAr) "غير مكتمل" else "INCOMPLETE"
                                    TurnConfigurationState.NOT_CONFIGURED -> if (isAr) "غير مهيأ (P2P STUN)" else "NOT_CONFIGURED"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (turnDiagState) {
                                    TurnConfigurationState.CONFIGURED -> EmeraldWin
                                    TurnConfigurationState.INCOMPLETE -> AmberGold
                                    TurnConfigurationState.NOT_CONFIGURED -> CrimsonAlert
                                }
                            )
                        }
                        if (turnDiagState != TurnConfigurationState.CONFIGURED) {
                            Text(
                                text = if (isAr) {
                                    "تحذير NAT: بدون بيانات TURN الكاملة قد تفشل المكالمات عبر شبكات الجوال/NAT الصارمة."
                                } else {
                                    "Strict NAT Warning: P2P STUN calls can fail on carrier/symmetric NAT without full TURN credentials."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold
                            )
                        }
                    }
                }

                if (!callError.isNullOrBlank()) {
                    Text(
                        text = callError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                }

                if (!hasMicPermission) {
                    GlassCard(accentColor = AmberGold) {
                        Text(
                            text = if (isAr) "يتطلب الاتصال الصوتي إذن الميكروفون (RECORD_AUDIO)." else "Voice calling requires Microphone permission (RECORD_AUDIO).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("grant_call_mic_btn")
                        ) {
                            Text(if (isAr) "منح إذن الميكروفون" else "Grant Microphone Permission")
                        }
                    }
                }

                if (!signalingReady) {
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("call_signaling_missing_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isAr) "يتطلب خادم إشارة WebRTC و TURN" else "External WebRTC Signaling & TURN Required",
                                style = MaterialTheme.typography.titleSmall,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAr)
                                    "لا يقوم التطبيق بمحاكاة مكالمة وهمية. لإجراء اتصال صوتي حي بين جهازين يلزم تهيئة عنوان خادم WebRTC WSS وخادم TURN."
                                else
                                    "Audio calls are never faked locally. Live cross-device voice calls require configuring an external WebRTC Signaling WSS server and TURN relay.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Bottom Call Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier.size(56.dp).testTag("call_mute_btn")
                    ) {
                        Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Mute")
                    }
                    FilledTonalIconButton(
                        onClick = { isSpeaker = !isSpeaker },
                        modifier = Modifier.size(56.dp).testTag("call_speaker_btn")
                    ) {
                        Icon(if (isSpeaker) Icons.Default.VolumeUp else Icons.Default.Hearing, contentDescription = "Speaker")
                    }
                }

                if (direction == CallDirection.INCOMING && callStatus == CallStatus.RINGING && !acceptedIncoming) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                if (!hasMicPermission) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (!signalingReady) {
                                    callStatus = CallStatus.FAILED_NO_SIGNALING
                                    onLogCallRecord(peerId, peerName, direction, CallStatus.FAILED_NO_SIGNALING, 0, "Missing WebRTC Signaling WSS")
                                } else {
                                    acceptedIncoming = true
                                    callStatus = CallStatus.CONNECTING
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldWin, contentColor = PureWhite),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp).testTag("call_accept_btn")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "رد" else "Accept")
                        }
                        Button(
                            onClick = {
                                callStatus = CallStatus.REJECTED
                                if (firestoreSignalingReady) {
                                    onUpdateCallStatus(activeCallId, "REJECTED", "Declined")
                                }
                                loggedOutcome = true
                                onLogCallRecord(peerId, peerName, direction, CallStatus.REJECTED, 0, "")
                                onBack()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = PureWhite),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 52.dp).testTag("call_reject_btn")
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAr) "رفض" else "Decline")
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            if (firestoreSignalingReady) {
                                onUpdateCallStatus(activeCallId, "ENDED", "Hangup")
                            }
                            if (!loggedOutcome) {
                                loggedOutcome = true
                                onLogCallRecord(peerId, peerName, direction, if (callStatus == CallStatus.CONNECTED) CallStatus.ENDED else callStatus, elapsedSec, callError.orEmpty())
                            }
                            rtcEngine?.dispose()
                            rtcEngine = null
                            onBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = PureWhite),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("call_end_btn")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isAr) "إنهاء وإغلاق" else "End Call")
                    }
                }
            }
        }
    }
}

@Composable
fun CallHistoryScreen(
    state: ClubUiState,
    onRetryCall: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isAr = state.language == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()
    val fmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    EsportsScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("call_history_screen")
        ) {
            SubScreenTopBar(
                title = if (isAr) "سجل المكالمات الصوتية" else "Voice Call History",
                onBack = onBack
            )
            if (state.callHistory.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    EmptyStateBox(
                        icon = Icons.Default.Call,
                        message = if (isAr) "لا توجد مكالمات مسجلة حتى الآن" else "No voice calls recorded yet"
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.callHistory, key = { it.id }) { rec ->
                        val peerId = if (rec.callerId == me) rec.receiverId else rec.callerId
                        GlassCard(
                            accentColor = when (rec.status) {
                                CallStatus.CONNECTED, CallStatus.ENDED -> EmeraldWin
                                CallStatus.MISSED, CallStatus.REJECTED, CallStatus.FAILED_NO_SIGNALING -> CrimsonAlert
                                else -> AmberGold
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (rec.direction == CallDirection.OUTGOING) Icons.Default.CallMade else Icons.Default.CallReceived,
                                        contentDescription = null,
                                        tint = if (rec.status == CallStatus.FAILED_NO_SIGNALING || rec.status == CallStatus.MISSED) CrimsonAlert else EmeraldWin
                                    )
                                    Column {
                                        Text(rec.peerName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            text = "${if (isAr) rec.status.titleAr else rec.status.titleEn} • ${fmt.format(Date(rec.startedAt))}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (rec.errorMessage.isNotBlank()) {
                                            Text(rec.errorMessage, style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onRetryCall(peerId, rec.peerName) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Retry Call", tint = ElectricCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
