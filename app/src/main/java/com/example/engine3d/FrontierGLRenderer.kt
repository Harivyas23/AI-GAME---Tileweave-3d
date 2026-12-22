package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun FrontierGLSurface(
    engine: FrontierGameEngine,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(engine) { FrontierGLRenderer(engine) }
    var surfaceRef: GLSurfaceView? = remember { null }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> surfaceRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> surfaceRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(2)
                preserveEGLContextOnPause = true
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                surfaceRef = this
            }
        },
        update = { view ->
            surfaceRef = view
        }
    )
}

private class MeshBuffer(data: FloatArray) {
    val vertexCount: Int = data.size / 9
    val vboId: Int

    init {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
        val fb: FloatBuffer = bb.asFloatBuffer()
        fb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, fb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }
}

class FrontierGLRenderer(private val engine: FrontierGameEngine) : GLSurfaceView.Renderer {

    private var worldProgram = 0
    private var skyProgram = 0

    // World shader handles
    private var uMVP = 0
    private var uModel = 0
    private var uLightDir = 0
    private var uSunColor = 0
    private var uSkyAmbient = 0
    private var uGroundAmbient = 0
    private var uFogColor = 0
    private var uFogDensity = 0
    private var uCamPos = 0
    private var uTint = 0
    private var uEmissive = 0
    private var uPointLightPos = 0
    private var uPointLightStrength = 0
    private var uDeadEyeFactor = 0
    private var aPos = 0
    private var aNormal = 0
    private var aColor = 0

    // Sky shader handles
    private var sPos = 0
    private var sTopColor = 0
    private var sMidColor = 0
    private var sHorizonColor = 0
    private var sSunDir = 0
    private var sSunColor = 0
    private var sCamForward = 0
    private var sDeadEye = 0
    private var sLightning = 0

    private lateinit var terrainMesh: MeshBuffer
    private lateinit var waterMesh: MeshBuffer
    private lateinit var staticPropsMesh: MeshBuffer
    private lateinit var unitBoxMesh: MeshBuffer
    private lateinit var skyQuadBuffer: FloatBuffer

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpVec = FloatArray(4)
    private val tmpOut = FloatArray(4)

    private var viewWidth = 1280
    private var viewHeight = 720
    private var lastFrameNanos = 0L

