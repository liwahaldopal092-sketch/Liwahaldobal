package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.domain.model.ControlSettings
import com.example.domain.model.GraphicsQuality
import com.example.i18n.AppLanguage
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Switches the Activity window cleanly to full-screen SENSOR_LANDSCAPE during active
 * action gameplay (Tank Battle, Combat Arena, Rocket Duel) and restores PORTRAIT when exiting.
 */
@Composable
fun ActionGameOrientationEffect(
    landscape: Boolean = true
) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(context, view, landscape) {
        val activity = context.findActivity()
        val window = activity?.window
        if (activity != null && landscape) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else if (activity != null) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            if (window != null) {
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }

        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                if (window != null) {
                    WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
}

/**
 * Multi-touch virtual analog joystick. Supports simultaneous operation alongside
 * right-hand aim pads and fire/attack buttons.
 */
@Composable
fun VirtualAnalogJoystick(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 122.dp,
    sensitivity: Float = 1.0f,
    opacity: Float = 0.86f,
    accentColor: Color = ElectricCyan,
    vibrationEnabled: Boolean = true,
    label: String = "MOVE",
    onVectorChange: (Offset) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    val latestOnVector by rememberUpdatedState(onVectorChange)
    val latestSens by rememberUpdatedState(sensitivity)

    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(opacity.coerceIn(0.35f, 1.0f))
            .testTag("virtual_move_joystick")
            .pointerInput(Unit) {
                val maxR = this.size.width * 0.36f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    active = true
                    if (vibrationEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)

                    fun emitFrom(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(0.001f)
                        val clamped = minOf(dist, maxR)
                        val normX = (delta.x / dist) * (clamped / maxR)
                        val normY = (delta.y / dist) * (clamped / maxR)
                        knobOffset = Offset(normX * maxR, normY * maxR)
                        val sensX = (normX * latestSens).coerceIn(-1f, 1f)
                        val sensY = (normY * latestSens).coerceIn(-1f, 1f)
                        latestOnVector(Offset(sensX, sensY))
                    }

                    emitFrom(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            knobOffset = Offset.Zero
                            active = false
                            latestOnVector(Offset.Zero)
                            break
                        }
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                            emitFrom(change.position)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.45f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = if (active) 0.24f else 0.12f), ObsidianGraphite.copy(alpha = 0.65f)),
                    center = c,
                    radius = r
                ),
                radius = r,
                center = c
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.85f else 0.45f),
                radius = r,
                center = c,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = PureWhite.copy(alpha = 0.14f),
                radius = r * 0.56f,
                center = c,
                style = Stroke(width = 1.dp.toPx())
            )
            val knobPos = c + knobOffset
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = r * 0.44f,
                center = knobPos
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(accentColor, ElectricPurple)),
                radius = r * 0.33f,
                center = knobPos
            )
            drawCircle(
                color = PureWhite.copy(alpha = 0.85f),
                radius = r * 0.14f,
                center = knobPos
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.55f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            )
        }
    }
}

/**
 * Independent 360-degree touch-to-aim reticle pad. Supports simultaneous aiming + driving + firing.
 */
@Composable
fun TurretAim360Pad(
    angleDeg: Float,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 112.dp,
    sensitivity: Float = 1.0f,
    opacity: Float = 0.86f,
    accentColor: Color = AmberGold,
    label: String = "360° AIM",
    onAngleChange: (Float) -> Unit
) {
    var active by remember { mutableStateOf(false) }
    val latestAngle by rememberUpdatedState(angleDeg)
    val latestCallback by rememberUpdatedState(onAngleChange)
    val latestSens by rememberUpdatedState(sensitivity)

    Box(
        modifier = modifier
            .size(sizeDp)
            .alpha(opacity.coerceIn(0.35f, 1.0f))
            .testTag("turret_360_aim_pad")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    active = true
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    var prevAngle = atan2(down.position.y - center.y, down.position.x - center.x) * 180f / PI.toFloat()
                    if (hypot(down.position.x - center.x, down.position.y - center.y) > 10f) {
                        latestCallback(prevAngle)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            active = false
                            break
                        }
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                            val rawAngle = atan2(change.position.y - center.y, change.position.x - center.x) * 180f / PI.toFloat()
                            var delta = rawAngle - prevAngle
                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f
                            prevAngle = rawAngle
                            latestCallback((latestAngle + delta * latestSens))
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.44f
            drawCircle(
                color = ObsidianGraphite.copy(alpha = if (active) 0.78f else 0.55f),
                radius = r,
                center = c
            )
            drawCircle(
                color = accentColor.copy(alpha = if (active) 0.9f else 0.5f),
                radius = r,
                center = c,
                style = Stroke(2.dp.toPx())
            )
            val rad = angleDeg * PI.toFloat() / 180f
            val dirPt = Offset(c.x + cos(rad) * r * 0.74f, c.y + sin(rad) * r * 0.74f)
            drawLine(accentColor.copy(alpha = 0.75f), c, dirPt, strokeWidth = 2.5.dp.toPx())
            drawCircle(accentColor, radius = 9.dp.toPx(), center = dirPt)
            drawCircle(PureWhite, radius = 4.dp.toPx(), center = dirPt)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
        )
    }
}

