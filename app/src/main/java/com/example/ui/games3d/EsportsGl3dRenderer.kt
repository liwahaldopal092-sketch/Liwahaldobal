package com.example.ui.games3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.domain.model.GraphicsQuality
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class GlMeshShape { CUBE, SPHERE, CYLINDER }

data class Gl3dPrimitive(
    val shape: GlMeshShape,
    val x: Float,
    val y: Float,
    val z: Float,
    val sx: Float = 1f,
    val sy: Float = 1f,
    val sz: Float = 1f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val colorArgb: Long = 0xFF35A9FF,
    val emissiveBoost: Float = 0f,
    val castShadow: Boolean = true
)

data class Gl3dSceneSnapshot(
    val camX: Float = 0f,
    val camY: Float = 14f,
    val camZ: Float = 18f,
    val targetX: Float = 0f,
    val targetY: Float = 0f,
    val targetZ: Float = 0f,
    val fovDeg: Float = 48f,
    val bgColorArgb: Long = 0xFF10131C,
    val floorColorArgb: Long = 0xFF1A2030,
    val floorAccentArgb: Long = 0xFF28344E,
    val floorWidth: Float = 26f,
    val floorDepth: Float = 18f,
    val quality: GraphicsQuality = GraphicsQuality.HIGH,
    val primitives: List<Gl3dPrimitive> = emptyList()
)

