package com.example.zip3d

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

/**
 * Tactile 3D extruded perspective Zip puzzle board with exact inverse homography
 * hit-testing so dragging matches the tilted 3D tiles directly under your finger.
 */
@Composable
fun ZipBoard3D(
    level: ZipLevel,
    path: List<GridCell>,
    nextHintCell: GridCell?,
    solved: Boolean,
    tilt3dEnabled: Boolean,
    shakeTrigger: Int,
    onStepToCell: (GridCell) -> Unit,
    onTapCell: (GridCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val theme = level.theme

    var lastCanvasW by remember { mutableStateOf(1f) }
    var lastCanvasH by remember { mutableStateOf(1f) }

    val baseTiltDeg by animateFloatAsState(
        targetValue = if (tilt3dEnabled) 22f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
        label = "tilt3d"
    )

    val winWave = remember { Animatable(0f) }
    LaunchedEffect(solved, level.id) {
        if (solved) {
            winWave.snapTo(0f)
            winWave.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        } else {
            winWave.snapTo(0f)
        }
    }

    val introWave = remember { Animatable(0f) }
    LaunchedEffect(level.id) {
        introWave.snapTo(0f)
        introWave.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
    }

    val headPop = remember { Animatable(0f) }
    LaunchedEffect(path.size) {
        if (path.isNotEmpty()) {
            headPop.snapTo(1f)
            headPop.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        }
    }

    val infinite = rememberInfiniteTransition(label = "zipPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseVal"
    )
    val shimmerPos by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )

    val visitedSet = remember(path) { path.toHashSet() }
    val visitedIndex = remember(path) { path.withIndex().associate { (i, c) -> c to i } }
    val nextRequiredCheckpoint = remember(path, level) {
        var highest = 0
        for (c in path) {
            val num = level.checkpoints[c]
            if (num != null && num > highest) highest = num
        }
        (highest + 1).coerceAtMost(level.maxCheckpoint)
    }

    val numberPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    // Build rock-solid projection math helper matching canvas dimensions (zero shaking!)
    fun makeProjector(width: Float, height: Float): Projector3D {
        val boardSpan = min(width, height) * (if (tilt3dEnabled) 0.80f else 0.86f)
        val cellSize = boardSpan / level.size
        return Projector3D(
            cx = width * 0.5f,
            cy = height * (if (tilt3dEnabled) 0.49f else 0.50f),
            boardSpan = boardSpan,
            cellSize = cellSize,
            gridSize = level.size,
            pitchRad = Math.toRadians(baseTiltDeg.toDouble()).toFloat(),
            yawRad = 0f,
            cameraDist = boardSpan * 2.55f
        )
    }

    var lastDraggedCell by remember { mutableStateOf<GridCell?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(level.id, tilt3dEnabled, solved) {
                detectTapGestures { offset ->
                    if (solved) return@detectTapGestures
                    val proj = makeProjector(size.width.toFloat(), size.height.toFloat())
                    proj.screenToCell(offset.x, offset.y)?.let { cell ->
                        onTapCell(cell)
                    }
                }
            }
            .pointerInput(level.id, tilt3dEnabled, solved) {
                detectDragGestures(
                    onDragStart = { start ->
                        if (solved) return@detectDragGestures
                        lastDraggedCell = null
                        val proj = makeProjector(size.width.toFloat(), size.height.toFloat())
                        proj.screenToCell(start.x, start.y)?.let { cell ->
                            lastDraggedCell = cell
                            onStepToCell(cell)
                        }
                    },
                    onDragEnd = {
                        lastDraggedCell = null
                    },
                    onDragCancel = {
                        lastDraggedCell = null
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (solved) return@detectDragGestures
                        val pos = change.position
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val proj = makeProjector(w, h)
                        proj.screenToCell(pos.x, pos.y)?.let { cell ->
                            if (cell != lastDraggedCell) {
                                lastDraggedCell = cell
                                onStepToCell(cell)
                            }
                        }
                    }
                )
            }
    ) {
        lastCanvasW = size.width
        lastCanvasH = size.height
        val proj = makeProjector(size.width, size.height)
        val half = proj.boardSpan * 0.5f
        val framePad = proj.cellSize * 0.28f
        val plinthTopY = -proj.cellSize * 0.14f
        val plinthBotY = -proj.cellSize * 0.62f

        // 1. Soft grounded contact shadow underneath the 3D puzzle box
        drawQuad3D(
            proj,
            Vec3(-half - framePad * 1.15f, plinthBotY - 12f, -half - framePad * 0.9f),
            Vec3(half + framePad * 1.15f, plinthBotY - 12f, -half - framePad * 0.9f),
            Vec3(half + framePad * 1.25f, plinthBotY - 12f, half + framePad * 1.35f),
            Vec3(-half - framePad * 1.25f, plinthBotY - 12f, half + framePad * 1.35f),
            Color.Black.copy(alpha = 0.42f)
        )

        // 2. Sculpted 3D Indigo & Neon-Rimmed Toybox Tray
        drawExtrudedBox(
            proj = proj,
            x0 = -half - framePad, x1 = half + framePad,
            z0 = -half - framePad, z1 = half + framePad,
            yTop = plinthTopY, yBot = plinthBotY,
            topColor = Color(0xFF2D235C),
            frontColor = Color(0xFF17113A),
            sideColor = Color(0xFF21184D),
            borderColor = theme.pathCore.copy(alpha = 0.72f)
        )

        // 3. Draw 3D Extruded Tiles back-to-front (painter's order: row 0 -> size-1)
        val gap = proj.cellSize * 0.068f
        val tileBaseBot = plinthTopY
        val maxWaveIdx = (level.totalCells - 1).coerceAtLeast(1)

        for (r in 0 until level.size) {
            for (c in 0 until level.size) {
                val cell = GridCell(r, c)
                val vIdx = visitedIndex[cell]
                val isVisited = vIdx != null
                val isHead = path.isNotEmpty() && path.last() == cell
                val isHint = nextHintCell == cell

                val diagDelay = ((r + c).toFloat() / ((level.size - 1) * 2).coerceAtLeast(1)) * 0.45f
                val introT = ((introWave.value - diagDelay) / 0.55f).coerceIn(0f, 1f)
                val introLift = (1f - introT) * -proj.cellSize * 0.7f

                val wavePos = if (solved) {
                    val pIdx = vIdx ?: (r * level.size + c)
                    val delay = (pIdx.toFloat() / maxWaveIdx) * 0.65f
                    val local = ((winWave.value - delay) / 0.35f).coerceIn(0f, 1f)
                    sin(local * PI.toFloat()) * proj.cellSize * 0.28f
                } else 0f

                val tileTopY = introLift + when {
                    solved -> wavePos + 2f
                    isHead -> -proj.cellSize * 0.04f
                    isVisited -> -proj.cellSize * 0.025f
                    else -> 0f
                }

                val x0 = -half + c * proj.cellSize + gap
                val x1 = x0 + proj.cellSize - gap * 2f
                val z0 = -half + r * proj.cellSize + gap
                val z1 = z0 + proj.cellSize - gap * 2f

                val topColor = when {
                    solved -> lerpColor(Color(0xFFFFFFFF), theme.pathHighlight, 0.42f)
                    isHint -> Color(0xFFFFF0A6)
                    isVisited -> lerpColor(Color(0xFFFAF8FF), theme.pathCore, 0.28f)
                    else -> if ((r + c) % 2 == 0) Color(0xFFFFFFFF) else Color(0xFFECE9FA)
                }
                val frontColor = when {
                    isVisited -> lerpColor(Color(0xFF9F94C9), theme.pathDepth, 0.42f)
                    else -> Color(0xFFABA3D4)
                }
                val sideColor = when {
                    isVisited -> lerpColor(Color(0xFF8C80BA), theme.pathDepth, 0.38f)
                    else -> Color(0xFF968EC2)
                }

                drawExtrudedBox(
                    proj = proj,
                    x0 = x0, x1 = x1,
                    z0 = z0, z1 = z1,
                    yTop = tileTopY, yBot = tileBaseBot,
                    topColor = topColor,
                    frontColor = frontColor,
                    sideColor = sideColor,
                    borderColor = if (isHint) Color(0xFFE89B3C) else Color.White.copy(alpha = 0.45f)
                )

                // Subtle glowing pulse on hint tile
                if (isHint) {
                    val hc = proj.project(Vec3((x0 + x1) * 0.5f, tileTopY + 1f, (z0 + z1) * 0.5f))
                    drawCircle(
                        color = theme.pathCore.copy(alpha = 0.28f + 0.22f * pulse),
                        radius = proj.cellSize * (0.30f + 0.08f * pulse),
                        center = hc
                    )
                }
            }
        }

        // 4. Draw 3D Glowing Tubular Path Ribbon on top of tiles
        if (path.size >= 2) {
            val pathPts = path.map { cell ->
                val cx = -half + (cell.col + 0.5f) * proj.cellSize
                val cz = -half + (cell.row + 0.5f) * proj.cellSize
                proj.project(Vec3(cx, 2f, cz))
            }
            val ribbonPath = Path().apply {
                moveTo(pathPts.first().x, pathPts.first().y)
                for (i in 1 until pathPts.size) {
                    lineTo(pathPts[i].x, pathPts[i].y)
                }
            }
            val thick = proj.cellSize * 0.44f
            // Contact shadow under path tube
            val shadowPts = path.map { cell ->
                val cx = -half + (cell.col + 0.5f) * proj.cellSize
                val cz = -half + (cell.row + 0.5f) * proj.cellSize
                proj.project(Vec3(cx, -1.5f, cz + 3.5f))
            }
            val shadowPath = Path().apply {
                moveTo(shadowPts.first().x, shadowPts.first().y)
                for (i in 1 until shadowPts.size) lineTo(shadowPts[i].x, shadowPts[i].y)
            }
            drawPath(
                shadowPath,
                color = Color.Black.copy(alpha = 0.24f),
                style = Stroke(width = thick * 1.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Extruded outer rim depth
            drawPath(
                ribbonPath,
                color = theme.pathDepth,
                style = Stroke(width = thick * 1.04f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Main glowing 3D tube body
            drawPath(
                ribbonPath,
                color = theme.pathCore,
                style = Stroke(width = thick * 0.84f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Specular glossy ridge highlight
            drawPath(
                ribbonPath,
                color = theme.pathHighlight.copy(alpha = 0.78f),
                style = Stroke(width = thick * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            // Luminous animated shimmer orb traveling smoothly along the drawn path!
            val segCount = pathPts.size - 1
            val exactSeg = shimmerPos * segCount
            val segIdx = exactSeg.toInt().coerceIn(0, segCount - 1)
            val localT = (exactSeg - segIdx).coerceIn(0f, 1f)
            val pA = pathPts[segIdx]
            val pB = pathPts[segIdx + 1]
            val sparkCenter = Offset(pA.x + (pB.x - pA.x) * localT, pA.y + (pB.y - pA.y) * localT)
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = thick * 0.26f,
                center = sparkCenter
            )
            drawCircle(
                color = theme.pathHighlight.copy(alpha = 0.42f),
                radius = thick * 0.54f,
                center = sparkCenter
            )
        }

        // 5. Hint ghost connector arrow from current head -> next hint cell
        if (nextHintCell != null && path.isNotEmpty() && !solved) {
            val from = path.last()
            val p0 = proj.project(Vec3(-half + (from.col + 0.5f) * proj.cellSize, 4f, -half + (from.row + 0.5f) * proj.cellSize))
            val p1 = proj.project(Vec3(-half + (nextHintCell.col + 0.5f) * proj.cellSize, 4f, -half + (nextHintCell.row + 0.5f) * proj.cellSize))
            drawLine(
                color = theme.pathCore.copy(alpha = 0.55f + 0.4f * pulse),
                start = p0,
                end = p1,
                strokeWidth = proj.cellSize * 0.16f,
                cap = StrokeCap.Round
            )
        }

        // 6. Raised 3D Barrier Walls between blocked cells
        val wallThick = proj.cellSize * 0.13f
        val wallHeight = proj.cellSize * 0.22f
        for (wall in level.walls) {
            val a = wall.first
            val b = wall.second
            if (a.row == b.row) {
                // Vertical barrier between col and col+1
                val wx = -half + (a.col + 1) * proj.cellSize
                val wz0 = -half + a.row * proj.cellSize + gap * 0.6f
                val wz1 = -half + (a.row + 1) * proj.cellSize - gap * 0.6f
                drawExtrudedBox(
                    proj = proj,
                    x0 = wx - wallThick * 0.5f, x1 = wx + wallThick * 0.5f,
                    z0 = wz0, z1 = wz1,
                    yTop = wallHeight, yBot = -2f,
                    topColor = Color(0xFF4C3A30),
                    frontColor = Color(0xFF211712),
                    sideColor = Color(0xFF33251E),
                    borderColor = Color(0xFFD0A465).copy(alpha = 0.7f)
                )
            } else {
                // Horizontal barrier between row and row+1
                val wz = -half + (a.row + 1) * proj.cellSize
                val wx0 = -half + a.col * proj.cellSize + gap * 0.6f
                val wx1 = -half + (a.col + 1) * proj.cellSize - gap * 0.6f
                drawExtrudedBox(
                    proj = proj,
                    x0 = wx0, x1 = wx1,
                    z0 = wz - wallThick * 0.5f, z1 = wz + wallThick * 0.5f,
                    yTop = wallHeight, yBot = -2f,
                    topColor = Color(0xFF4C3A30),
                    frontColor = Color(0xFF211712),
                    sideColor = Color(0xFF33251E),
                    borderColor = Color(0xFFD0A465).copy(alpha = 0.7f)
                )
            }
        }

        // 7. Pulsing glow ring + pop burst at active path head
        if (path.isNotEmpty() && !solved) {
            val head = path.last()
            val hp = proj.project(Vec3(-half + (head.col + 0.5f) * proj.cellSize, 5f, -half + (head.row + 0.5f) * proj.cellSize))
            drawCircle(
                color = theme.pathHighlight.copy(alpha = 0.45f + 0.35f * pulse),
                radius = proj.cellSize * (0.31f + 0.06f * pulse),
                center = hp,
                style = Stroke(width = 4.5f)
            )
            if (headPop.value > 0.02f) {
                drawCircle(
                    color = theme.pathHighlight.copy(alpha = headPop.value * 0.72f),
                    radius = proj.cellSize * (0.28f + (1f - headPop.value) * 0.38f),
                    center = hp,
                    style = Stroke(width = 5f * headPop.value)
                )
            }
        }

        // 8. Sculpted 3D Glossy Candy Checkpoint Pins (1, 2, 3, ..., N)
        val pinRadius = proj.cellSize * 0.29f
        level.checkpoints.entries.sortedBy { it.key.row }.forEach { (cell, number) ->
            val isVisited = cell in visitedSet
            val isNext = !isVisited && number == nextRequiredCheckpoint && !solved
            val cx = -half + (cell.col + 0.5f) * proj.cellSize
            val cz = -half + (cell.row + 0.5f) * proj.cellSize
            val basePos = proj.project(Vec3(cx, 1f, cz))
            val topPos = proj.project(Vec3(cx, proj.cellSize * 0.16f, cz))

            // Shadow under pin
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = pinRadius * 1.10f,
                center = Offset(basePos.x, basePos.y + 4f)
            )
            // Next-target bright glow halo
            if (isNext || (path.isEmpty() && number == 1)) {
                drawCircle(
                    color = theme.pathCore.copy(alpha = 0.34f + 0.28f * pulse),
                    radius = pinRadius * (1.32f + 0.24f * pulse),
                    center = topPos
                )
            }
            // Pin outer extruded skirt
            drawCircle(
                color = if (isVisited) theme.pathDepth else Color(0xFF17113A),
                radius = pinRadius * 1.04f,
                center = basePos
            )
            // Pin top glossy candy cap
            val capColor = when {
                solved -> theme.pathCore
                isVisited -> theme.pathDepth
                number == 1 -> theme.pinActive
                else -> Color(0xFF282058)
            }
            drawCircle(
                color = capColor,
                radius = pinRadius,
                center = topPos
            )
            // Specular candy gloss highlight dot on upper-left rim
            drawCircle(
                color = Color.White.copy(alpha = 0.34f),
                radius = pinRadius * 0.22f,
                center = Offset(topPos.x - pinRadius * 0.32f, topPos.y - pinRadius * 0.34f)
            )
            // Luminous rim ring
            drawCircle(
                color = if (isNext || number == 1) theme.pathHighlight else Color.White.copy(alpha = 0.45f),
                radius = pinRadius * 0.89f,
                center = topPos,
                style = Stroke(width = 2.6f)
            )
            // Razor-sharp vector checkpoint number
            drawIntoCanvas { canvas ->
                numberPaint.textSize = pinRadius * 1.18f
                numberPaint.color = android.graphics.Color.WHITE
                val textY = topPos.y - (numberPaint.descent() + numberPaint.ascent()) * 0.5f
                canvas.nativeCanvas.drawText(number.toString(), topPos.x, textY, numberPaint)
            }
        }
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val ct = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * ct,
        green = a.green + (b.green - a.green) * ct,
        blue = a.blue + (b.blue - a.blue) * ct,
        alpha = a.alpha + (b.alpha - a.alpha) * ct
    )
}

private class Projector3D(
    val cx: Float,
    val cy: Float,
    val boardSpan: Float,
    val cellSize: Float,
    val gridSize: Int,
    val pitchRad: Float,
    val yawRad: Float,
    val cameraDist: Float
) {
    private val cp = cos(pitchRad)
    private val sp = sin(pitchRad)
    private val cyaw = cos(yawRad)
    private val syaw = sin(yawRad)

    fun project(v: Vec3): Offset {
        // 1. Subtle yaw around Y axis
        val x1 = v.x * cyaw + v.z * syaw
        val z1 = -v.x * syaw + v.z * cyaw
        // 2. Tabletop tilted back by pitchRad from pure top-down view:
        //    - row 0 (z1 < 0) sits UP and farther away (narrower)
        //    - row N-1 (z1 > 0) sits DOWN and closer (wider)
        //    - raised height (v.y > 0) extrudes UP and slightly closer
        val y2 = z1 * cp - v.y * cp
        val z2 = -z1 * sp - v.y * sp
        val scale = cameraDist / (cameraDist + z2).coerceAtLeast(10f)
        return Offset(cx + x1 * scale, cy + y2 * scale)
    }

    /**
     * Exact algebraic inverse onto the v.y = 0 tile top plane so touch dragging
     * aligns pixel-perfectly with the tilted 3D tiles under your fingertip.
     */
    fun screenToCell(sx: Float, sy: Float): GridCell? {
        val dx = sx - cx
        val dy = sy - cy
        val denom = cp * cameraDist + dy * sp
        if (abs(denom) < 1e-3f) return null
        val z1 = (dy * cameraDist) / denom
        val z2 = -z1 * sp
        val scale = cameraDist / (cameraDist + z2).coerceAtLeast(10f)
        val x1 = dx / scale
        val wx = x1 * cyaw - z1 * syaw
        val wz = x1 * syaw + z1 * cyaw
        val half = boardSpan * 0.5f
        val col = floor((wx + half) / cellSize).toInt()
        val row = floor((wz + half) / cellSize).toInt()
        return if (row in 0 until gridSize && col in 0 until gridSize) GridCell(row, col) else null
    }
}

private fun DrawScope.drawQuad3D(
    proj: Projector3D,
    p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
    color: Color,
    strokeColor: Color? = null,
    strokeWidth: Float = 1.2f
) {
    val a = proj.project(p0)
    val b = proj.project(p1)
    val c = proj.project(p2)
    val d = proj.project(p3)
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        lineTo(d.x, d.y)
        close()
    }
    drawPath(path, color = color)
    if (strokeColor != null) {
        drawPath(path, color = strokeColor, style = Stroke(width = strokeWidth))
    }
}

private fun DrawScope.drawExtrudedBox(
    proj: Projector3D,
    x0: Float, x1: Float,
    z0: Float, z1: Float,
    yTop: Float, yBot: Float,
    topColor: Color,
    frontColor: Color,
    sideColor: Color,
    borderColor: Color
) {
    // Visible front face (+Z)
    drawQuad3D(
        proj,
        Vec3(x0, yTop, z1), Vec3(x1, yTop, z1),
        Vec3(x1, yBot, z1), Vec3(x0, yBot, z1),
        frontColor
    )
    // Visible left/right side faces depending on camera sway
    if (proj.yawRad >= 0f) {
        drawQuad3D(
            proj,
            Vec3(x0, yTop, z0), Vec3(x0, yTop, z1),
            Vec3(x0, yBot, z1), Vec3(x0, yBot, z0),
            sideColor
        )
    } else {
        drawQuad3D(
            proj,
            Vec3(x1, yTop, z1), Vec3(x1, yTop, z0),
            Vec3(x1, yBot, z0), Vec3(x1, yBot, z1),
            sideColor
        )
    }
    // Top face (+Y)
    drawQuad3D(
        proj,
        Vec3(x0, yTop, z0), Vec3(x1, yTop, z0),
        Vec3(x1, yTop, z1), Vec3(x0, yTop, z1),
        topColor,
        strokeColor = borderColor,
        strokeWidth = 1.4f
    )
}
