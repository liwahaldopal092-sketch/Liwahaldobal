package com.example.ui.games3d

import android.opengl.GLSurfaceView
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun isRobolectricOrHeadlessGl(): Boolean {
    val fp = Build.FINGERPRINT.lowercase()
    val hw = Build.HARDWARE.lowercase()
    return fp.contains("robolectric") || hw.contains("robolectric") || fp == "unknown"
}

/**
 * Interactive OpenGL ES 2.0 3D Viewport.
 * Uses hardware GLSurfaceView + GLES20 shaders on Android devices, and provides an isometric
 * 3D perspective software projection fallback in headless Robolectric unit tests so tests
 * never crash from missing native EGL drivers.
 */
@Composable
fun Gl3dViewport(
    scene: Gl3dSceneSnapshot,
    modifier: Modifier = Modifier,
    enableCameraDrag: Boolean = true,
    cameraYawDeg: Float = 0f,
    cameraPitchDeg: Float = 38f,
    onCameraOrbit: ((deltaYaw: Float, deltaPitch: Float) -> Unit)? = null,
    testTag: String = "gl_3d_viewport"
) {
    val sceneRef = remember { AtomicReference(scene) }
    val orbitedScene = remember(scene, cameraYawDeg, cameraPitchDeg) {
        if (cameraYawDeg == 0f && cameraPitchDeg == 38f) {
            scene
        } else {
            val dx = scene.camX - scene.targetX
            val dy = scene.camY - scene.targetY
            val dz = scene.camZ - scene.targetZ
            val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(6f)
            val radYaw = cameraYawDeg * PI.toFloat() / 180f
            val radPitch = cameraPitchDeg.coerceIn(14f, 80f) * PI.toFloat() / 180f
            val horiz = dist * cos(radPitch)
            scene.copy(
                camX = scene.targetX + horiz * sin(radYaw),
                camY = scene.targetY + dist * sin(radPitch),
                camZ = scene.targetZ + horiz * cos(radYaw)
            )
        }
    }
    sceneRef.set(orbitedScene)

    val latestOrbit by rememberUpdatedState(onCameraOrbit)

    val dragModifier = if (enableCameraDrag && onCameraOrbit != null) {
        Modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                latestOrbit?.invoke(-dragAmount.x * 0.25f, dragAmount.y * 0.2f)
            }
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(dragModifier)
            .testTag(testTag)
    ) {
        if (isRobolectricOrHeadlessGl()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawSoftware3dProjection(orbitedScene)
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        preserveEGLContextOnPause = true
                        setRenderer(EsportsGl3dRenderer(sceneRef))
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }
                },
                update = { view ->
                    sceneRef.set(orbitedScene)
                    view.requestRender()
                }
            )
        }
    }
}

private fun DrawScope.drawSoftware3dProjection(scene: Gl3dSceneSnapshot) {
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color(scene.bgColorArgb),
                Color(scene.floorColorArgb)
            )
        )
    )
    // Project floor + sorted primitives by camera distance
    val scale = (size.minDimension / scene.floorDepth.coerceAtLeast(10f)) * 0.78f
    val cx = size.width * 0.5f
    val cy = size.height * 0.54f
    val fw = scene.floorWidth * scale
    val fd = scene.floorDepth * scale * 0.72f
    drawRect(
        color = Color(scene.floorColorArgb),
        topLeft = Offset(cx - fw / 2f, cy - fd / 2f),
        size = Size(fw, fd)
    )
    scene.primitives.sortedBy { it.z - it.y * 0.15f }.forEach { prim ->
        val px = cx + (prim.x - scene.targetX) * scale
        val py = cy + (prim.z - scene.targetZ) * scale * 0.72f - prim.y * scale * 0.52f
        val w = (prim.sx * scale).coerceAtLeast(4f)
        val h = ((prim.sz * 0.72f + prim.sy * 0.45f) * scale).coerceAtLeast(4f)
        val col = Color(prim.colorArgb)
        if (prim.shape == GlMeshShape.SPHERE) {
            drawCircle(col, radius = w * 0.5f, center = Offset(px, py))
        } else {
            drawRect(col, topLeft = Offset(px - w / 2f, py - h / 2f), size = Size(w, h))
        }
    }
}