/**
 * Multi-touch instant-response tactile gaming button (supports hold or instant tap without gesture contention).
 */
@Composable
fun GamingTactileButton(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 64.dp,
    opacity: Float = 0.9f,
    enabled: Boolean = true,
    vibrationEnabled: Boolean = true,
    badge: String? = null,
    testTag: String? = null,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    onPressChanged: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestPress by rememberUpdatedState(onPressChanged)
    val latestEnabled by rememberUpdatedState(enabled)

    Box(
        modifier = modifier
            .size(maxOf(sizeDp, 48.dp))
            .alpha(if (enabled) opacity.coerceIn(0.35f, 1.0f) else opacity * 0.45f)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = if (pressed) 0.80f else 0.34f),
                        DeepNavySurface.copy(alpha = 0.90f)
                    )
                )
            )
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (enabled) (if (pressed) PureWhite else color) else MutedSlate.copy(alpha = 0.4f),
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    down.consume()
                    pressed = true
                    if (vibrationEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestPress?.invoke(true)
                    latestOnClick()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) {
                            pressed = false
                            latestPress?.invoke(false)
                            break
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = PureWhite, modifier = Modifier.size(maxOf(sizeDp, 48.dp) * 0.34f))
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                color = ObsidianGraphite.copy(alpha = 0.92f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = AmberGold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
            }
        }
    }
}

/**
 * Responsive 4-way tactile directional button D-Pad (UP, DOWN, LEFT, RIGHT) for combat games.
 * Supports simultaneous multi-touch hold without circular joysticks or gesture collisions.
 */
@Composable
fun TactileDirectionalPad(
    modifier: Modifier = Modifier,
    keySizeDp: Dp = 50.dp,
    sensitivity: Float = 1.0f,
    opacity: Float = 0.88f,
    accentColor: Color = ElectricCyan,
    vibrationEnabled: Boolean = true,
    showVerticalKeys: Boolean = true,
    upLabel: String = "▲",
    downLabel: String = "▼",
    leftLabel: String = "◀",
    rightLabel: String = "▶",
    onVectorChange: (Offset) -> Unit
) {
    var upHeld by remember { mutableStateOf(false) }
    var downHeld by remember { mutableStateOf(false) }
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }

    val latestOnVector by rememberUpdatedState(onVectorChange)
    val latestSens by rememberUpdatedState(sensitivity)

    LaunchedEffect(upHeld, downHeld, leftHeld, rightHeld, latestSens) {
        val rawX = (if (rightHeld) 1f else 0f) - (if (leftHeld) 1f else 0f)
        val rawY = (if (downHeld) 1f else 0f) - (if (upHeld) 1f else 0f)
        val len = hypot(rawX, rawY)
        val vec = if (len > 0.01f) {
            Offset(
                ((rawX / len) * latestSens).coerceIn(-1f, 1f),
                ((rawY / len) * latestSens).coerceIn(-1f, 1f)
            )
        } else Offset.Zero
        latestOnVector(vec)
    }

    val safeKey = maxOf(keySizeDp, 48.dp)
    val keyShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier.testTag("tactile_dpad_cluster"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showVerticalKeys) {
            GamingTactileButton(
                label = upLabel,
                icon = Icons.Default.KeyboardArrowUp,
                color = accentColor,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "dpad_up_btn",
                onPressChanged = { upHeld = it },
                onClick = {}
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (showVerticalKeys) 10.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GamingTactileButton(
                label = leftLabel,
                icon = Icons.Default.KeyboardArrowLeft,
                color = accentColor,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "dpad_left_btn",
                onPressChanged = { leftHeld = it },
                onClick = {}
            )
            if (showVerticalKeys) {
                GamingTactileButton(
                    label = downLabel,
                    icon = Icons.Default.KeyboardArrowDown,
                    color = accentColor,
                    sizeDp = safeKey,
                    opacity = opacity,
                    vibrationEnabled = vibrationEnabled,
                    shape = keyShape,
                    testTag = "dpad_down_btn",
                    onPressChanged = { downHeld = it },
                    onClick = {}
                )
            }
            GamingTactileButton(
                label = rightLabel,
                icon = Icons.Default.KeyboardArrowRight,
                color = accentColor,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "dpad_right_btn",
                onPressChanged = { rightHeld = it },
                onClick = {}
            )
        }
    }
}

