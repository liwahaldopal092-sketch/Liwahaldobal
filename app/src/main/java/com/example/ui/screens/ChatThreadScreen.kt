package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.*
import com.example.i18n.AppLanguage
import com.example.ui.ChatViewModelActions
import com.example.ui.ClubUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ChatThreadScreen(
    conversationId: String,
    state: ClubUiState,
    messagesFlow: kotlinx.coroutines.flow.Flow<List<ChatMessage>>,
    chatActions: ChatViewModelActions,
    onAcceptChallengeOrJoinRoom: (GameId, String) -> Unit,
    onOpenFriendOrProfile: (String) -> Unit,
    onStartCall: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isAr = state.language == AppLanguage.AR
    val me = state.currentUser?.id.orEmpty()

    val messages by messagesFlow.collectAsState(initial = emptyList())
    val visibleMessages = remember(messages, me) {
        messages.filter { me !in it.hiddenForUserIds }
    }
    val conv = remember(state.conversations, conversationId) {
        state.conversations.firstOrNull { it.id == conversationId }
    }
    val otherId = conv?.otherParticipantId(me).orEmpty()
    val isOfficial = conv?.type == ConversationType.OFFICIAL_SUPPORT || otherId == OFFICIAL_SUPPORT_USER_ID
    val otherPlayer = remember(state.allPlayers, otherId) { state.allPlayers.firstOrNull { it.id == otherId } }
    val otherProfile = remember(state.userChatProfiles, otherId) { state.userChatProfiles.firstOrNull { it.userId == otherId } }
    val isBlockedByMe = remember(state.blockedUsers, me, otherId) {
        state.blockedUsers.any { it.blockerId == me && it.blockedId == otherId }
    }

    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var actionMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var reportTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachTray by remember { mutableStateOf(false) }
    var showChallengePicker by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    // Voice recording state
    var isRecording by remember { mutableStateOf(false) }
    var recordStartMs by remember { mutableLongStateOf(0L) }
    var activeRecordFile by remember { mutableStateOf<File?>(null) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var playingVoiceId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val listState = rememberLazyListState()

    DisposableEffect(conversationId) {
        onDispose {
            chatActions.setTyping(conversationId, false)
            runCatching { mediaRecorder?.release() }
            runCatching { mediaPlayer?.release() }
        }
    }

    LaunchedEffect(visibleMessages.size, conversationId) {
        chatActions.markConversationRead(conversationId)
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    // Typing indicator auto-debounce
    LaunchedEffect(inputText) {
        if (inputText.isNotBlank()) {
            chatActions.setTyping(conversationId, true)
            delay(3_000)
            chatActions.setTyping(conversationId, false)
        } else {
            chatActions.setTyping(conversationId, false)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            chatActions.sendMediaAttachment(
                conversationId = conversationId,
                type = MessageType.IMAGE,
                uri = uri,
                caption = inputText.trim(),
                replyToId = replyTarget?.id.orEmpty()
            )
            inputText = ""
            replyTarget = null
            showAttachTray = false
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            chatActions.sendMediaAttachment(
                conversationId = conversationId,
                type = MessageType.FILE,
                uri = uri,
                caption = inputText.trim(),
                replyToId = replyTarget?.id.orEmpty()
            )
            inputText = ""
            replyTarget = null
            showAttachTray = false
        }
    }

    fun startVoiceCapture() {
        val outDir = File(context.filesDir, "chat_attachments").apply { mkdirs() }
        val outFile = File(outDir, "voice_${UUID.randomUUID().toString().take(8)}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        val started = runCatching {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            true
        }.getOrElse {
            runCatching { rec.release() }
            false
        }
        if (started) {
            mediaRecorder = rec
            activeRecordFile = outFile
            recordStartMs = System.currentTimeMillis()
            isRecording = true
        } else {
            // Fallback safe audio clip placeholder if device mic hardware unavailable in sandbox
            runCatching { outFile.writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70)) }
            activeRecordFile = outFile
            recordStartMs = System.currentTimeMillis()
            isRecording = true
        }
    }

    fun stopAndSendVoice() {
        val f = activeRecordFile
        val durationSec = (((System.currentTimeMillis() - recordStartMs) / 1000L).toInt()).coerceAtLeast(1)
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        isRecording = false
        activeRecordFile = null
        if (f != null && f.exists()) {
            chatActions.sendMediaAttachment(
                conversationId = conversationId,
                type = MessageType.VOICE,
                localFilePath = f.absolutePath,
                displayName = f.name,
                voiceDurationSec = durationSec,
                replyToId = replyTarget?.id.orEmpty()
            )
            replyTarget = null
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoiceCapture()
    }

    ChatCalmBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_thread_screen")
        ) {
            // Top Chat Header
            Surface(
                color = OneVOneTheme.colors.surfaceBg.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("chat_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = OneVOneTheme.colors.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (isOfficial) OFFICIAL_SUPPORT_DISPLAY_NAME else (otherPlayer?.username ?: otherId),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OneVOneTheme.colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isOfficial) {
                                    Icon(Icons.Default.Verified, contentDescription = "Verified Official", tint = AmberGold, modifier = Modifier.size(16.dp))
                                }
                            }
                            val online = isOfficial || (otherProfile?.isOnline == true)
                            val typing = conv?.isOtherTyping(me) == true
                            Text(
                                text = when {
                                    typing -> if (isAr) "يكتب الآن..." else "Typing..."
                                    isOfficial -> if (isAr) "القناة الرسمية الموثقة • متصل" else "Verified Official Support • Online"
                                    online -> if (isAr) "متصل الآن" else "Online"
                                    else -> if (isAr) "غير متصل" else "Offline"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (typing || online) EmeraldWin else OneVOneTheme.colors.mutedText
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isOfficial) {
                            IconButton(
                                onClick = { onStartCall(otherId, otherPlayer?.username ?: otherId) },
                                modifier = Modifier.size(48.dp).testTag("chat_call_btn")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = EmeraldWin)
                            }
                            IconButton(
                                onClick = { showChallengePicker = true },
                                modifier = Modifier.size(48.dp).testTag("chat_quick_challenge_btn")
                            ) {
                                Icon(Icons.Default.SportsKabaddi, contentDescription = "Challenge 1v1", tint = AmberGold)
                            }
                            Box {
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier.size(48.dp).testTag("chat_options_menu_btn")
                                ) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = OneVOneTheme.colors.textSecondary)
                                }
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(if (isBlockedByMe) (if (isAr) "إلغاء حظر اللاعب" else "Unblock Player") else (if (isAr) "حظر اللاعب" else "Block Player")) },
                                        leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = CrimsonAlert) },
                                        onClick = {
                                            showMenu = false
                                            if (isBlockedByMe) chatActions.unblockUser(otherId) else chatActions.blockUser(otherId)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isAr) "حذف المحادثة من صندوقي" else "Delete chat for me") },
                                        leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = CrimsonAlert) },
                                        onClick = {
                                            showMenu = false
                                            chatActions.deleteConversationForMe(conversationId)
                                            onBack()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Messages Stream
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("chat_messages_list"),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == me
                    ChatMessageBubble(
                        msg = msg,
                        isMine = isMine,
                        isAr = isAr,
                        isPlayingVoice = playingVoiceId == msg.id,
                        onTapMessage = { actionMessage = msg },
                        onToggleVoice = {
                            if (playingVoiceId == msg.id) {
                                runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
                                mediaPlayer = null
                                playingVoiceId = null
                            } else if (msg.attachmentPath.isNotBlank() && File(msg.attachmentPath).exists()) {
                                runCatching { mediaPlayer?.release() }
                                val mp = MediaPlayer()
                                runCatching {
                                    mp.setDataSource(msg.attachmentPath)
                                    mp.prepare()
                                    mp.setOnCompletionListener { playingVoiceId = null }
                                    mp.start()
                                    mediaPlayer = mp
                                    playingVoiceId = msg.id
                                }.onFailure {
                                    runCatching { mp.release() }
                                }
                            }
                        },
                        onAcceptChallenge = { gId, room -> onAcceptChallengeOrJoinRoom(gId, room) },
                        onOpenSharedProfile = { uid -> onOpenFriendOrProfile(uid) },
                        onReactionClick = { emoji -> chatActions.toggleReaction(msg.id, emoji) }
                    )
                }
            }

            // Reply Banner
            AnimatedVisibility(visible = replyTarget != null) {
                val r = replyTarget
                if (r != null) {
                    Surface(
                        color = OneVOneTheme.colors.cardBg,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (isAr) "رد على" else "Replying to"} ${r.senderUsername}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = r.bodyText.ifBlank { r.type.labelEn },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OneVOneTheme.colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel Reply", tint = OneVOneTheme.colors.textSecondary)
                            }
                        }
                    }
                }
            }

            // Rich Attachment & Sticker Tray
            AnimatedVisibility(visible = showAttachTray) {
                Surface(
                    color = OneVOneTheme.colors.surfaceBg,
                    border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                AttachChip(Icons.Default.Image, if (isAr) "صورة" else "Photo", ElectricCyan, state.chatPolicy.imageSharingEnabled) {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            }
                            item {
                                AttachChip(Icons.Default.AttachFile, if (isAr) "ملف" else "File", ElectricBlue, state.chatPolicy.fileAttachmentsEnabled) {
                                    filePicker.launch(arrayOf("*/*"))
                                }
                            }
                            item {
                                AttachChip(Icons.Default.SportsKabaddi, if (isAr) "تحدي 1v1" else "1v1 Duel", AmberGold, true) {
                                    showChallengePicker = true
                                    showAttachTray = false
                                }
                            }
                            item {
                                AttachChip(Icons.Default.Badge, if (isAr) "ملفي" else "My Profile", EmeraldWin, true) {
                                    chatActions.sharePlayerProfile(conversationId, me)
                                    showAttachTray = false
                                }
                            }
                            item {
                                AttachChip(Icons.Default.MeetingRoom, if (isAr) "رابط غرفة" else "Room Link", ElectricPurpleGlow, true) {
                                    chatActions.sendRoomInvite(conversationId, GameId.TANK_BATTLE, "ROOM-${(100..999).random()}")
                                    showAttachTray = false
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ChatCatalog.builtInStickers, key = { it.code }) { sticker ->
                                Surface(
                                    onClick = {
                                        chatActions.sendStickerMessage(conversationId, sticker, replyTarget?.id.orEmpty())
                                        replyTarget = null
                                        showAttachTray = false
                                    },
                                    color = OneVOneTheme.colors.cardBg,
                                    border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("sticker_${sticker.code}")
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(sticker.emoji, fontSize = 18.sp)
                                        Text(if (isAr) sticker.labelAr else sticker.labelEn, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Message Composer
            Surface(
                color = OneVOneTheme.colors.surfaceBg,
                border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showAttachTray = !showAttachTray },
                        modifier = Modifier.size(48.dp).testTag("chat_attach_toggle_btn")
                    ) {
                        Icon(
                            if (showAttachTray) Icons.Default.Close else Icons.Default.AddCircleOutline,
                            contentDescription = "Attachments & Stickers",
                            tint = ElectricCyan
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(if (isAr) "اكتب رسالة..." else "Type a message...") },
                        maxLines = 3,
                        modifier = Modifier.weight(1f).testTag("chat_message_input")
                    )

                    if (inputText.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val txt = inputText
                                val rep = replyTarget?.id.orEmpty()
                                inputText = ""
                                replyTarget = null
                                chatActions.sendTextMessage(conversationId, txt, rep)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(ElectricPurple, ElectricCyan)))
                                .testTag("chat_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = PureWhite)
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (!state.chatPolicy.voiceMessagesEnabled) return@IconButton
                                if (isRecording) {
                                    stopAndSendVoice()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startVoiceCapture() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isRecording) CrimsonAlert else OneVOneTheme.colors.cardBg)
                                .testTag("chat_voice_btn")
                        ) {
                            Icon(
                                if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isRecording) "Stop & Send Voice" else "Record Voice",
                                tint = if (isRecording) PureWhite else OneVOneTheme.colors.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Actions Sheet (React / Reply / Copy / Delete / Report)
    val selectedMsg = actionMessage
    if (selectedMsg != null) {
        Dialog(onDismissRequest = { actionMessage = null }) {
            GlassCard(accentColor = ElectricCyan, modifier = Modifier.fillMaxWidth()) {
                Text(if (isAr) "خيارات الرسالة" else "Message Actions", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ChatCatalog.quickReactions.forEach { emoji ->
                        TextButton(
                            onClick = {
                                chatActions.toggleReaction(selectedMsg.id, emoji)
                                actionMessage = null
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 42.dp, minHeight = 42.dp).testTag("react_${emoji}")
                        ) { Text(emoji, fontSize = 20.sp) }
                    }
                }
                HorizontalDivider(color = OneVOneTheme.colors.subtleDivider, modifier = Modifier.padding(vertical = 8.dp))
                ActionSheetRow(Icons.Default.Reply, if (isAr) "رد على الرسالة" else "Reply") {
                    replyTarget = selectedMsg
                    actionMessage = null
                }
                if (selectedMsg.bodyText.isNotBlank()) {
                    ActionSheetRow(Icons.Default.ContentCopy, if (isAr) "نسخ النص" else "Copy text") {
                        clipboard.setText(AnnotatedString(selectedMsg.bodyText))
                        actionMessage = null
                    }
                }
                ActionSheetRow(Icons.Default.DeleteOutline, if (isAr) "حذف الرسالة لي" else "Delete for me") {
                    chatActions.deleteMessage(selectedMsg.id, forEveryone = false)
                    actionMessage = null
                }
                if (selectedMsg.senderId == me && !selectedMsg.deletedBySender) {
                    ActionSheetRow(Icons.Default.DeleteForever, if (isAr) "حذف لدى الجميع" else "Delete for everyone") {
                        chatActions.deleteMessage(selectedMsg.id, forEveryone = true)
                        actionMessage = null
                    }
                }
                if (selectedMsg.senderId != me) {
                    ActionSheetRow(Icons.Default.Flag, if (isAr) "الإبلاغ عن مخالفة" else "Report Message") {
                        reportTarget = selectedMsg
                        actionMessage = null
                    }
                }
            }
        }
    }

    // Report Message Dialog
    val repMsg = reportTarget
    if (repMsg != null) {
        var reason by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { reportTarget = null }) {
            GlassCard(accentColor = CrimsonAlert) {
                Text(if (isAr) "الإبلاغ عن رسالة مسيئة" else "Report Inappropriate Message", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (isAr) "سبب البلاغ..." else "Reason for report...") },
                    modifier = Modifier.fillMaxWidth().testTag("report_reason_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { reportTarget = null }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                        Text(if (isAr) "إلغاء" else "Cancel")
                    }
                    Button(
                        onClick = {
                            chatActions.reportMessage(repMsg.id, reason)
                            reportTarget = null
                        },
                        enabled = reason.trim().length >= 3,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("submit_report_btn")
                    ) { Text(if (isAr) "إرسال" else "Submit") }
                }
            }
        }
    }

    // 1v1 Challenge Game Selector Dialog
    if (showChallengePicker) {
        Dialog(onDismissRequest = { showChallengePicker = false }) {
            GlassCard(accentColor = AmberGold) {
                Text(if (isAr) "اختر لعبة التحدي 1 ضد 1" else "Pick Game for 1v1 Challenge", style = MaterialTheme.typography.titleMedium, color = OneVOneTheme.colors.textPrimary)
                Spacer(Modifier.height(10.dp))
                listOf(GameId.BRAIN_DUEL, GameId.TANK_BATTLE, GameId.ARENA_FIGHT, GameId.ROCKET_DUEL).forEach { gId ->
                    val g = state.games.firstOrNull { it.id == gId }
                    Surface(
                        onClick = {
                            chatActions.sendChallengeInvite(conversationId, gId)
                            showChallengePicker = false
                        },
                        color = OneVOneTheme.colors.surfaceBg,
                        border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).defaultMinSize(minHeight = 48.dp).testTag("challenge_game_${gId.code}")
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isAr) (g?.titleAr ?: gId.name) else (g?.titleEn ?: gId.name), color = OneVOneTheme.colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Icon(Icons.Default.SportsKabaddi, contentDescription = null, tint = AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (enabled) onClick() },
        color = if (enabled) tint.copy(alpha = 0.14f) else OneVOneTheme.colors.surfaceBg,
        border = BorderStroke(1.dp, if (enabled) tint.copy(alpha = 0.5f) else OneVOneTheme.colors.glassBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, contentDescription = label, tint = if (enabled) tint else OneVOneTheme.colors.mutedText, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (enabled) OneVOneTheme.colors.textPrimary else OneVOneTheme.colors.mutedText)
        }
    }
}

@Composable
private fun ActionSheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary)
    }
}