    private val rainSeeds = FloatArray(180 * 3) { i ->
        val h = ((i * 2654435761L) and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat()
        h
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        worldProgram = createProgram(WORLD_VERT, WORLD_FRAG)
        aPos = GLES20.glGetAttribLocation(worldProgram, "aPos")
        aNormal = GLES20.glGetAttribLocation(worldProgram, "aNormal")
        aColor = GLES20.glGetAttribLocation(worldProgram, "aColor")
        uMVP = GLES20.glGetUniformLocation(worldProgram, "uMVP")
        uModel = GLES20.glGetUniformLocation(worldProgram, "uModel")
        uLightDir = GLES20.glGetUniformLocation(worldProgram, "uLightDir")
        uSunColor = GLES20.glGetUniformLocation(worldProgram, "uSunColor")
        uSkyAmbient = GLES20.glGetUniformLocation(worldProgram, "uSkyAmbient")
        uGroundAmbient = GLES20.glGetUniformLocation(worldProgram, "uGroundAmbient")
        uFogColor = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(worldProgram, "uFogDensity")
        uCamPos = GLES20.glGetUniformLocation(worldProgram, "uCamPos")
        uTint = GLES20.glGetUniformLocation(worldProgram, "uTint")
        uEmissive = GLES20.glGetUniformLocation(worldProgram, "uEmissive")
        uPointLightPos = GLES20.glGetUniformLocation(worldProgram, "uPointLightPos")
        uPointLightStrength = GLES20.glGetUniformLocation(worldProgram, "uPointLightStrength")
        uDeadEyeFactor = GLES20.glGetUniformLocation(worldProgram, "uDeadEyeFactor")

        skyProgram = createProgram(SKY_VERT, SKY_FRAG)
        sPos = GLES20.glGetAttribLocation(skyProgram, "aPos")
        sTopColor = GLES20.glGetUniformLocation(skyProgram, "uTopColor")
        sMidColor = GLES20.glGetUniformLocation(skyProgram, "uMidColor")
        sHorizonColor = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
        sSunDir = GLES20.glGetUniformLocation(skyProgram, "uSunDir")
        sSunColor = GLES20.glGetUniformLocation(skyProgram, "uSunColor")
        sCamForward = GLES20.glGetUniformLocation(skyProgram, "uCamForward")
        sDeadEye = GLES20.glGetUniformLocation(skyProgram, "uDeadEye")
        sLightning = GLES20.glGetUniformLocation(skyProgram, "uLightning")

        terrainMesh = MeshBuffer(FrontierMeshBuilder.buildTerrainMesh(74))
        waterMesh = MeshBuffer(FrontierMeshBuilder.buildWaterMesh())
        staticPropsMesh = MeshBuffer(FrontierMeshBuilder.buildStaticPropsMesh())
        unitBoxMesh = MeshBuffer(FrontierMeshBuilder.buildUnitBox())

        val skyVerts = floatArrayOf(
            -1f, -1f, 1f, -1f, 1f, 1f,
            -1f, -1f, 1f, 1f, -1f, 1f
        )
        skyQuadBuffer = ByteBuffer.allocateDirect(skyVerts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        skyQuadBuffer.put(skyVerts).position(0)
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        val frame = engine.step(dt)
        val sky = computeAtmosphere(frame.timeOfDayHours, frame.weather, frame.lightningFlash)

        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, frame.camFov, aspect, 0.35f, 340f)

        val fwdX = -sin(frame.camYaw) * cos(frame.camPitch)
        val fwdY = sin(frame.camPitch)
        val fwdZ = -cos(frame.camYaw) * cos(frame.camPitch)

        Matrix.setLookAtM(
            viewMatrix, 0,
            frame.camX + frame.shakeX, frame.camY + frame.shakeY, frame.camZ,
            frame.camX + fwdX * 12f, frame.camY + fwdY * 12f, frame.camZ + fwdZ * 12f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform3f(sTopColor, sky.topR, sky.topG, sky.topB)
        GLES20.glUniform3f(sMidColor, sky.midR, sky.midG, sky.midB)
        GLES20.glUniform3f(sHorizonColor, sky.horR, sky.horG, sky.horB)
        GLES20.glUniform3f(sSunDir, sky.sunX, sky.sunY, sky.sunZ)
        GLES20.glUniform3f(sSunColor, sky.sunR, sky.sunG, sky.sunB)
        GLES20.glUniform3f(sCamForward, fwdX, fwdY, fwdZ)
        GLES20.glUniform1f(sDeadEye, frame.deadEyeBlend)
        GLES20.glUniform1f(sLightning, frame.lightningFlash)
        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glVertexAttribPointer(sPos, 2, GLES20.GL_FLOAT, false, 0, skyQuadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(sPos)
        GLES20.glDepthMask(true)

        // 2. 3D World Shader Setup
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniform3f(uLightDir, sky.sunX, sky.sunY, sky.sunZ)
        GLES20.glUniform3f(uSunColor, sky.sunR, sky.sunG, sky.sunB)
        GLES20.glUniform3f(uSkyAmbient, sky.ambTopR, sky.ambTopG, sky.ambTopB)
        GLES20.glUniform3f(uGroundAmbient, sky.ambBotR, sky.ambBotG, sky.ambBotB)
        GLES20.glUniform3f(uFogColor, sky.horR, sky.horG, sky.horB)
        GLES20.glUniform1f(uFogDensity, frame.weather.fogDensity)
        GLES20.glUniform3f(uCamPos, frame.camX, frame.camY, frame.camZ)
        GLES20.glUniform1f(uDeadEyeFactor, frame.deadEyeBlend)

        val fire = frame.activeCampfirePos
        if (fire != null) {
            val flicker = 0.85f + 0.25f * sin(frame.animClock * 13.7f) + 0.12f * cos(frame.animClock * 23.3f)
            GLES20.glUniform3f(uPointLightPos, fire.first, fire.second + 1.25f, fire.third)
            GLES20.glUniform1f(uPointLightStrength, flicker * 1.1f)
        } else {
            GLES20.glUniform1f(uPointLightStrength, 0f)
        }

        // Draw static meshes (Terrain, Water, Props/Town)
        Matrix.setIdentityM(modelMatrix, 0)
        GLES20.glUniform1f(uEmissive, 0f)
        GLES20.glUniform3f(uTint, 1f, 1f, 1f)
        drawBoundMesh(terrainMesh)
        drawBoundMesh(staticPropsMesh)
        GLES20.glUniform3f(uTint, 0.92f + 0.08f * sin(frame.animClock * 2f), 1.0f, 1.06f)
        drawBoundMesh(waterMesh)

        // Bind Unit Box VBO once for all articulated dynamic entities
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, unitBoxMesh.vboId)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aColor)
        val stride = 9 * 4
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, stride, 6 * 4)

        // 3. Stagecoach parked on Main Street!
        drawStagecoach(-1.2f, FrontierWorld.elevationAt(-1.2f, 2f), 2f, 0.1f)

        // 4. Campfire flickering flame cones
        for ((cx, cz) in FrontierWorld.campfires) {
            val cy = FrontierWorld.elevationAt(cx, cz)
            val pulse = 0.8f + 0.35f * sin(frame.animClock * 11f + cx)
            drawBox(cx, cy + 0.45f * pulse, cz, 0.42f, 0.72f * pulse, 0.42f, frame.animClock * 35f, 1.0f, 0.56f, 0.12f, 1.0f)
            drawBox(cx, cy + 0.72f * pulse, cz, 0.24f, 0.55f * pulse, 0.24f, -frame.animClock * 50f, 1.0f, 0.88f, 0.35f, 1.0f)
        }

        // 5. Golden Objective Beacon Pillar
        val mx = frame.missionX
        val mz = frame.missionZ
        if (mx != null && mz != null) {
            val my = FrontierWorld.elevationAt(mx, mz)
            val bob = sin(frame.animClock * 3.5f) * 0.5f
            drawBox(mx, my + 8f + bob, mz, 0.38f, 16f, 0.38f, frame.animClock * 40f, 0.96f, 0.72f, 0.24f, 0.85f)
            drawBox(mx, my + 16.5f + bob, mz, 1.3f, 1.3f, 1.3f, frame.animClock * 75f, 1.0f, 0.84f, 0.32f, 1.0f)
        }

        // 6. Horse & Cowboy Gunslinger
        drawHorse(frame.horseX, frame.horseY, frame.horseZ, frame.horseYaw, if (frame.mounted) frame.walkPhase else 0f, if (frame.mounted) frame.moveSpeed else 0f)
        val riderY = if (frame.mounted) frame.playerY + 1.18f else frame.playerY
        val riderStride = if (frame.mounted) 0f else frame.walkPhase
        drawCowboy(
            x = frame.playerX,
            y = riderY,
            z = frame.playerZ,
            yawRad = frame.playerYaw,
            stride = riderStride,
            coatR = 0.26f, coatG = 0.17f, coatB = 0.12f, // Weathered leather duster
            bandanaR = 0.78f, bandanaG = 0.22f, bandanaB = 0.18f,
            hatR = 0.20f, hatG = 0.14f, hatB = 0.10f,
            weapon = frame.equippedWeapon,
            muzzleFlash = frame.muzzleFlash,
            recoil = frame.recoilKick,
            mounted = frame.mounted
        )

        // 7. NPCs (Outlaws, Lawmen, Bison, Deer, Wolves, Grizzlies) + Project Dead Eye Markers
        val markers = mutableListOf<DeadEyeMarkerScreen>()
        for (npc in frame.npcs) {
            if (!npc.alive) continue
            val ny = FrontierWorld.elevationAt(npc.x, npc.z)
            val flash = npc.hitFlash > 0.01f
            when (npc.kind) {
                NpcKind.OUTLAW -> drawCowboy(
                    npc.x, ny, npc.z, npc.heading, npc.animPhase,
                    if (flash) 1f else 0.56f, if (flash) 0.35f else 0.16f, if (flash) 0.35f else 0.14f,
                    0.85f, 0.15f, 0.12f, 0.12f, 0.10f, 0.09f,
                    FrontierWeapon.CATTLEMAN, 0f, 0f, false
                )
                NpcKind.LAWMAN -> drawCowboy(
                    npc.x, ny, npc.z, npc.heading, npc.animPhase,
                    0.22f, 0.30f, 0.42f,
                    0.85f, 0.74f, 0.36f, 0.72f, 0.65f, 0.50f,
                    FrontierWeapon.REPEATER, 0f, 0f, false
                )
                NpcKind.BISON -> drawQuadruped(npc.x, ny, npc.z, npc.heading, npc.animPhase, 1.5f, 1.45f, 2.7f, if (flash) 0.9f else 0.26f, 0.17f, 0.11f, true)
                NpcKind.DEER -> drawQuadruped(npc.x, ny, npc.z, npc.heading, npc.animPhase, 0.68f, 0.85f, 1.45f, if (flash) 0.95f else 0.62f, 0.42f, 0.26f, false)
                NpcKind.WOLF -> drawQuadruped(npc.x, ny, npc.z, npc.heading, npc.animPhase, 0.55f, 0.62f, 1.25f, if (flash) 0.95f else 0.46f, 0.47f, 0.49f, false)
                NpcKind.GRIZZLY -> drawQuadruped(npc.x, ny, npc.z, npc.heading, npc.animPhase, 1.4f, 1.5f, 2.4f, if (flash) 0.95f else 0.34f, 0.21f, 0.13f, true)
            }

            if (npc.deadEyeMarked) {
                val headOffset = if (npc.kind == NpcKind.OUTLAW || npc.kind == NpcKind.LAWMAN) 1.55f else 1.15f
                projectToScreen(npc.x, ny + headOffset, npc.z)?.let { (sx, sy) ->
                    markers.add(DeadEyeMarkerScreen(npc.id, sx, sy))
                }
            }
        }
        engine.projectedDeadEyeMarkers = markers

        // 8. Online Multiplayer Cowboys from Firestore
        for (rp in frame.remotePlayers) {
            if (!rp.alive) continue
            val rx = FrontierWorld.fromCloudX(rp.worldX)
            val rz = FrontierWorld.fromCloudZ(rp.worldY)
            val ry = FrontierWorld.elevationAt(rx, rz)
            drawCowboy(
                rx, ry, rz, rp.heading.toFloat(), frame.animClock * 4f,
                0.18f, 0.48f, 0.58f,
                0.95f, 0.82f, 0.42f, 0.22f, 0.16f, 0.12f,
                FrontierWeapon.REPEATER, 0f, 0f, rp.driving
            )
        }

        // 9. 3D Bullet Tracers
        for (tr in frame.tracers) {
            val dx = tr.x2 - tr.x1
            val dy = tr.y2 - tr.y1
            val dz = tr.z2 - tr.z1
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
            val mxT = (tr.x1 + tr.x2) * 0.5f
            val myT = (tr.y1 + tr.y2) * 0.5f
            val mzT = (tr.z1 + tr.z2) * 0.5f
            val yaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val pitch = Math.toDegrees(-kotlin.math.atan2(dy.toDouble(), kotlin.math.hypot(dx, dz).toDouble())).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, mxT, myT, mzT)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
            val thick = if (tr.isEnemy) 0.11f else 0.085f
            Matrix.scaleM(modelMatrix, 0, thick, thick, len)
            drawUnitBoxWithModel(if (tr.isEnemy) 1f else 1f, if (tr.isEnemy) 0.25f else 0.85f, if (tr.isEnemy) 0.18f else 0.35f, 1.0f)
        }