/**
 * Responsive touch buttons for turret/weapon aiming (Rotate Left, Rotate Right, Target Lock).
 */
@Composable
fun TactileAimControlCluster(
    angleDeg: Float,
    targetLocked: Boolean,
    isAr: Boolean,
    modifier: Modifier = Modifier,
    keySizeDp: Dp = 50.dp,
    sensitivity: Float = 1.0f,
    opacity: Float = 0.88f,
    accentColor: Color = AmberGold,
    vibrationEnabled: Boolean = true,
    onRotateDelta: (Float) -> Unit,
    onToggleLock: () -> Unit
) {
    var rotLeftHeld by remember { mutableStateOf(false) }
    var rotRightHeld by remember { mutableStateOf(false) }
    val latestOnRotate by rememberUpdatedState(onRotateDelta)
    val latestSens by rememberUpdatedState(sensitivity)

    LaunchedEffect(rotLeftHeld, rotRightHeld, latestSens) {
        if (!rotLeftHeld && !rotRightHeld) return@LaunchedEffect
        var lastNs = 0L
        while (rotLeftHeld || rotRightHeld) {
            withFrameNanos { nowNs ->
                if (lastNs == 0L) lastNs = nowNs
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs
                val dir = (if (rotRightHeld) 1f else 0f) - (if (rotLeftHeld) 1f else 0f)
                if (dir != 0f) {
                    latestOnRotate(dir * 145f * latestSens * dt)
                }
            }
        }
    }

    val safeKey = maxOf(keySizeDp, 48.dp)
    val keyShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier.testTag("tactile_aim_cluster"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            GamingTactileButton(
                label = if (isAr) "يسار" else "AIM ↺",
                icon = Icons.Default.RotateLeft,
                color = accentColor,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "aim_left_btn",
                onPressChanged = { rotLeftHeld = it },
                onClick = { latestOnRotate(-12f * latestSens) }
            )
            GamingTactileButton(
                label = if (targetLocked) (if (isAr) "مقفول" else "LOCK") else (if (isAr) "توجيه" else "AIM"),
                icon = Icons.Default.CenterFocusStrong,
                color = if (targetLocked) EmeraldWin else ElectricCyan,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "aim_lock_btn",
                onClick = onToggleLock
            )
            GamingTactileButton(
                label = if (isAr) "يمين" else "AIM ↻",
                icon = Icons.Default.RotateRight,
                color = accentColor,
                sizeDp = safeKey,
                opacity = opacity,
                vibrationEnabled = vibrationEnabled,
                shape = keyShape,
                testTag = "aim_right_btn",
                onPressChanged = { rotRightHeld = it },
                onClick = { latestOnRotate(12f * latestSens) }
            )
        }
        Text(
            text = "${((angleDeg % 360f + 360f) % 360f).toInt()}°",
            style = MaterialTheme.typography.labelSmall,
            color = accentColor
        )
    }
}

