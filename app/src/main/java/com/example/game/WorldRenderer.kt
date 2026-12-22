package com.example.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.ServerMode
import com.example.data.StructureType
import com.example.data.WeaponType
import com.example.ui.theme.AlpineSnow
import com.example.ui.theme.AlpineStone
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.DirtRoadBase
import com.example.ui.theme.DirtRoadTrack
import com.example.ui.theme.ForestFloorDeep
import com.example.ui.theme.ForestFloorMid
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowGround
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.MudTint
import com.example.ui.theme.OutpostFloor
import com.example.ui.theme.OutpostRoof
import com.example.ui.theme.OutpostWall
import com.example.ui.theme.ParchmentSand
import com.example.ui.theme.RiverDeep
import com.example.ui.theme.RiverFoam
import com.example.ui.theme.RiverShallow
import com.example.ui.theme.SignalEmber
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

fun DrawScope.renderTimberlineWorld(
    sim: WorldSimulation,
    textMeasurer: TextMeasurer,
    localUid: String
) {
    val w = size.width
    val h = size.height
    val zoom = (minOf(w, h) / 480f).coerceIn(0.85f, 1.45f)

    // Camera look-ahead + screen shake
    val shakeX = if (sim.screenShake > 0.2f) (sin(sim.globalTime * 71f) * sim.screenShake) else 0f
    val shakeY = if (sim.screenShake > 0.2f) (cos(sim.globalTime * 63f) * sim.screenShake) else 0f
    val lookAhead = if (sim.drivingVehicleId != null) 42f else 18f
    val camX = sim.playerX + cos(sim.playerHeading) * lookAhead + shakeX
    val camY = sim.playerY + sin(sim.playerHeading) * lookAhead + shakeY

    fun toScreenX(wx: Float): Float = (wx - camX) * zoom + w * 0.5f
    fun toScreenY(wy: Float): Float = (wy - camY) * zoom + h * 0.5f

    val isWet = sim.weather == WeatherState.RAIN || sim.weather == WeatherState.STORM
    val wetness = if (isWet) 0.24f else 0f

    // 1. Biome Terrain Tiles (optimized visible viewport culling)
    val tileSize = 96f
    val minTx = floor((camX - w * 0.55f / zoom) / tileSize).toInt().coerceAtLeast(0)
    val maxTx = floor((camX + w * 0.55f / zoom) / tileSize).toInt().coerceAtMost((WORLD_SIZE / tileSize).toInt())
    val minTy = floor((camY - h * 0.55f / zoom) / tileSize).toInt().coerceAtLeast(0)
    val maxTy = floor((camY + h * 0.55f / zoom) / tileSize).toInt().coerceAtMost((WORLD_SIZE / tileSize).toInt())

    for (ty in minTy..maxTy) {
        for (tx in minTx..maxTx) {
            val wx = tx * tileSize + tileSize * 0.5f
            val wy = ty * tileSize + tileSize * 0.5f
            val elev = WorldGenerator.elevationAt(wx, wy)
            var baseColor = when {
                elev > 0.80f -> lerp(AlpineStone, AlpineSnow, ((elev - 0.80f) / 0.14f).coerceIn(0f, 1f))
                elev > 0.70f -> lerp(ForestFloorDeep, AlpineStone, ((elev - 0.70f) / 0.10f).coerceIn(0f, 1f))
                elev > 0.54f -> lerp(ForestFloorMid, ForestFloorDeep, ((elev - 0.54f) / 0.16f).coerceIn(0f, 1f))
                else -> lerp(MeadowGround, ForestFloorMid, (elev / 0.54f).coerceIn(0f, 1f))
            }
            if (wetness > 0f) {
                baseColor = lerp(baseColor, MudTint, wetness * 0.6f)
            }
            val sx = toScreenX(tx * tileSize)
            val sy = toScreenY(ty * tileSize)
            drawRect(
                color = baseColor,
                topLeft = Offset(sx - 1f, sy - 1f),
                size = Size(tileSize * zoom + 2f, tileSize * zoom + 2f)
            )
            // Subtle topographic contour highlight on ridges
            if (elev > 0.62f && (tx + ty) % 2 == 0) {
                drawLine(
                    color = Color.White.copy(alpha = 0.045f),
                    start = Offset(sx, sy + tileSize * zoom * 0.4f),
                    end = Offset(sx + tileSize * zoom, sy + tileSize * zoom * 0.25f),
                    strokeWidth = 1.5f
                )
            }
        }
    }

    // 2. Dirt Roads & Tire Ruts
    for (r in WorldGenerator.roads) {
        val sx1 = toScreenX(r.x1)
        val sy1 = toScreenY(r.y1)
        val sx2 = toScreenX(r.x2)
        val sy2 = toScreenY(r.y2)
        drawLine(
            color = if (isWet) lerp(DirtRoadBase, MudTint, 0.4f) else DirtRoadBase,
            start = Offset(sx1, sy1),
            end = Offset(sx2, sy2),
            strokeWidth = r.width * zoom,
            cap = StrokeCap.Round
        )
        drawLine(
            color = DirtRoadTrack.copy(alpha = 0.45f),
            start = Offset(sx1, sy1),
            end = Offset(sx2, sy2),
            strokeWidth = r.width * 0.48f * zoom,
            cap = StrokeCap.Round
        )
    }

    // 3. Glacial River with Animated Downstream Flow Foam
    val riverPath = Path()
    WorldGenerator.riverPoints.forEachIndexed { idx, pt ->
        val sx = toScreenX(pt.x)
        val sy = toScreenY(pt.y)
        if (idx == 0) riverPath.moveTo(sx, sy) else riverPath.lineTo(sx, sy)
    }
    drawPath(
        path = riverPath,
        color = RiverShallow.copy(alpha = 0.92f),
        style = Stroke(width = 118f * zoom, cap = StrokeCap.Round)
    )
    drawPath(
        path = riverPath,
        color = RiverDeep,
        style = Stroke(width = 84f * zoom, cap = StrokeCap.Round)
    )
    val flowPhase = (sim.globalTime * 42f) % 100f
    for (i in 0 until WorldGenerator.riverPoints.size - 1) {
        val pt = WorldGenerator.riverPoints[i]
        val sx = toScreenX(pt.x + pt.flowX * flowPhase)
        val sy = toScreenY(pt.y + pt.flowY * flowPhase)
        if (sx in -120f..(w + 120f) && sy in -120f..(h + 120f)) {
            drawLine(
                color = RiverFoam.copy(alpha = 0.35f),
                start = Offset(sx, sy),
                end = Offset(sx + pt.flowX * 26f * zoom, sy + pt.flowY * 26f * zoom),
                strokeWidth = 3f * zoom,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(sx + 20f * zoom, sy - 8f * zoom),
                end = Offset(sx + (20f + pt.flowX * 18f) * zoom, sy + (-8f + pt.flowY * 18f) * zoom),
                strokeWidth = 2f * zoom,
                cap = StrokeCap.Round
            )
        }
    }

    // 4. Particles underneath actors (footprints, tire tracks, ripples)
    for (pt in sim.particles) {
        if (pt.kind != ParticleKind.TRACK && pt.kind != ParticleKind.RIPPLE) continue
        val sx = toScreenX(pt.x)
        val sy = toScreenY(pt.y)
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        if (pt.kind == ParticleKind.TRACK) {
            drawCircle(
                color = Color.Black.copy(alpha = alpha * 0.25f),
                radius = pt.size * zoom,
                center = Offset(sx, sy)
            )
        } else {
            drawCircle(
                color = RiverFoam.copy(alpha = alpha * 0.48f),
                radius = (pt.size + (1f - alpha) * 16f) * zoom,
                center = Offset(sx, sy),
                style = Stroke(width = 1.6f * zoom)
            )
        }
    }

    // 5. Abandoned Buildings & Outposts
    for (b in WorldGenerator.buildings) {
        val sx = toScreenX(b.x - b.width * 0.5f)
        val sy = toScreenY(b.y - b.height * 0.5f)
        val bw = b.width * zoom
        val bh = b.height * zoom
        if (sx > w + 60f || sx + bw < -60f || sy > h + 60f || sy + bh < -60f) continue

        // Cast ground shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.34f),
            topLeft = Offset(sx + 10f * zoom, sy + 12f * zoom),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(6f * zoom)
        )
        // Concrete floor slab
        drawRoundRect(
            color = OutpostFloor,
            topLeft = Offset(sx, sy),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4f * zoom)
        )
        // Walls
        drawRoundRect(
            color = OutpostWall,
            topLeft = Offset(sx, sy),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(4f * zoom),
            style = Stroke(width = 6f * zoom)
        )
        val playerInside = sim.playerX in (b.x - b.width * 0.5f)..(b.x + b.width * 0.5f) &&
            sim.playerY in (b.y - b.height * 0.5f)..(b.y + b.height * 0.5f)
        if (!b.isRoofOpen && !playerInside) {
            drawRoundRect(
                color = OutpostRoof.copy(alpha = 0.92f),
                topLeft = Offset(sx + 4f * zoom, sy + 4f * zoom),
                size = Size(bw - 8f * zoom, bh - 8f * zoom),
                cornerRadius = CornerRadius(3f * zoom)
            )
            // Roof ridge seam
            drawLine(
                color = Color.Black.copy(alpha = 0.35f),
                start = Offset(sx + 6f * zoom, sy + bh * 0.5f),
                end = Offset(sx + bw - 6f * zoom, sy + bh * 0.5f),
                strokeWidth = 2.5f * zoom
            )
        }
        val label = textMeasurer.measure(
            text = b.name.uppercase(),
            style = TextStyle(color = ParchmentSand.copy(alpha = 0.65f), fontSize = (9f).sp, fontWeight = FontWeight.Bold)
        )
        drawText(
            label,
            topLeft = Offset(toScreenX(b.x) - label.size.width * 0.5f, sy - 16f * zoom)
        )
    }

    // 6. Player-Built Structures (Solo + Multiplayer Synced!)
    for (s in sim.structures) {
        val sx = toScreenX(s.x)
        val sy = toScreenY(s.y)
        if (sx < -80f || sx > w + 80f || sy < -80f || sy > h + 80f) continue
        val r = s.type.radius * zoom

        when (s.type) {
            StructureType.CAMPFIRE -> {
                // Warm ground glow pool
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SignalEmber.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(sx, sy),
                        radius = 86f * zoom
                    ),
                    radius = 86f * zoom,
                    center = Offset(sx, sy)
                )
                // Stone ring
                for (i in 0 until 7) {
                    val a = i * (2f * PI.toFloat() / 7f)
                    drawCircle(
                        color = AlpineStone,
                        radius = 5f * zoom,
                        center = Offset(sx + cos(a) * r * 0.72f, sy + sin(a) * r * 0.72f)
                    )
                }
                val flicker = 0.85f + sin(sim.globalTime * 19f + s.x) * 0.16f
                drawCircle(color = SignalEmber, radius = 9f * zoom * flicker, center = Offset(sx, sy))
                drawCircle(color = Color(0xFFFEF08A), radius = 4.5f * zoom * flicker, center = Offset(sx, sy))
            }
            StructureType.TENT -> {
                drawCircle(Color.Black.copy(alpha = 0.25f), r * 1.05f, Offset(sx + 5f, sy + 6f))
                drawRoundRect(
                    color = Color(0xFFD97706),
                    topLeft = Offset(sx - r, sy - r * 0.75f),
                    size = Size(r * 2f, r * 1.5f),
                    cornerRadius = CornerRadius(5f * zoom)
                )
                drawLine(Color(0xFFFEF3C7), Offset(sx - r, sy), Offset(sx + r, sy), strokeWidth = 2.5f * zoom)
            }
            StructureType.CABIN -> {
                drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(sx - r + 6f, sy - r * 0.85f + 8f), Size(r * 2f, r * 1.7f), CornerRadius(6f * zoom))
                drawRoundRect(Color(0xFF6B4423), Offset(sx - r, sy - r * 0.85f), Size(r * 2f, r * 1.7f), CornerRadius(5f * zoom))
                drawRoundRect(Color(0xFF422814), Offset(sx - r, sy - r * 0.85f), Size(r * 2f, r * 1.7f), CornerRadius(5f * zoom), style = Stroke(3f * zoom))
                drawLine(Color(0xFF8C5A32), Offset(sx - r + 4f, sy), Offset(sx + r - 4f, sy), strokeWidth = 3f * zoom)
                // Warm window light
                drawCircle(SignalEmber.copy(alpha = 0.7f), 5f * zoom, Offset(sx + r * 0.5f, sy + r * 0.4f))
            }
            StructureType.WALL -> {
                rotate(degrees = (s.rotation * 180f / PI.toFloat()), pivot = Offset(sx, sy)) {
                    drawRoundRect(Color(0xFF78512A), Offset(sx - r * 1.3f, sy - r * 0.35f), Size(r * 2.6f, r * 0.7f), CornerRadius(3f * zoom))
                }
            }
            StructureType.TOWER -> {
                drawCircle(Color.Black.copy(alpha = 0.35f), r * 1.1f, Offset(sx + 8f, sy + 9f))
                drawRoundRect(Color(0xFF5A4028), Offset(sx - r, sy - r), Size(r * 2f, r * 2f), CornerRadius(4f * zoom))
                drawRoundRect(SignalEmber.copy(alpha = 0.85f), Offset(sx - r * 0.5f, sy - r * 0.5f), Size(r, r), CornerRadius(3f * zoom), style = Stroke(2.5f * zoom))
            }
            StructureType.WORKBENCH, StructureType.STORAGE -> {
                drawRoundRect(Color(0xFF6B5340), Offset(sx - r, sy - r * 0.7f), Size(r * 2f, r * 1.4f), CornerRadius(4f * zoom))
                drawRoundRect(ParchmentSand.copy(alpha = 0.4f), Offset(sx - r, sy - r * 0.7f), Size(r * 2f, r * 1.4f), CornerRadius(4f * zoom), style = Stroke(2f * zoom))
            }
        }
    }

    // 7. Build Mode Ghost Preview
    sim.buildBlueprint?.let { bp ->
        val px = toScreenX(sim.buildPreviewX)
        val py = toScreenY(sim.buildPreviewY)
        val ghostColor = if (sim.buildPreviewValid) MeadowSage else CrimsonFlare
        drawCircle(
            color = ghostColor.copy(alpha = 0.25f),
            radius = bp.radius * zoom,
            center = Offset(px, py)
        )
        drawCircle(
            color = ghostColor,
            radius = bp.radius * zoom,
            center = Offset(px, py),
            style = Stroke(width = 2.5f * zoom)
        )
    }

    // 8. World Resource Bases (Boulders, Berry Bushes, Supply Crates)
    for (r in sim.resources) {
        if (r.hp <= 0) continue
        if (r.kind == ResourceKind.TREE_PINE || r.kind == ResourceKind.TREE_SPRUCE) continue
        val sx = toScreenX(r.x)
        val sy = toScreenY(r.y)
        if (sx < -60f || sx > w + 60f || sy < -60f || sy > h + 60f) continue
        val rad = r.radius * zoom
        when (r.kind) {
            ResourceKind.BOULDER_STONE, ResourceKind.BOULDER_ORE -> {
                drawCircle(Color.Black.copy(alpha = 0.28f), rad, Offset(sx + 4f * zoom, sy + 5f * zoom))
                drawCircle(if (r.hitFlash > 0f) Color.White else if (r.kind == ResourceKind.BOULDER_ORE) Color(0xFF475569) else Color(0xFF717A77), rad, Offset(sx, sy))
                if (r.kind == ResourceKind.BOULDER_ORE) {
                    drawCircle(SignalEmber.copy(alpha = 0.85f), rad * 0.26f, Offset(sx - rad * 0.3f, sy - rad * 0.2f))
                    drawCircle(GlacierCyan.copy(alpha = 0.75f), rad * 0.2f, Offset(sx + rad * 0.28f, sy + rad * 0.16f))
                }
            }
            ResourceKind.BERRY_BUSH -> {
                drawCircle(Color(0xFF21522B), rad, Offset(sx, sy))
                drawCircle(Color(0xFF2D6A38), rad * 0.75f, Offset(sx - 2f, sy - 2f))
                drawCircle(CrimsonFlare, 3f * zoom, Offset(sx - 5f * zoom, sy - 2f * zoom))
                drawCircle(CrimsonFlare, 2.8f * zoom, Offset(sx + 4f * zoom, sy + 3f * zoom))
                drawCircle(Color(0xFF9333EA), 2.6f * zoom, Offset(sx + 3f * zoom, sy - 5f * zoom))
            }
            ResourceKind.SUPPLY_CRATE -> {
                drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(sx - rad + 4f, sy - rad + 5f), Size(rad * 2f, rad * 2f), CornerRadius(3f * zoom))
                drawRoundRect(Color(0xFF3F4D36), Offset(sx - rad, sy - rad), Size(rad * 2f, rad * 2f), CornerRadius(3f * zoom))
                drawRoundRect(SignalEmber, Offset(sx - rad, sy - rad), Size(rad * 2f, rad * 2f), CornerRadius(3f * zoom), style = Stroke(2f * zoom))
                drawLine(SignalEmber, Offset(sx - rad * 0.6f, sy), Offset(sx + rad * 0.6f, sy), strokeWidth = 2f * zoom)
            }
            else -> Unit
        }
    }

    // 9. Vehicles (4x4 Overland Truck & Trail ATV)
    for (v in sim.vehicles) {
        val sx = toScreenX(v.x)
        val sy = toScreenY(v.y)
        if (sx < -120f || sx > w + 120f || sy < -120f || sy > h + 120f) continue
        rotate(degrees = v.heading * 180f / PI.toFloat(), pivot = Offset(sx, sy)) {
            val len = v.kind.length * zoom
            val wid = v.kind.width * zoom
            // Headlight beam cones
            if (v.headlightsOn || v.occupied) {
                val cone = Path().apply {
                    moveTo(sx + len * 0.45f, sy - wid * 0.3f)
                    lineTo(sx + len * 3.8f, sy - wid * 1.9f)
                    lineTo(sx + len * 3.8f, sy + wid * 1.9f)
                    lineTo(sx + len * 0.45f, sy + wid * 0.3f)
                    close()
                }
                drawPath(
                    cone,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFFFEF08A).copy(alpha = 0.28f), Color.Transparent),
                        startX = sx + len * 0.4f,
                        endX = sx + len * 3.8f
                    )
                )
            }
            // Shadow
            drawRoundRect(Color.Black.copy(alpha = 0.38f), Offset(sx - len * 0.5f + 4f, sy - wid * 0.5f + 5f), Size(len, wid), CornerRadius(5f * zoom))
            // Knobby tires
            val tireW = len * 0.24f
            val tireH = 6f * zoom
            drawRect(Color(0xFF18181B), Offset(sx + len * 0.18f, sy - wid * 0.58f), Size(tireW, tireH))
            drawRect(Color(0xFF18181B), Offset(sx + len * 0.18f, sy + wid * 0.58f - tireH), Size(tireW, tireH))
            drawRect(Color(0xFF18181B), Offset(sx - len * 0.38f, sy - wid * 0.58f), Size(tireW, tireH))
            drawRect(Color(0xFF18181B), Offset(sx - len * 0.38f, sy + wid * 0.58f - tireH), Size(tireW, tireH))
            // Chassis body
            val bodyColor = if (v.kind == VehicleKind.TRUCK_4X4) Color(0xFF5C6B4B) else SignalEmber
            drawRoundRect(bodyColor, Offset(sx - len * 0.5f, sy - wid * 0.48f), Size(len, wid * 0.96f), CornerRadius(5f * zoom))
            // Windshield
            drawRoundRect(Color(0xFF1E293B), Offset(sx + len * 0.08f, sy - wid * 0.36f), Size(len * 0.2f, wid * 0.72f), CornerRadius(2f * zoom))
            // Roof rack / roll bar
            drawRoundRect(Color(0xFF273022), Offset(sx - len * 0.3f, sy - wid * 0.36f), Size(len * 0.32f, wid * 0.72f), CornerRadius(3f * zoom))
        }
    }

    // 10. Wildlife & Armed Outpost Raiders
    for (e in sim.wildlife) {
        if (!e.alive) continue
        val sx = toScreenX(e.x)
        val sy = toScreenY(e.y)
        if (sx < -60f || sx > w + 60f || sy < -60f || sy > h + 60f) continue
        val rad = e.kind.radius * zoom
        rotate(degrees = e.heading * 180f / PI.toFloat(), pivot = Offset(sx, sy)) {
            drawCircle(Color.Black.copy(alpha = 0.28f), rad, Offset(sx + 3f, sy + 4f))
            val color = if (e.hitFlash > 0f) Color.White else when (e.kind) {
                WildlifeKind.STAG -> Color(0xFFB48356)
                WildlifeKind.WOLF -> Color(0xFF64748B)
                WildlifeKind.BEAR -> Color(0xFF4A2E19)
                WildlifeKind.RAIDER -> Color(0xFF991B1B)
            }
            drawOval(color, Offset(sx - rad, sy - rad * 0.72f), Size(rad * 2f, rad * 1.44f))
            when (e.kind) {
                WildlifeKind.STAG -> {
                    // Antlers
                    drawLine(ParchmentSand, Offset(sx + rad * 0.5f, sy - 4f * zoom), Offset(sx + rad * 1.15f, sy - 10f * zoom), strokeWidth = 2f * zoom)
                    drawLine(ParchmentSand, Offset(sx + rad * 0.5f, sy + 4f * zoom), Offset(sx + rad * 1.15f, sy + 10f * zoom), strokeWidth = 2f * zoom)
                }
                WildlifeKind.WOLF -> {
                    drawCircle(Color(0xFF1E293B), rad * 0.4f, Offset(sx + rad * 0.65f, sy))
                }
                WildlifeKind.BEAR -> {
                    drawCircle(Color(0xFF2D1B0E), rad * 0.48f, Offset(sx + rad * 0.6f, sy))
                }
                WildlifeKind.RAIDER -> {
                    drawLine(Color(0xFFCBD5E1), Offset(sx, sy + 4f * zoom), Offset(sx + rad * 1.6f, sy + 4f * zoom), strokeWidth = 3f * zoom)
                    if (e.state == AiState.CHASE) {
                        drawLine(CrimsonFlare.copy(alpha = 0.4f), Offset(sx + rad * 1.5f, sy + 4f * zoom), Offset(sx + rad * 5f, sy + 4f * zoom), strokeWidth = 1.4f)
                    }
                }
            }
        }
        if (e.hp < e.maxHp) {
            val bw = 34f * zoom
            val pct = (e.hp.toFloat() / e.maxHp.toFloat()).coerceIn(0f, 1f)
            drawRect(Color.Black.copy(alpha = 0.7f), Offset(sx - bw * 0.5f, sy - rad - 10f * zoom), Size(bw, 4f * zoom))
            drawRect(CrimsonFlare, Offset(sx - bw * 0.5f, sy - rad - 10f * zoom), Size(bw * pct, 4f * zoom))
        }
    }

    // 11. Live Online Multiplayer Survivors (Co-op / PvP)
    for (rp in sim.remotePlayers) {
        if (rp.userId == localUid || !rp.alive) continue
        val sx = toScreenX(rp.worldX.toFloat())
        val sy = toScreenY(rp.worldY.toFloat())
        if (sx < -60f || sx > w + 60f || sy < -60f || sy > h + 60f) continue
        val isEnemy = sim.activeServerMode == ServerMode.PVP || sim.activeServerMode == ServerMode.HARDCORE
        val badgeColor = if (isEnemy) CrimsonFlare else GlacierCyan
        drawCircle(badgeColor.copy(alpha = 0.28f), 22f * zoom, Offset(sx, sy))
        drawCircle(badgeColor, 13f * zoom, Offset(sx, sy))
        drawCircle(ParchmentSand, 5f * zoom, Offset(sx + cos(rp.heading.toFloat()) * 11f * zoom, sy + sin(rp.heading.toFloat()) * 11f * zoom))
        val tag = textMeasurer.measure(
            rp.callsign,
            TextStyle(color = badgeColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        )
        drawText(tag, topLeft = Offset(sx - tag.size.width * 0.5f, sy - 28f * zoom))
    }

    // 12. Local Player Survivor (when on foot)
    if (sim.drivingVehicleId == null) {
        val px = toScreenX(sim.playerX)
        val py = toScreenY(sim.playerY)
        val stride = sin(sim.playerStridePhase) * 5f * zoom

        // Warm flashlight cone at night/fog
        if (sim.timeOfDayHours < 6.5f || sim.timeOfDayHours > 18.2f || sim.weather == WeatherState.FOG || sim.weather == WeatherState.STORM) {
            rotate(degrees = sim.playerHeading * 180f / PI.toFloat(), pivot = Offset(px, py)) {
                val beam = Path().apply {
                    moveTo(px + 10f * zoom, py - 5f * zoom)
                    lineTo(px + 185f * zoom, py - 76f * zoom)
                    lineTo(px + 185f * zoom, py + 76f * zoom)
                    lineTo(px + 10f * zoom, py + 5f * zoom)
                    close()
                }
                drawPath(
                    beam,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFFFEF3C7).copy(alpha = 0.24f), Color.Transparent),
                        startX = px,
                        endX = px + 185f * zoom
                    )
                )
            }
        }

        rotate(degrees = sim.playerHeading * 180f / PI.toFloat(), pivot = Offset(px, py)) {
            drawCircle(Color.Black.copy(alpha = 0.32f), 15f * zoom, Offset(px + 3f, py + 5f))
            // Boots stride animation
            drawCircle(Color(0xFF27272A), 5f * zoom, Offset(px + stride, py - 7f * zoom))
            drawCircle(Color(0xFF27272A), 5f * zoom, Offset(px - stride, py + 7f * zoom))
            // Tactical backpack
            drawRoundRect(Color(0xFF6B4F2A), Offset(px - 16f * zoom, syOffset(py, -9f * zoom)), Size(10f * zoom, 18f * zoom), CornerRadius(3f * zoom))
            // Torso jacket
            drawCircle(if (sim.playerHitFlash > 0f) CrimsonFlare else Color(0xFF1F6E58), 12f * zoom, Offset(px, py))
            // Hood / head
            drawCircle(if (sim.playerHitFlash > 0f) Color.White else ParchmentSand, 7.5f * zoom, Offset(px + 2f * zoom, py))
            // Weapon swing arc
            val swingAngle = if (sim.swingAnim > 0f) (sim.swingAnim - 0.5f) * 90f else 0f
            rotate(degrees = swingAngle, pivot = Offset(px, py)) {
                val weaponLen = when (sim.equippedWeapon) {
                    WeaponType.KNIFE -> 16f
                    WeaponType.AXE -> 22f
                    WeaponType.SPEAR -> 34f
                    WeaponType.BOW -> 18f
                    WeaponType.RIFLE -> 30f
                } * zoom
                val weaponColor = if (sim.equippedWeapon == WeaponType.RIFLE) Color(0xFFCBD5E1) else SignalEmber
                drawLine(weaponColor, Offset(px + 4f * zoom, py + 7f * zoom), Offset(px + 4f * zoom + weaponLen, py + 7f * zoom), strokeWidth = 3.2f * zoom, cap = StrokeCap.Round)
            }
        }
    }

    // 13. Tree Canopies swaying in dynamic wind gusts (rendered over player for realistic canopy depth!)
    val gustStrength = when (sim.weather) {
        WeatherState.CLEAR -> 2.5f
        WeatherState.FOG -> 1.8f
        WeatherState.RAIN -> 6f
        WeatherState.STORM -> 13f
    }
    for (r in sim.resources) {
        if (r.hp <= 0 || (r.kind != ResourceKind.TREE_PINE && r.kind != ResourceKind.TREE_SPRUCE)) continue
        val sx = toScreenX(r.x)
        val sy = toScreenY(r.y)
        if (sx < -80f || sx > w + 80f || sy < -80f || sy > h + 80f) continue
        val swayX = sin(sim.globalTime * 2.4f + r.swayPhase) * gustStrength * zoom
        val swayY = cos(sim.globalTime * 1.9f + r.swayPhase) * gustStrength * 0.4f * zoom
        val rad = r.radius * zoom * 1.6f
        // Ground shadow
        drawCircle(Color.Black.copy(alpha = 0.25f), rad * 0.9f, Offset(sx + 10f * zoom, sy + 12f * zoom))
        val cOuter = if (r.hitFlash > 0f) Color(0xFF86EFAC) else if (r.kind == ResourceKind.TREE_PINE) Color(0xFF14351F) else Color(0xFF19422B)
        val cMid = if (r.kind == ResourceKind.TREE_PINE) Color(0xFF1E4D2B) else Color(0xFF235D3E)
        val cTop = if (r.kind == ResourceKind.TREE_PINE) Color(0xFF2F6F3D) else Color(0xFF338057)
        drawCircle(cOuter, rad, Offset(sx + swayX * 0.5f, sy + swayY * 0.5f))
        drawCircle(cMid, rad * 0.72f, Offset(sx + swayX * 0.85f, sy + swayY * 0.85f))
        drawCircle(cTop, rad * 0.42f, Offset(sx + swayX * 1.15f, sy + swayY * 1.15f))
    }

    // 14. Ballistic Projectiles (Arrows & Rifle Tracers)
    for (p in sim.projectiles) {
        val sx = toScreenX(p.x)
        val sy = toScreenY(p.y)
        val len = if (p.isArrow) 14f * zoom else 20f * zoom
        val norm = hypot(p.vx, p.vy).coerceAtLeast(1f)
        val tx = sx - (p.vx / norm) * len
        val ty = sy - (p.vy / norm) * len
        drawLine(
            color = if (p.isArrow) ParchmentSand else SignalEmber,
            start = Offset(tx, ty),
            end = Offset(sx, sy),
            strokeWidth = (if (p.isArrow) 2.2f else 3f) * zoom,
            cap = StrokeCap.Round
        )
    }

    // 15. Airborne Particles (embers, smoke, chips, sparks)
    for (pt in sim.particles) {
        if (pt.kind == ParticleKind.TRACK || pt.kind == ParticleKind.RIPPLE) continue
        val sx = toScreenX(pt.x)
        val sy = toScreenY(pt.y)
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        val color = when (pt.kind) {
            ParticleKind.EMBER -> SignalEmber.copy(alpha = alpha)
            ParticleKind.SMOKE -> Color(0xFF94A3B8).copy(alpha = alpha * 0.45f)
            ParticleKind.BLOOD -> CrimsonFlare.copy(alpha = alpha)
            ParticleKind.WOOD_CHIP -> Color(0xFF92400E).copy(alpha = alpha)
            ParticleKind.STONE_CHIP -> Color(0xFF94A3B8).copy(alpha = alpha)
            ParticleKind.SPARK -> Color(0xFFFEF08A).copy(alpha = alpha)
            else -> Color.White.copy(alpha = alpha)
        }
        drawCircle(color, pt.size * zoom * (if (pt.kind == ParticleKind.SMOKE) 2.2f - alpha else 1f), Offset(sx, sy))
    }

    // 16. Floating Damage & Harvest Popups
    for (pop in sim.popups) {
        val sx = toScreenX(pop.x)
        val sy = toScreenY(pop.y)
        val alpha = (pop.life / 1.35f).coerceIn(0f, 1f)
        val measured = textMeasurer.measure(
            pop.text,
            TextStyle(
                color = when {
                    pop.isCritical -> SignalEmber.copy(alpha = alpha)
                    pop.isPositive -> MeadowSage.copy(alpha = alpha)
                    else -> CrimsonFlare.copy(alpha = alpha)
                },
                fontSize = if (pop.isCritical) 14.sp else 12.sp,
                fontWeight = FontWeight.Bold
            )
        )
        drawText(measured, topLeft = Offset(sx - measured.size.width * 0.5f, sy))
    }

    // 17. Dynamic Day/Night Atmospheric Tint
    val hr = sim.timeOfDayHours
    val nightAlpha = when {
        hr in 7f..17f -> 0f
        hr in 17f..20f -> ((hr - 17f) / 3f) * 0.54f
        hr in 5f..7f -> ((7f - hr) / 2f) * 0.54f
        else -> 0.54f
    }
    if (nightAlpha > 0.01f) {
        drawRect(color = Color(0xFF07111F).copy(alpha = nightAlpha))
    } else if (hr in 5.5f..7.5f || hr in 16.5f..18.5f) {
        drawRect(color = SignalEmber.copy(alpha = 0.07f))
    }

    // 18. Volumetric Fog Veil
    if (sim.weather == WeatherState.FOG || sim.weather == WeatherState.STORM) {
        val fogAlpha = if (sim.weather == WeatherState.FOG) 0.30f else 0.16f
        val drift = (sim.globalTime * 18f) % w
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFCBD5E1).copy(alpha = fogAlpha), Color.Transparent)),
            radius = w * 0.65f,
            center = Offset(drift, h * 0.35f)
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFF94A3B8).copy(alpha = fogAlpha * 0.9f), Color.Transparent)),
            radius = w * 0.55f,
            center = Offset(w - drift, h * 0.72f)
        )
    }

    // 19. Wind-driven Rain / Thunderstorm Streaks
    if (sim.weather == WeatherState.RAIN || sim.weather == WeatherState.STORM) {
        val drops = if (sim.weather == WeatherState.STORM) 85 else 48
        val rainRng = Random(42)
        val slantX = if (sim.weather == WeatherState.STORM) 22f else 11f
        val dropLen = if (sim.weather == WeatherState.STORM) 34f else 24f
        for (i in 0 until drops) {
            val speed = 640f + rainRng.nextFloat() * 220f
            val rx = (rainRng.nextFloat() * w + sim.globalTime * slantX * 14f) % w
            val ry = (rainRng.nextFloat() * h + sim.globalTime * speed) % h
            drawLine(
                color = Color(0xFFBAE6FD).copy(alpha = if (sim.weather == WeatherState.STORM) 0.42f else 0.28f),
                start = Offset(rx, ry),
                end = Offset(rx + slantX, ry + dropLen),
                strokeWidth = 1.6f
            )
        }
    }

    // 20. Thunderstorm Lightning Flash
    if (sim.lightningAlpha > 0.01f) {
        drawRect(color = Color(0xFFE0F2FE).copy(alpha = sim.lightningAlpha * 0.55f))
    }

    // 21. Edge Mission Compass Waypoint Arrow
    sim.currentMission()?.let { mission ->
        val mdx = mission.targetX - sim.playerX
        val mdy = mission.targetY - sim.playerY
        val dist = hypot(mdx, mdy)
        if (dist > 140f) {
            val ang = atan2(mdy, mdx)
            val rx = (w * 0.5f + cos(ang) * (minOf(w, h) * 0.36f)).coerceIn(48f, w - 48f)
            val ry = (h * 0.5f + sin(ang) * (minOf(w, h) * 0.34f)).coerceIn(110f, h - 140f)
            rotate(degrees = ang * 180f / PI.toFloat(), pivot = Offset(rx, ry)) {
                val arrow = Path().apply {
                    moveTo(rx + 12f, ry)
                    lineTo(rx - 8f, ry - 7f)
                    lineTo(rx - 4f, ry)
                    lineTo(rx - 8f, ry + 7f)
                    close()
                }
                drawPath(arrow, color = SignalEmber.copy(alpha = 0.9f))
            }
            val distText = textMeasurer.measure(
                "${dist.toInt()}m",
                TextStyle(color = SignalEmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            drawText(distText, topLeft = Offset(rx - distText.size.width * 0.5f, ry + 11f))
        }
    }
}

private fun syOffset(base: Float, delta: Float): Float = base + delta