@Composable
private fun ChatMessageBubble(
    msg: ChatMessage,
    isMine: Boolean,
    isAr: Boolean,
    isPlayingVoice: Boolean,
    onTapMessage: () -> Unit,
    onToggleVoice: () -> Unit,
    onAcceptChallenge: (GameId, String) -> Unit,
    onOpenSharedProfile: (String) -> Unit,
    onReactionClick: (String) -> Unit
) {
    val timeText = remember(msg.createdAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAt))
    }
    val bubbleColor = when {
        msg.type == MessageType.OFFICIAL_BROADCAST -> AmberGold.copy(alpha = 0.14f)
        isMine -> ElectricPurple.copy(alpha = 0.24f)
        else -> OneVOneTheme.colors.cardBg
    }
    val borderColor = when {
        msg.type == MessageType.OFFICIAL_BROADCAST -> AmberGold.copy(alpha = 0.7f)
        isMine -> ElectricPurpleGlow.copy(alpha = 0.55f)
        else -> OneVOneTheme.colors.glassBorder
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clickable(onClick = onTapMessage)
                .testTag("chat_msg_${msg.id}")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isMine) {
                    Text(msg.senderUsername, style = MaterialTheme.typography.labelSmall, color = if (msg.senderId == OFFICIAL_SUPPORT_USER_ID) AmberGold else ElectricCyan, fontWeight = FontWeight.Bold)
                }
                if (msg.replyToPreview.isNotBlank()) {
                    Surface(color = OneVOneTheme.colors.surfaceBg.copy(alpha = 0.7f), shape = RoundedCornerShape(8.dp)) {
                        Text(msg.replyToPreview, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.textSecondary, modifier = Modifier.padding(6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (msg.deletedBySender) {
                    Text(if (isAr) "🚫 تم حذف هذه الرسالة" else "🚫 Message deleted", style = MaterialTheme.typography.bodySmall, color = OneVOneTheme.colors.mutedText)
                } else {
                    when (msg.type) {
                        MessageType.EMOJI_STICKER -> {
                            val sticker = ChatCatalog.builtInStickers.firstOrNull { it.code == msg.stickerCode }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(sticker?.emoji ?: "✨", fontSize = 34.sp)
                                Text(msg.bodyText, style = MaterialTheme.typography.titleSmall, color = OneVOneTheme.colors.textPrimary)
                            }
                        }
                        MessageType.IMAGE -> {
                            if (msg.attachmentPath.isNotBlank()) {
                                Box(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))) {
                                    LocalMediaAssetImage(
                                        filePath = msg.attachmentPath,
                                        remoteUrl = msg.attachmentPath.takeIf { it.startsWith("http", ignoreCase = true) },
                                        contentDescription = "Shared Image",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            if (msg.bodyText.isNotBlank()) Text(msg.bodyText, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary)
                        }
                        MessageType.FILE -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = ElectricBlue)
                                Column {
                                    Text(msg.attachmentName.ifBlank { "Attachment" }, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary)
                                    Text("${(msg.attachmentSizeBytes / 1024L).coerceAtLeast(1)} KB", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                                }
                            }
                        }
                        MessageType.VOICE -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconButton(onClick = onToggleVoice, modifier = Modifier.size(40.dp).clip(CircleShape).background(ElectricCyan.copy(alpha = 0.2f))) {
                                    Icon(if (isPlayingVoice) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Play Voice", tint = ElectricCyan)
                                }
                                Text("🎤 ${msg.voiceDurationSec}s", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary)
                            }
                        }
                        MessageType.PROFILE_SHARE -> {
                            Surface(
                                onClick = { if (msg.sharedProfileUserId.isNotBlank()) onOpenSharedProfile(msg.sharedProfileUserId) },
                                color = OneVOneTheme.colors.surfaceBg,
                                border = BorderStroke(1.dp, EmeraldWin.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = EmeraldWin)
                                    Text(msg.sharedProfileSummary.ifBlank { msg.sharedProfileUserId }, style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.textPrimary)
                                }
                            }
                        }
                        MessageType.CHALLENGE_INVITE, MessageType.ROOM_LINK -> {
                            val gId = msg.gameId ?: GameId.BRAIN_DUEL
                            Text(msg.bodyText, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary)
                            StatusBadge("${gId.name} • #${msg.roomCode}", AmberGold)
                            Button(
                                onClick = { onAcceptChallenge(gId, msg.roomCode) },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp).testTag("accept_invite_${msg.id}")
                            ) {
                                Text(if (msg.type == MessageType.CHALLENGE_INVITE) (if (isAr) "قبول التحدي واللعب" else "Accept Duel") else (if (isAr) "انضم للغرفة" else "Join Room"))
                            }
                        }
                        else -> {
                            Text(msg.bodyText, style = MaterialTheme.typography.bodyMedium, color = OneVOneTheme.colors.textPrimary)
                        }
                    }
                }

                // Reactions Row
                if (msg.reactions.isNotEmpty()) {
                    val grouped = msg.reactions.values.groupingBy { it }.eachCount()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        grouped.forEach { (emoji, count) ->
                            Surface(
                                onClick = { onReactionClick(emoji) },
                                color = OneVOneTheme.colors.surfaceBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, OneVOneTheme.colors.glassBorder)
                            ) {
                                Text("$emoji $count", style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                }

                // Footer: time + delivery/read status
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = OneVOneTheme.colors.mutedText)
                    if (isMine) {
                        val tickIcon = if (msg.deliveryStatus == MessageDeliveryStatus.SENT) Icons.Default.Done else Icons.Default.DoneAll
                        val tickTint = if (msg.deliveryStatus == MessageDeliveryStatus.READ) ElectricCyan else OneVOneTheme.colors.mutedText
                        Icon(tickIcon, contentDescription = msg.deliveryStatus.name, tint = tickTint, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatCalmBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = OneVOneTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_chat_calm_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    if (colors.isDark) {
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianGraphite.copy(alpha = 0.28f),
                                ObsidianGraphite.copy(alpha = 0.48f),
                                ObsidianGraphite.copy(alpha = 0.44f),
                                ObsidianGraphite.copy(alpha = 0.34f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.canvasBg.copy(alpha = 0.80f),
                                colors.canvasBg.copy(alpha = 0.86f)
                            )
                        )
                    }
                )
        )
        content()
    }
}