@Composable
fun ControlsAndGraphicsCustomizerDialog(
    language: AppLanguage,
    controlSettings: ControlSettings,
    graphicsQuality: GraphicsQuality,
    onUpdateControls: (ControlSettings) -> Unit,
    onSetGraphicsQuality: (GraphicsQuality) -> Unit,
    onDismiss: () -> Unit
) {
    val isAr = language == AppLanguage.AR
    var draft by remember(controlSettings) { mutableStateOf(controlSettings) }
    var draftQuality by remember(graphicsQuality) { mutableStateOf(graphicsQuality) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            accentColor = ElectricCyan,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .testTag("controls_customizer_dialog")
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = OneVOneTheme.colors.cyan)
                    Text(
                        text = if (isAr) "تخصيص الأزرار والجرافيكس" else "Touch Buttons & Graphics Tuning",
                        style = MaterialTheme.typography.titleMedium,
                        color = OneVOneTheme.colors.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { draft = ControlSettings(); draftQuality = GraphicsQuality.HIGH }) {
                        Text(if (isAr) "افتراضي" else "Reset", color = OneVOneTheme.colors.gold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = OneVOneTheme.colors.textPrimary)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (isAr) "جودة الرسوميات والأداء" else "Graphics & Frame Performance", style = MaterialTheme.typography.labelLarge, color = OneVOneTheme.colors.cyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GraphicsQuality.entries.forEach { q ->
                        FilterChip(
                            selected = draftQuality == q,
                            onClick = { draftQuality = q },
                            label = { Text(if (isAr) q.titleAr else q.titleEn, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.weight(1f).testTag("gfx_quality_${q.name}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (isAr) "حجم الأزرار" else "Button Scale"}: ${"%.2f".format(draft.buttonScale)}x", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        Slider(value = draft.buttonScale, onValueChange = { draft = draft.copy(buttonScale = it) }, valueRange = 0.85f..1.35f)
                        Text("${if (isAr) "شفافية الأزرار" else "Control Opacity"}: ${(draft.buttonOpacity * 100).toInt()}%", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        Slider(value = draft.buttonOpacity, onValueChange = { draft = draft.copy(buttonOpacity = it) }, valueRange = 0.35f..1.0f)
                        Text("${if (isAr) "إزاحة أزرار الحركة X" else "Move Buttons X Offset"}: ${draft.leftClusterOffsetX.toInt()}dp", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                        Slider(value = draft.leftClusterOffsetX, onValueChange = { draft = draft.copy(leftClusterOffsetX = it) }, valueRange = -24f..48f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (isAr) "استجابة أزرار الاتجاه" else "D-Pad Speed"}: ${"%.2f".format(draft.joystickSensitivity)}x", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        Slider(value = draft.joystickSensitivity, onValueChange = { draft = draft.copy(joystickSensitivity = it) }, valueRange = 0.5f..2.0f)
                        Text("${if (isAr) "سرعة أزرار التصويب" else "Aim Button Speed"}: ${"%.2f".format(draft.aimSensitivity)}x", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                        Slider(value = draft.aimSensitivity, onValueChange = { draft = draft.copy(aimSensitivity = it) }, valueRange = 0.5f..2.0f)
                        Text("${if (isAr) "إزاحة أزرار الهجوم X" else "Action Buttons X Offset"}: ${draft.rightClusterOffsetX.toInt()}dp", color = OneVOneTheme.colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                        Slider(value = draft.rightClusterOffsetX, onValueChange = { draft = draft.copy(rightClusterOffsetX = it) }, valueRange = -48f..24f)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "تبديل تخطيط اليد اليسرى (عكس الأزرار)" else "Left-Handed Control Swap", color = OneVOneTheme.colors.textPrimary)
                    Switch(
                        checked = draft.leftHandedLayout,
                        onCheckedChange = { draft = draft.copy(leftHandedLayout = it) },
                        modifier = Modifier.testTag("left_handed_switch")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isAr) "الاهتزاز التفاعلي عند الضغط" else "Tactile Haptic Feedback", color = OneVOneTheme.colors.textPrimary)
                    Switch(checked = draft.vibrationEnabled, onCheckedChange = { draft = draft.copy(vibrationEnabled = it) })
                }
            }

            Spacer(Modifier.height(8.dp))
            NeonGradientButton(
                text = if (isAr) "تطبيق وحفظ الإعدادات" else "Apply & Save Controls",
                icon = Icons.Default.Check,
                onClick = {
                    onUpdateControls(draft)
                    onSetGraphicsQuality(draftQuality)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_controls_btn"
            )
        }
    }
}