class EsportsGl3dRenderer(
    private val sceneRef: AtomicReference<Gl3dSceneSnapshot>
) : GLSurfaceView.Renderer {

    private var program = 0
    private var aPosHandle = 0
    private var aNormalHandle = 0
    private var uMvpHandle = 0
    private var uModelHandle = 0
    private var uColorHandle = 0
    private var uLightDirHandle = 0
    private var uEmissiveHandle = 0
    private var uCamPosHandle = 0
    private var uIsFloorHandle = 0
    private var uEmissiveHandle = 0
    private lateinit var cubeBuffer: FloatBuffer
    private var cubeVertexCount = 0
    private lateinit var sphereBuffer: FloatBuffer
    private var sphereVertexCount = 0
    private lateinit var cylinderBuffer: FloatBuffer
    private var cylinderVertexCount = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    private var aspectRatio = 16f / 9f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        aPosHandle = GLES20.glGetAttribLocation(program, "aPosition")
        aNormalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        uMvpHandle = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModelHandle = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uColorHandle = GLES20.glGetUniformLocation(program, "uColor")
        uLightDirHandle = GLES20.glGetUniformLocation(program, "uLightDir")
        uEmissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        uCamPosHandle = GLES20.glGetUniformLocation(program, "uCamPos")
        uIsFloorHandle = GLES20.glGetUniformLocation(program, "uIsFloor")

        buildCubeMesh()
        buildSphereMesh(14, 18)
        buildCylinderMesh(18)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, safeW, safeH)
        aspectRatio = safeW.toFloat() / safeH.toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val scene = sceneRef.get()
        val bg = argbToFloats(scene.bgColorArgb)
        GLES20.glClearColor(bg[0], bg[1], bg[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (program == 0) return
        GLES20.glUseProgram(program)

        Matrix.perspectiveM(projMatrix, 0, scene.fovDeg.coerceIn(28f, 75f), aspectRatio, 0.3f, 140f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            scene.camX, scene.camY, scene.camZ,
            scene.targetX, scene.targetY, scene.targetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        GLES20.glUniform3f(uLightDirHandle, 0.48f, 0.86f, 0.38f)
        GLES20.glUniform3f(uCamPosHandle, scene.camX, scene.camY, scene.camZ)

        // Floor plane with procedural grid shader
        GLES20.glUniform1f(uIsFloorHandle, if (scene.quality == GraphicsQuality.LOW) 0f else 1f)
        drawPrimitive(
            Gl3dPrimitive(
                shape = GlMeshShape.CUBE,
                x = 0f, y = -0.25f, z = 0f,
                sx = scene.floorWidth, sy = 0.5f, sz = scene.floorDepth,
                colorArgb = scene.floorColorArgb,
                castShadow = false
            )
        )
        GLES20.glUniform1f(uIsFloorHandle, 0f)

        // Floor border rails
        val railH = 0.35f
        val hw = scene.floorWidth / 2f
        val hd = scene.floorDepth / 2f
        drawPrimitive(Gl3dPrimitive(GlMeshShape.CUBE, 0f, 0.1f, -hd, scene.floorWidth + 0.4f, railH, 0.4f, colorArgb = scene.floorAccentArgb, emissiveBoost = 0.18f, castShadow = false))
        drawPrimitive(Gl3dPrimitive(GlMeshShape.CUBE, 0f, 0.1f, hd, scene.floorWidth + 0.4f, railH, 0.4f, colorArgb = scene.floorAccentArgb, emissiveBoost = 0.18f, castShadow = false))
        drawPrimitive(Gl3dPrimitive(GlMeshShape.CUBE, -hw, 0.1f, 0f, 0.4f, railH, scene.floorDepth, colorArgb = scene.floorAccentArgb, emissiveBoost = 0.18f, castShadow = false))
        drawPrimitive(Gl3dPrimitive(GlMeshShape.CUBE, hw, 0.1f, 0f, 0.4f, railH, scene.floorDepth, colorArgb = scene.floorAccentArgb, emissiveBoost = 0.18f, castShadow = false))

        // Projected Ground Shadows (High / Medium quality)
        if (scene.quality != GraphicsQuality.LOW) {
            scene.primitives.forEach { prim ->
                if (prim.castShadow && prim.y > 0.02f) {
                    drawPrimitive(
                        Gl3dPrimitive(
                            shape = GlMeshShape.CYLINDER,
                            x = prim.x + 0.22f,
                            y = 0.02f,
                            z = prim.z + 0.18f,
                            sx = prim.sx * 0.94f,
                            sy = 0.02f,
                            sz = prim.sz * 0.94f,
                            rotY = prim.rotY,
                            colorArgb = 0xFF06080D,
                            emissiveBoost = -0.32f,
                            castShadow = false
                        )
                    )
                }
            }
        }

        // Scene geometry
        scene.primitives.forEach { drawPrimitive(it) }
    }

    private fun drawPrimitive(prim: Gl3dPrimitive) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, prim.x, prim.y, prim.z)
        if (prim.rotY != 0f) Matrix.rotateM(modelMatrix, 0, prim.rotY, 0f, 1f, 0f)
        if (prim.rotX != 0f) Matrix.rotateM(modelMatrix, 0, prim.rotX, 1f, 0f, 0f)
        if (prim.rotZ != 0f) Matrix.rotateM(modelMatrix, 0, prim.rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, prim.sx, prim.sy, prim.sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, modelMatrix, 0)
        val rgba = argbToFloats(prim.colorArgb)
        GLES20.glUniform4f(uColorHandle, rgba[0], rgba[1], rgba[2], rgba[3])
        GLES20.glUniform1f(uEmissiveHandle, prim.emissiveBoost)

        val (buf, count) = when (prim.shape) {
            GlMeshShape.CUBE -> cubeBuffer to cubeVertexCount
            GlMeshShape.SPHERE -> sphereBuffer to sphereVertexCount
            GlMeshShape.CYLINDER -> cylinderBuffer to cylinderVertexCount
        }
        val stride = 6 * 4
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        GLES20.glDisableVertexAttribArray(aPosHandle)
        GLES20.glDisableVertexAttribArray(aNormalHandle)
    }

    private fun buildCubeMesh() {
        val data = floatArrayOf(
            // Front (+Z)
            -0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f, 0.5f, 0.5f, 0f,0f,1f,
            -0.5f,-0.5f, 0.5f, 0f,0f,1f,   0.5f, 0.5f, 0.5f, 0f,0f,1f,  -0.5f, 0.5f, 0.5f, 0f,0f,1f,
            // Back (-Z)
             0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f, 0.5f,-0.5f, 0f,0f,-1f,
             0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f, 0.5f,-0.5f, 0f,0f,-1f,  0.5f, 0.5f,-0.5f, 0f,0f,-1f,
            // Left (-X)
            -0.5f,-0.5f,-0.5f,-1f,0f,0f,  -0.5f,-0.5f, 0.5f,-1f,0f,0f,  -0.5f, 0.5f, 0.5f,-1f,0f,0f,
            -0.5f,-0.5f,-0.5f,-1f,0f,0f,  -0.5f, 0.5f, 0.5f,-1f,0f,0f,  -0.5f, 0.5f,-0.5f,-1f,0f,0f,
            // Right (+X)
             0.5f,-0.5f, 0.5f, 1f,0f,0f,   0.5f,-0.5f,-0.5f, 1f,0f,0f,   0.5f, 0.5f,-0.5f, 1f,0f,0f,
             0.5f,-0.5f, 0.5f, 1f,0f,0f,   0.5f, 0.5f,-0.5f, 1f,0f,0f,   0.5f, 0.5f, 0.5f, 1f,0f,0f,
            // Top (+Y)
            -0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f,-0.5f, 0f,1f,0f,
            -0.5f, 0.5f, 0.5f, 0f,1f,0f,   0.5f, 0.5f,-0.5f, 0f,1f,0f,  -0.5f, 0.5f,-0.5f, 0f,1f,0f,
            // Bottom (-Y)
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f, 0.5f, 0f,-1f,0f,
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f,  0.5f,-0.5f, 0.5f, 0f,-1f,0f, -0.5f,-0.5f, 0.5f, 0f,-1f,0f
        )
        cubeVertexCount = data.size / 6
        cubeBuffer = toFloatBuffer(data)
    }

    private fun buildSphereMesh(stacks: Int, slices: Int) {
        val verts = ArrayList<Float>(stacks * slices * 36)
        val r = 0.5f
        for (i in 0 until stacks) {
            val phi1 = PI * i / stacks
            val phi2 = PI * (i + 1) / stacks
            for (j in 0 until slices) {
                val th1 = 2.0 * PI * j / slices
                val th2 = 2.0 * PI * (j + 1) / slices
                fun pt(phi: Double, th: Double): FloatArray {
                    val nx = (sin(phi) * cos(th)).toFloat()
                    val ny = cos(phi).toFloat()
                    val nz = (sin(phi) * sin(th)).toFloat()
                    return floatArrayOf(nx * r, ny * r, nz * r, nx, ny, nz)
                }
                val a = pt(phi1, th1)
                val b = pt(phi2, th1)
                val c = pt(phi2, th2)
                val d = pt(phi1, th2)
                verts.addAll(a.toList()); verts.addAll(b.toList()); verts.addAll(c.toList())
                verts.addAll(a.toList()); verts.addAll(c.toList()); verts.addAll(d.toList())
            }
        }
        sphereVertexCount = verts.size / 6
        sphereBuffer = toFloatBuffer(verts.toFloatArray())
    }

    private fun buildCylinderMesh(segments: Int) {
        val verts = ArrayList<Float>(segments * 72)
        val r = 0.5f
        for (i in 0 until segments) {
            val a1 = 2.0 * PI * i / segments
            val a2 = 2.0 * PI * (i + 1) / segments
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val c2 = cos(a2).toFloat(); val s2 = sin(a2).toFloat()
            // Side quad
            verts.addAll(listOf(c1 * r, -0.5f, s1 * r, c1, 0f, s1))
            verts.addAll(listOf(c2 * r, -0.5f, s2 * r, c2, 0f, s2))
            verts.addAll(listOf(c2 * r,  0.5f, s2 * r, c2, 0f, s2))
            verts.addAll(listOf(c1 * r, -0.5f, s1 * r, c1, 0f, s1))
            verts.addAll(listOf(c2 * r,  0.5f, s2 * r, c2, 0f, s2))
            verts.addAll(listOf(c1 * r,  0.5f, s1 * r, c1, 0f, s1))
            // Top cap
            verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f))
            verts.addAll(listOf(c2 * r, 0.5f, s2 * r, 0f, 1f, 0f))
            verts.addAll(listOf(c1 * r, 0.5f, s1 * r, 0f, 1f, 0f))
            // Bottom cap
            verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f))
            verts.addAll(listOf(c1 * r, -0.5f, s1 * r, 0f, -1f, 0f))
            verts.addAll(listOf(c2 * r, -0.5f, s2 * r, 0f, -1f, 0f))
        }
        cylinderVertexCount = verts.size / 6
        cylinderBuffer = toFloatBuffer(verts.toFloatArray())
    }

    private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr)
            position(0)
        }

    private fun compileShader(type: Int, code: String): Int =
        GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
        }

    private fun argbToFloats(argb: Long): FloatArray {
        val a = ((argb ushr 24) and 0xFF) / 255f
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return floatArrayOf(r, g, b, if (a <= 0f) 1f else a)
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec4 wp = uModelMatrix * aPosition;
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uCamPos;
            uniform float uEmissive;
            uniform float uIsFloor;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                vec3 v = normalize(uCamPos - vWorldPos);
                vec3 h = normalize(l + v);
                float diff = max(dot(n, l), 0.0);
                float spec = pow(max(dot(n, h), 0.0), 22.0) * 0.28;
                float rim = pow(1.0 - max(n.y, 0.0), 2.0) * 0.22;
                float gridBoost = 0.0;
                if (uIsFloor > 0.5) {
                    float gx = abs(fract(vWorldPos.x * 0.5) - 0.5);
                    float gz = abs(fract(vWorldPos.z * 0.5) - 0.5);
                    if (gx > 0.47 || gz > 0.47) gridBoost = 0.14;
                }
                float lit = clamp(0.30 + diff * 0.72 + spec + rim + uEmissive + gridBoost, 0.05, 1.55);
                gl_FragColor = vec4(uColor.rgb * lit, uColor.a);
            }
        """
    }
}