        // 10. Particles (dust, embers, blood bursts)
        for (p in frame.particles) {
            val scale = p.size * (p.life / p.maxLife).coerceIn(0.1f, 1f)
            drawBox(p.x, p.y, p.z, scale, scale, scale, 0f, p.r, p.g, p.b, 0.72f)
        }

        // 11. 3D Slanted Rain Streaks during Frontier Rain / Storm
        if (frame.weather == FrontierWeather.PRAIRIE_RAIN || frame.weather == FrontierWeather.THUNDERSTORM) {
            val count = if (frame.weather == FrontierWeather.THUNDERSTORM) 160 else 90
            val speed = if (frame.weather == FrontierWeather.THUNDERSTORM) 28f else 21f
            for (i in 0 until count) {
                val base = i * 3
                val rx = frame.camX + (rainSeeds[base] - 0.5f) * 34f
                val rz = frame.camZ + (rainSeeds[base + 2] - 0.5f) * 34f
                val dropOffset = (rainSeeds[base + 1] * 22f - (frame.animClock * speed) % 22f + 22f) % 22f
                val ry = frame.camY - 6f + dropOffset
                drawBox(rx, ry, rz, 0.045f, 1.35f, 0.045f, 0f, 0.72f, 0.82f, 0.90f, 0.38f)
            }
        }

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawBoundMesh(mesh: MeshBuffer) {
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, mesh.vboId)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aColor)
        val stride = 9 * 4
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, stride, 6 * 4)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotYDeg: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawUnitBoxWithModel(r, g, b, emissive)
    }

    private fun drawUnitBoxWithModel(r: Float, g: Float, b: Float, emissive: Float) {
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uTint, r, g, b)
        GLES20.glUniform1f(uEmissive, emissive)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, unitBoxMesh.vertexCount)
    }

    private fun drawCowboy(
        x: Float, y: Float, z: Float,
        yawRad: Float, stride: Float,
        coatR: Float, coatG: Float, coatB: Float,
        bandanaR: Float, bandanaG: Float, bandanaB: Float,
        hatR: Float, hatG: Float, hatB: Float,
        weapon: FrontierWeapon,
        muzzleFlash: Float,
        recoil: Float,
        mounted: Boolean
    ) {
        val deg = Math.toDegrees(yawRad.toDouble()).toFloat()
        val swing = if (mounted) 0f else sin(stride) * 0.28f
        val bob = if (mounted) 0f else abs(sin(stride)) * 0.08f
        val fwdX = -sin(yawRad); val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad); val rightZ = -sin(yawRad)

        // Legs / Boots
        if (!mounted) {
            drawBox(x - rightX * 0.18f + fwdX * swing, y + 0.42f, z - rightZ * 0.18f + fwdZ * swing, 0.24f, 0.84f, 0.26f, deg, 0.17f, 0.20f, 0.28f)
            drawBox(x + rightX * 0.18f - fwdX * swing, y + 0.42f, z + rightZ * 0.18f - fwdZ * swing, 0.24f, 0.84f, 0.26f, deg, 0.17f, 0.20f, 0.28f)
        } else {
            drawBox(x - rightX * 0.48f, y + 0.12f, z - rightZ * 0.48f, 0.22f, 0.72f, 0.24f, deg, 0.17f, 0.20f, 0.28f)
            drawBox(x + rightX * 0.48f, y + 0.12f, z + rightZ * 0.48f, 0.22f, 0.72f, 0.24f, deg, 0.17f, 0.20f, 0.28f)
        }

        // Long Duster Coat / Torso
        drawBox(x, y + 1.08f + bob, z, 0.62f, 0.82f, 0.36f, deg, coatR, coatG, coatB)
        // Bandana neckerchief
        drawBox(x, y + 1.48f + bob, z, 0.42f, 0.14f, 0.38f, deg, bandanaR, bandanaG, bandanaB)
        // Head
        drawBox(x, y + 1.72f + bob, z, 0.34f, 0.34f, 0.34f, deg, 0.82f, 0.62f, 0.48f)
        // Iconic Wide-Brimmed Stetson Hat
        drawBox(x, y + 1.92f + bob, z, 0.76f, 0.08f, 0.78f, deg, hatR, hatG, hatB)
        drawBox(x, y + 2.08f + bob, z, 0.40f, 0.28f, 0.44f, deg, hatR * 0.9f, hatG * 0.9f, hatB * 0.9f)

        // Aimed Weapon on right shoulder + recoil
        val gunLen = when (weapon) {
            FrontierWeapon.REPEATER -> 1.15f
            FrontierWeapon.SHOTGUN -> 0.85f
            FrontierWeapon.BOW -> 0.75f
            else -> 0.58f
        }
        val gx = x + rightX * 0.36f + fwdX * (0.45f - recoil * 0.15f)
        val gy = y + 1.32f + bob
        val gz = z + rightZ * 0.36f + fwdZ * (0.45f - recoil * 0.15f)
        drawBox(gx, gy, gz, 0.10f, 0.12f, gunLen, deg, 0.16f, 0.15f, 0.15f)

        if (muzzleFlash > 0.05f) {
            val fx = gx + fwdX * (gunLen * 0.6f)
            val fz = gz + fwdZ * (gunLen * 0.6f)
            val fs = 0.28f + muzzleFlash * 0.35f
            drawBox(fx, gy, fz, fs, fs, fs, deg + 45f, 1.0f, 0.78f, 0.28f, 1.0f)
        }
    }

    private fun drawHorse(x: Float, y: Float, z: Float, yawRad: Float, stride: Float, speed: Float) {
        val deg = Math.toDegrees(yawRad.toDouble()).toFloat()
        val fwdX = -sin(yawRad); val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad); val rightZ = -sin(yawRad)
        val gallop = if (speed > 0.2f) sin(stride) * 0.38f else 0f
        val bodyBob = if (speed > 0.2f) abs(sin(stride)) * 0.14f else 0f

        // Muscular Chestnut Barrel Body
        drawBox(x, y + 1.25f + bodyBob, z, 0.78f, 0.74f, 2.05f, deg, 0.42f, 0.23f, 0.13f)
        // Leather Saddle & Blanket
        drawBox(x, y + 1.62f + bodyBob, z - 0.05f, 0.84f, 0.18f, 0.86f, deg, 0.68f, 0.22f, 0.16f)
        drawBox(x, y + 1.72f + bodyBob, z, 0.70f, 0.14f, 0.65f, deg, 0.26f, 0.16f, 0.09f)
        // Arched Neck & Head
        drawBox(x + fwdX * 0.92f, y + 1.72f + bodyBob, z + fwdZ * 0.92f, 0.40f, 0.92f, 0.56f, deg, 0.38f, 0.20f, 0.12f)
        drawBox(x + fwdX * 1.26f, y + 2.08f + bodyBob, z + fwdZ * 1.26f, 0.34f, 0.36f, 0.76f, deg, 0.42f, 0.23f, 0.13f)
        // White Blaze on forehead
        drawBox(x + fwdX * 1.62f, y + 2.12f + bodyBob, z + fwdZ * 1.62f, 0.14f, 0.28f, 0.12f, deg, 0.92f, 0.88f, 0.80f)
        // Mane & Flowing Tail
        drawBox(x + fwdX * 0.74f, y + 1.98f + bodyBob, z + fwdZ * 0.74f, 0.14f, 0.68f, 0.26f, deg, 0.12f, 0.08f, 0.06f)
        drawBox(x - fwdX * 1.12f, y + 1.02f + bodyBob, z - fwdZ * 1.12f, 0.18f, 0.85f, 0.24f, deg + gallop * 22f, 0.12f, 0.08f, 0.06f)

        // 4 Animated Legs
        drawBox(x - rightX * 0.28f + fwdX * (0.76f + gallop), y + 0.52f, z - rightZ * 0.28f + fwdZ * (0.76f + gallop), 0.18f, 1.04f, 0.18f, deg, 0.32f, 0.18f, 0.10f)
        drawBox(x + rightX * 0.28f + fwdX * (0.76f - gallop), y + 0.52f, z + rightZ * 0.28f + fwdZ * (0.76f - gallop), 0.18f, 1.04f, 0.18f, deg, 0.32f, 0.18f, 0.10f)
        drawBox(x - rightX * 0.28f + fwdX * (-0.76f - gallop), y + 0.52f, z - rightZ * 0.28f + fwdZ * (-0.76f - gallop), 0.18f, 1.04f, 0.18f, deg, 0.32f, 0.18f, 0.10f)
        drawBox(x + rightX * 0.28f + fwdX * (-0.76f + gallop), y + 0.52f, z + rightZ * 0.28f + fwdZ * (-0.76f + gallop), 0.18f, 1.04f, 0.18f, deg, 0.32f, 0.18f, 0.10f)
    }

    private fun drawQuadruped(
        x: Float, y: Float, z: Float,
        yawRad: Float, stride: Float,
        w: Float, h: Float, len: Float,
        r: Float, g: Float, b: Float,
        humped: Boolean
    ) {
        val deg = Math.toDegrees(yawRad.toDouble()).toFloat()
        val fwdX = -sin(yawRad); val fwdZ = -cos(yawRad)
        val sw = sin(stride) * 0.22f
        drawBox(x, y + h * 0.85f, z, w, h * 0.65f, len, deg, r, g, b)
        if (humped) {
            drawBox(x + fwdX * len * 0.22f, y + h * 1.18f, z + fwdZ * len * 0.22f, w * 0.92f, h * 0.5f, len * 0.45f, deg, r * 0.85f, g * 0.85f, b * 0.85f)
        }
        drawBox(x + fwdX * len * 0.58f, y + h * 0.98f, z + fwdZ * len * 0.58f, w * 0.58f, h * 0.48f, len * 0.35f, deg, r, g, b)
        drawBox(x + fwdX * (len * 0.32f + sw), y + h * 0.36f, z + fwdZ * (len * 0.32f + sw), w * 0.26f, h * 0.72f, w * 0.26f, deg, r * 0.78f, g * 0.78f, b * 0.78f)
        drawBox(x + fwdX * (-len * 0.32f - sw), y + h * 0.36f, z + fwdZ * (-len * 0.32f - sw), w * 0.26f, h * 0.72f, w * 0.26f, deg, r * 0.78f, g * 0.78f, b * 0.78f)
    }

    private fun drawStagecoach(x: Float, y: Float, z: Float, yawRad: Float) {
        val deg = Math.toDegrees(yawRad.toDouble()).toFloat()
        drawBox(x, y + 1.5f, z, 2.1f, 1.5f, 3.2f, deg, 0.54f, 0.18f, 0.13f) // Crimson stagecoach body
        drawBox(x, y + 2.35f, z, 2.25f, 0.22f, 3.35f, deg, 0.24f, 0.16f, 0.11f) // Roof rack
        for (wx in listOf(-1.18f, 1.18f)) {
            for (wz in listOf(-1.1f, 1.1f)) {
                drawBox(x + wx, y + 0.65f, z + wz, 0.18f, 1.25f, 1.25f, deg, 0.28f, 0.18f, 0.12f)
            }
        }
        drawBox(x, y + 1.5f, z + 1.65f, 0.9f, 0.65f, 0.1f, deg, 0.96f, 0.74f, 0.32f, 0.6f)
    }

    private fun projectToScreen(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        tmpVec[0] = wx; tmpVec[1] = wy; tmpVec[2] = wz; tmpVec[3] = 1f
        Matrix.multiplyMV(tmpOut, 0, vpMatrix, 0, tmpVec, 0)
        if (tmpOut[3] <= 0.1f) return null
        val ndcX = tmpOut[0] / tmpOut[3]
        val ndcY = tmpOut[1] / tmpOut[3]
        if (ndcX < -1.05f || ndcX > 1.05f || ndcY < -1.05f || ndcY > 1.05f) return null
        val sx = (ndcX * 0.5f + 0.5f)
        val sy = (0.5f - ndcY * 0.5f)
        return sx to sy
    }

    private data class Atmosphere(
        val topR: Float, val topG: Float, val topB: Float,
        val midR: Float, val midG: Float, val midB: Float,
        val horR: Float, val horG: Float, val horB: Float,
        val sunX: Float, val sunY: Float, val sunZ: Float,
        val sunR: Float, val sunG: Float, val sunB: Float,
        val ambTopR: Float, val ambTopG: Float, val ambTopB: Float,
        val ambBotR: Float, val ambBotG: Float, val ambBotB: Float
    )

    private fun computeAtmosphere(hour: Float, weather: FrontierWeather, flash: Float): Atmosphere {
        val sunAngle = ((hour - 6f) / 12f) * PI.toFloat()
        val sunY = sin(sunAngle)
        val sunX = cos(sunAngle) * 0.85f
        val sunZ = -0.52f // Sun sets in the West-Northwest behind the mesas & town!
        val len = sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ).coerceAtLeast(0.01f)
        val sx = sunX / len; val sy = sunY / len; val sz = sunZ / len

        val dayFactor = ((sy + 0.16f) / 0.55f).coerceIn(0f, 1f)
        val sunsetBand = (1f - abs(sy - 0.14f) / 0.28f).coerceIn(0f, 1f)
        val stormDark = when (weather) {
            FrontierWeather.THUNDERSTORM -> 0.48f
            FrontierWeather.PRAIRIE_RAIN -> 0.68f
            FrontierWeather.DUST_FOG -> 0.82f
            FrontierWeather.GOLDEN_CLEAR -> 1f
        }

        val topR = (0.04f + 0.16f * dayFactor + 0.18f * sunsetBand) * stormDark
        val topG = (0.06f + 0.30f * dayFactor + 0.08f * sunsetBand) * stormDark
        val topB = (0.14f + 0.52f * dayFactor - 0.06f * sunsetBand) * stormDark

        val midR = (0.10f + 0.36f * dayFactor + 0.42f * sunsetBand) * stormDark
        val midG = (0.12f + 0.42f * dayFactor + 0.14f * sunsetBand) * stormDark
        val midB = (0.20f + 0.50f * dayFactor - 0.10f * sunsetBand) * stormDark

        val horR = (0.16f + 0.50f * dayFactor + 0.48f * sunsetBand) * stormDark + flash * 0.3f
        val horG = (0.16f + 0.44f * dayFactor + 0.22f * sunsetBand) * stormDark + flash * 0.3f
        val horB = (0.22f + 0.38f * dayFactor - 0.10f * sunsetBand) * stormDark + flash * 0.4f

        val sunR = (0.55f + 0.45f * dayFactor + 0.25f * sunsetBand) * stormDark
        val sunG = (0.52f + 0.36f * dayFactor - 0.08f * sunsetBand) * stormDark
        val sunB = (0.55f + 0.22f * dayFactor - 0.35f * sunsetBand) * stormDark

        return Atmosphere(
            topR = topR, topG = topG, topB = topB,
            midR = midR, midG = midG, midB = midB,
            horR = horR.coerceAtMost(1f), horG = horG.coerceAtMost(1f), horB = horB.coerceAtMost(1f),
            sunX = sx, sunY = max(sy, -0.15f), sunZ = sz,
            sunR = sunR.coerceAtMost(1.2f), sunG = sunG.coerceAtMost(1.1f), sunB = sunB.coerceAtMost(1.0f),
            ambTopR = (0.20f + 0.26f * dayFactor + 0.12f * sunsetBand) * stormDark,
            ambTopG = (0.20f + 0.28f * dayFactor + 0.04f * sunsetBand) * stormDark,
            ambTopB = (0.28f + 0.30f * dayFactor) * stormDark,
            ambBotR = (0.14f + 0.18f * dayFactor + 0.08f * sunsetBand) * stormDark,
            ambBotG = (0.11f + 0.14f * dayFactor + 0.03f * sunsetBand) * stormDark,
            ambBotB = (0.09f + 0.10f * dayFactor) * stormDark
        )
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private companion object {
        const val SKY_VERT = """
            attribute vec2 aPos;
            varying vec2 vUv;
            void main() {
                vUv = aPos * 0.5 + 0.5;
                gl_Position = vec4(aPos, 0.999, 1.0);
            }
        """

        const val SKY_FRAG = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec3 uTopColor;
            uniform vec3 uMidColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCamForward;
            uniform float uDeadEye;
            uniform float uLightning;
            void main() {
                float h = clamp(vUv.y, 0.0, 1.0);
                vec3 sky = mix(uHorizonColor, uMidColor, smoothstep(0.0, 0.45, h));
                sky = mix(sky, uTopColor, smoothstep(0.35, 1.0, h));
                // Glowing low western sun disc aligned roughly with view azimuth
                vec2 sPos = vec2(0.5 + (uSunDir.x - uCamForward.x) * 0.42, clamp(0.46 + uSunDir.y * 0.52, 0.08, 0.92));
                float d = length((vUv - sPos) * vec2(1.4, 1.0));
                float glow = exp(-d * 6.5) * 0.65;
                float disc = smoothstep(0.055, 0.025, d);
                sky += uSunColor * (glow + disc * 0.95);
                sky += vec3(uLightning * 0.45);
                // Dead Eye golden sepia grading
                float lum = dot(sky, vec3(0.299, 0.587, 0.114));
                vec3 sepia = vec3(lum * 1.18, lum * 0.86, lum * 0.48);
                sky = mix(sky, sepia, uDeadEye * 0.72);
                gl_FragColor = vec4(sky, 1.0);
            }
        """

        const val WORLD_VERT = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        const val WORLD_FRAG = """
            precision mediump float;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            uniform vec3 uLightDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyAmbient;
            uniform vec3 uGroundAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uCamPos;
            uniform vec3 uTint;
            uniform float uEmissive;
            uniform vec3 uPointLightPos;
            uniform float uPointLightStrength;
            uniform float uDeadEyeFactor;
            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 base = vColor * uTint;
                float diff = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);
                vec3 lit = base * (ambient + uSunColor * diff * 1.18);

                // Warm flickering campfire point light!
                if (uPointLightStrength > 0.01) {
                    vec3 toLight = uPointLightPos - vWorldPos;
                    float dist = length(toLight);
                    float atten = uPointLightStrength / (1.0 + dist * dist * 0.055);
                    float pDiff = max(dot(N, normalize(toLight)), 0.0) * 0.75 + 0.25;
                    lit += base * vec3(1.0, 0.56, 0.18) * atten * pDiff * 1.65;
                }

                vec3 col = mix(lit, base * 1.35, uEmissive);

                // Exponential sunset distance fog
                float distCam = length(vWorldPos - uCamPos);
                float fogAmt = 1.0 - exp(-pow(distCam * uFogDensity, 1.5));
                col = mix(col, uFogColor, clamp(fogAmt, 0.0, 0.94));

                // Dead Eye amber-sepia contrast grading
                float lum = dot(col, vec3(0.299, 0.587, 0.114));
                vec3 sepia = vec3(lum * 1.24, lum * 0.88, lum * 0.44);
                col = mix(col, sepia, uDeadEyeFactor * 0.74);

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
