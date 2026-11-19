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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun CallScreen(
    peerId: String,
    peerName: String,
    direction: CallDirection,
    state: ClubUiState,
    onLogCallRecord: (peerId: String, peerName: String, direction: CallDirection, status: CallStatus, error: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isAr = state.language == AppLanguage.AR

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(false) }
    val signalingReady = remember { CallSignalingConfig.isConfigured() }
    var callStatus by remember { mutableStateOf(if (direction == CallDirection.INCOMING) CallStatus.RINGING else CallStatus.CONNECTING) }
    var loggedOutcome by remember { mutableStateOf(false) }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
    }

    LaunchedEffect(peerId, direction, hasMicPermission, signalingReady) {
        if (direction == CallDirection.OUTGOING && hasMicPermission && !signalingReady && !loggedOutcome) {
            callStatus = CallStatus.FAILED_NO_SIGNALING
            loggedOutcome = true
            onLogCallRecord(
                peerId,
                peerName,
                direction,
                CallStatus.FAILED_NO_SIGNALING,
                "Missing WebRTC Signaling WSS URL and TURN Server credentials."
            )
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
                onBack = onBack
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
                    text = if (isAr) callStatus.titleAr else callStatus.titleEn,
                    color = when (callStatus) {
                        CallStatus.CONNECTED -> EmeraldWin
                        CallStatus.FAILED_NO_SIGNALING, CallStatus.REJECTED, CallStatus.MISSED -> CrimsonAlert
                        else -> AmberGold
                    }
                )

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

                if (direction == CallDirection.INCOMING && callStatus == CallStatus.RINGING) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                if (!hasMicPermission) {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (!signalingReady) {
                                    callStatus = CallStatus.FAILED_NO_SIGNALING
                                    onLogCallRecord(peerId, peerName, direction, CallStatus.FAILED_NO_SIGNALING, "Missing WebRTC Signaling WSS")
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
                                onLogCallRecord(peerId, peerName, direction, CallStatus.REJECTED, "")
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
                            if (!loggedOutcome) {
                                onLogCallRecord(peerId, peerName, direction, CallStatus.ENDED, "")
                            }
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
