package com.example.engine3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Packed vertex format: [x, y, z, nx, ny, nz, r, g, b] (9 floats per vertex)
 */
class MeshAccumulator(initialFloats: Int = 8192) {
    private var data = FloatArray(initialFloats)
    var floatCount = 0
        private set

    val vertexCount: Int get() = floatCount / 9

    private fun ensure(extra: Int) {
        if (floatCount + extra > data.size) {
            var nextSize = data.size * 2
            while (nextSize < floatCount + extra) nextSize *= 2
            data = data.copyOf(nextSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        ensure(9)
        data[floatCount++] = x
        data[floatCount++] = y
        data[floatCount++] = z
        data[floatCount++] = nx
        data[floatCount++] = ny
        data[floatCount++] = nz
        data[floatCount++] = r
        data[floatCount++] = g
        data[floatCount++] = b
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float
    ) {
        val ux = x2 - x1
        val uy = y2 - y1
        val uz = z2 - z1
        val vx = x3 - x1
        val vy = y3 - y1
        val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len
        vertex(x1, y1, z1, nx, ny, nz, r, g, b)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float
    ) {
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+Z)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
        // Back (-Z)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.92f, g * 0.92f, b * 0.92f)
        // Right (+X)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 0.95f, g * 0.95f, b * 0.95f)
        // Left (-X)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.88f, g * 0.88f, b * 0.88f)
        // Top (+Y)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, (r * 1.08f).coerceAtMost(1f), (g * 1.08f).coerceAtMost(1f), (b * 1.08f).coerceAtMost(1f))
        // Bottom (-Y)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.6f, g * 0.6f, b * 0.6f)
    }

    fun cone(
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float, sides: Int,
        r: Float, g: Float, b: Float
    ) {
        val apexY = baseY + height
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / sides) * (2f * PI.toFloat())
            val x0 = cx + cos(a0) * radius
            val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val z1 = cz + sin(a1) * radius
            tri(x0, baseY, z0, x1, baseY, z1, cx, apexY, cz, r, g, b)
        }
    }

    fun prism(
        cx: Float, baseY: Float, cz: Float,
        rBottom: Float, rTop: Float, height: Float, sides: Int,
        r: Float, g: Float, b: Float,
        rotY: Float = 0f
    ) {
        val topY = baseY + height
        for (i in 0 until sides) {
            val a0 = rotY + (i.toFloat() / sides) * (2f * PI.toFloat())
            val a1 = rotY + ((i + 1).toFloat() / sides) * (2f * PI.toFloat())
            val bx0 = cx + cos(a0) * rBottom; val bz0 = cz + sin(a0) * rBottom
            val bx1 = cx + cos(a1) * rBottom; val bz1 = cz + sin(a1) * rBottom
            val tx0 = cx + cos(a0) * rTop; val tz0 = cz + sin(a0) * rTop
            val tx1 = cx + cos(a1) * rTop; val tz1 = cz + sin(a1) * rTop
            quad(bx0, baseY, bz0, bx1, baseY, bz1, tx1, topY, tz1, tx0, topY, tz0, r, g, b)
            tri(cx, topY, cz, tx0, topY, tz0, tx1, topY, tz1, (r * 1.1f).coerceAtMost(1f), (g * 1.08f).coerceAtMost(1f), (b * 1.04f).coerceAtMost(1f))
        }
    }

    fun pitchedRoof(
        cx: Float, baseY: Float, cz: Float,
        sx: Float, height: Float, sz: Float,
        r: Float, g: Float, b: Float
    ) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        // Two sloped planes + two gable triangles (ridge along Z)
        quad(cx - hx, baseY, cz - hz, cx - hx, baseY, cz + hz, cx, baseY + height, cz + hz, cx, baseY + height, cz - hz, r, g, b)
        quad(cx + hx, baseY, cz + hz, cx + hx, baseY, cz - hz, cx, baseY + height, cz - hz, cx, baseY + height, cz + hz, r * 0.9f, g * 0.9f, b * 0.9f)
        tri(cx - hx, baseY, cz + hz, cx + hx, baseY, cz + hz, cx, baseY + height, cz + hz, r * 0.85f, g * 0.85f, b * 0.85f)
        tri(cx + hx, baseY, cz - hz, cx - hx, baseY, cz - hz, cx, baseY + height, cz - hz, r * 0.8f, g * 0.8f, b * 0.8f)
    }

    fun toFloatArray(): FloatArray = data.copyOf(floatCount)
}

object FrontierMeshBuilder {

    fun buildTerrainMesh(grid: Int = 74): FloatArray {
        val acc = MeshAccumulator(grid * grid * 6 * 9)
        val step = WORLD_SPAN / grid

        fun colorFor(x: Float, z: Float, y: Float, ny: Float): Triple<Float, Float, Float> {
            val road = FrontierWorld.isOnRoad(x, z)
            val n = FrontierWorld.noise(x, z, 11f) * 0.08f - 0.04f
            return when {
                y < WATER_LEVEL + 0.15f -> Triple(0.58f + n, 0.48f + n, 0.34f + n) // Sandy riverbed
                road -> Triple(0.52f + n, 0.38f + n, 0.25f + n) // Dusty frontier road
                y > 16.5f -> Triple(0.88f + n, 0.86f + n, 0.84f + n) // Snow-dusted peaks
                x < -42f && ny < 0.84f -> Triple(0.62f + n, 0.31f + n, 0.20f + n) // Red-rock cliff face
                x < -42f -> Triple(0.66f + n, 0.42f + n, 0.26f + n) // Terracotta canyon mesa top
                z < -36f -> Triple(0.24f + n, 0.34f + n, 0.19f + n) // Big Valley spruce pine floor
                y > 6f -> Triple(0.42f + n, 0.36f + n, 0.28f + n) // Rocky mountain scree
                else -> Triple(0.48f + n, 0.45f + n, 0.24f + n) // Golden sagebrush prairie
            }
        }

        for (iz in 0 until grid) {
            val z0 = -WORLD_HALF + iz * step
            val z1 = z0 + step
            for (ix in 0 until grid) {
                val x0 = -WORLD_HALF + ix * step
                val x1 = x0 + step

                val y00 = FrontierWorld.elevationAt(x0, z0)
                val y10 = FrontierWorld.elevationAt(x1, z0)
                val y01 = FrontierWorld.elevationAt(x0, z1)
                val y11 = FrontierWorld.elevationAt(x1, z1)

                val n00 = FrontierWorld.normalAt(x0, z0)
                val n10 = FrontierWorld.normalAt(x1, z0)
                val n01 = FrontierWorld.normalAt(x0, z1)
                val n11 = FrontierWorld.normalAt(x1, z1)

                val c00 = colorFor(x0, z0, y00, n00.second)
                val c10 = colorFor(x1, z0, y10, n10.second)
                val c01 = colorFor(x0, z1, y01, n01.second)
                val c11 = colorFor(x1, z1, y11, n11.second)

                // Tri 1
                acc.vertex(x0, y00, z0, n00.first, n00.second, n00.third, c00.first, c00.second, c00.third)
                acc.vertex(x0, y01, z1, n01.first, n01.second, n01.third, c01.first, c01.second, c01.third)
                acc.vertex(x1, y10, z0, n10.first, n10.second, n10.third, c10.first, c10.second, c10.third)
                // Tri 2
                acc.vertex(x1, y10, z0, n10.first, n10.second, n10.third, c10.first, c10.second, c10.third)
                acc.vertex(x0, y01, z1, n01.first, n01.second, n01.third, c01.first, c01.second, c01.third)
                acc.vertex(x1, y11, z1, n11.first, n11.second, n11.third, c11.first, c11.second, c11.third)
            }
        }
        return acc.toFloatArray()
    }

    fun buildWaterMesh(): FloatArray {
        val acc = MeshAccumulator(2000)
        val segs = 40
        val step = WORLD_SPAN / segs
        for (i in 0 until segs) {
            val z0 = -WORLD_HALF + i * step
            val z1 = z0 + step
            val cx0 = FrontierWorld.riverCenterX(z0)
            val cx1 = FrontierWorld.riverCenterX(z1)
            val w = 7.4f
            acc.quad(
                cx0 - w, WATER_LEVEL, z0,
                cx0 + w, WATER_LEVEL, z0,
                cx1 + w, WATER_LEVEL, z1,
                cx1 - w, WATER_LEVEL, z1,
                0.18f, 0.48f, 0.56f
            )
        }
        return acc.toFloatArray()
    }

    fun buildStaticPropsMesh(): FloatArray {
        val acc = MeshAccumulator(24000)

        // 1. Railroad tracks E-W through Blackwater Depot
        acc.box(0f, 0.15f, -52.8f, 220f, 0.16f, 0.22f, 0.35f, 0.36f, 0.38f)
        acc.box(0f, 0.15f, -51.2f, 220f, 0.16f, 0.22f, 0.35f, 0.36f, 0.38f)
        for (rx in -108..108 step 3) {
            val ry = FrontierWorld.elevationAt(rx.toFloat(), -52f)
            acc.box(rx.toFloat(), ry + 0.06f, -52f, 0.45f, 0.12f, 2.3f, 0.26f, 0.17f, 0.11f)
        }

        // 2. Frontier Town Buildings (multi-part Western architecture!)
        for (b in FrontierWorld.buildings) {
            val groundY = FrontierWorld.elevationAt(b.x, b.z)
            when (b.kind) {
                BuildingKind.SALOON -> {
                    // Main timber structure
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.42f, 0.26f, 0.16f)
                    // Western false-front facade facing Main Street (+X)
                    acc.box(b.x + b.width * 0.49f, groundY + b.height + 0.85f, b.z, 0.6f, 1.9f, b.depth + 0.2f, 0.36f, 0.21f, 0.13f)
                    // Porch deck & awning overhang
                    acc.box(b.x + b.width * 0.65f, groundY + 0.25f, b.z, 3.2f, 0.5f, b.depth, 0.34f, 0.22f, 0.14f)
                    acc.box(b.x + b.width * 0.65f, groundY + 3.6f, b.z, 3.4f, 0.3f, b.depth, 0.28f, 0.18f, 0.11f)
                    // Porch support posts
                    for (dz in listOf(-5.5f, -2f, 2f, 5.5f)) {
                        acc.box(b.x + b.width * 0.78f, groundY + 1.95f, b.z + dz, 0.28f, 3.3f, 0.28f, 0.28f, 0.18f, 0.11f)
                    }
                    // Warm glowing saloon windows
                    for (wz in listOf(-3.8f, 0f, 3.8f)) {
                        acc.box(b.x + b.width * 0.51f, groundY + 2.1f, b.z + wz, 0.18f, 1.5f, 1.4f, 0.98f, 0.76f, 0.34f)
                        acc.box(b.x + b.width * 0.51f, groundY + 5.2f, b.z + wz, 0.18f, 1.4f, 1.2f, 0.95f, 0.68f, 0.28f)
                    }
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 0.6f, 2.1f, b.depth + 0.6f, 0.24f, 0.16f, 0.12f)
                }
                BuildingKind.SHERIFF -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.46f, 0.35f, 0.25f)
                    acc.box(b.x - b.width * 0.51f, groundY + 2.0f, b.z - 1.8f, 0.2f, 1.4f, 1.6f, 0.92f, 0.68f, 0.32f)
                    acc.box(b.x - b.width * 0.58f, groundY + 3.4f, b.z, 2.4f, 0.26f, b.depth, 0.28f, 0.2f, 0.14f)
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 0.5f, 1.8f, b.depth + 0.5f, 0.28f, 0.19f, 0.14f)
                }
                BuildingKind.STORE -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.49f, 0.36f, 0.23f)
                    acc.box(b.x + b.width * 0.62f, groundY + 3.2f, b.z, 2.8f, 0.28f, b.depth, 0.68f, 0.26f, 0.18f) // Striped red awning!
                    acc.box(b.x + b.width * 0.51f, groundY + 1.9f, b.z, 0.2f, 1.6f, 4.8f, 0.94f, 0.72f, 0.35f)
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 0.5f, 1.8f, b.depth + 0.5f, 0.24f, 0.17f, 0.12f)
                }
                BuildingKind.BANK -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.58f, 0.32f, 0.24f) // Brick red!
                    acc.box(b.x - b.width * 0.52f, groundY + b.height + 0.5f, b.z, 0.5f, 1.2f, b.depth + 0.3f, 0.46f, 0.25f, 0.19f)
                    acc.box(b.x - b.width * 0.51f, groundY + 2.2f, b.z - 2.4f, 0.2f, 1.8f, 1.6f, 0.96f, 0.74f, 0.34f)
                    acc.box(b.x - b.width * 0.51f, groundY + 2.2f, b.z + 2.4f, 0.2f, 1.8f, 1.6f, 0.96f, 0.74f, 0.34f)
                }
                BuildingKind.WATER_TOWER -> {
                    for (sx in listOf(-1.6f, 1.6f)) {
                        for (sz in listOf(-1.6f, 1.6f)) {
                            acc.box(b.x + sx, groundY + 3.8f, b.z + sz, 0.42f, 7.6f, 0.42f, 0.30f, 0.20f, 0.13f)
                        }
                    }
                    acc.prism(b.x, groundY + 7.4f, b.z, 2.7f, 2.7f, 3.8f, 10, 0.48f, 0.34f, 0.22f)
                    acc.cone(b.x, groundY + 11.2f, b.z, 3.1f, 2.2f, 10, 0.26f, 0.19f, 0.14f)
                }
                BuildingKind.DEPOT -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.52f, 0.38f, 0.24f)
                    acc.box(b.x, groundY + 0.3f, b.z + b.depth * 0.62f, b.width + 2f, 0.6f, 3.2f, 0.35f, 0.24f, 0.16f)
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 1.4f, 2.2f, b.depth + 2.6f, 0.26f, 0.16f, 0.12f)
                    acc.box(b.x - 4f, groundY + 2.1f, b.z + b.depth * 0.51f, 2.2f, 1.5f, 0.2f, 0.96f, 0.72f, 0.3f)
                    acc.box(b.x + 4f, groundY + 2.1f, b.z + b.depth * 0.51f, 2.2f, 1.5f, 0.2f, 0.96f, 0.72f, 0.3f)
                }
                BuildingKind.BARN -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.56f, 0.20f, 0.15f) // Classic red barn!
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 1f, 3.8f, b.depth + 1f, 0.26f, 0.20f, 0.17f)
                }
                BuildingKind.SHACK -> {
                    acc.box(b.x, groundY + b.height * 0.5f, b.z, b.width, b.height, b.depth, 0.38f, 0.24f, 0.15f)
                    acc.pitchedRoof(b.x, groundY + b.height, b.z, b.width + 0.6f, 1.6f, b.depth + 0.6f, 0.25f, 0.17f, 0.12f)
                }
            }
        }

        // 3. Nature Props (Ponderosa Pines, Red-Rock Buttes, Saguaro Cacti, Boulders, Fences, Campfires)
        for (p in FrontierWorld.props) {
            val gy = FrontierWorld.elevationAt(p.x, p.z)
            when (p.kind) {
                PropKind.PINE_TREE -> {
                    val s = p.scale
                    acc.prism(p.x, gy - 0.3f, p.z, 0.42f * s, 0.24f * s, 3.2f * s, 5, 0.30f, 0.20f, 0.12f)
                    acc.cone(p.x, gy + 2.2f * s, p.z, 2.5f * s, 3.6f * s, 6, 0.14f, 0.28f, 0.14f)
                    acc.cone(p.x, gy + 4.4f * s, p.z, 1.9f * s, 3.2f * s, 6, 0.17f, 0.33f, 0.17f)
                    acc.cone(p.x, gy + 6.4f * s, p.z, 1.2f * s, 2.5f * s, 6, 0.21f, 0.38f, 0.20f)
                }
                PropKind.RED_BUTTE -> {
                    val s = p.scale
                    acc.prism(p.x, gy - 1.5f, p.z, s * 1.4f, s * 0.9f, s * 2.2f, 7, 0.62f, 0.28f, 0.18f, p.rotY)
                    acc.prism(p.x, gy + s * 2.0f, p.z, s * 0.92f, s * 0.78f, s * 1.3f, 7, 0.68f, 0.34f, 0.22f, p.rotY)
                }
                PropKind.CACTUS -> {
                    val s = p.scale
                    acc.prism(p.x, gy - 0.2f, p.z, 0.28f * s, 0.26f * s, 3.6f * s, 5, 0.22f, 0.40f, 0.21f)
                    acc.box(p.x + 0.55f * s, gy + 2.0f * s, p.z, 0.8f * s, 0.3f * s, 0.3f * s, 0.22f, 0.40f, 0.21f)
                    acc.box(p.x + 0.85f * s, gy + 2.6f * s, p.z, 0.3f * s, 1.2f * s, 0.3f * s, 0.22f, 0.40f, 0.21f)
                    acc.box(p.x - 0.55f * s, gy + 1.5f * s, p.z, 0.7f * s, 0.28f * s, 0.28f * s, 0.22f, 0.40f, 0.21f)
                    acc.box(p.x - 0.80f * s, gy + 2.0f * s, p.z, 0.28f * s, 1.0f * s, 0.28f * s, 0.22f, 0.40f, 0.21f)
                }
                PropKind.BOULDER -> {
                    val s = p.scale * 1.3f
                    acc.prism(p.x, gy - 0.35f, p.z, s, s * 0.68f, s * 0.85f, 6, 0.45f, 0.37f, 0.31f, p.rotY)
                }
                PropKind.CAMPFIRE -> {
                    for (i in 0 until 6) {
                        val a = i * (2f * PI.toFloat() / 6f)
                        acc.box(p.x + cos(a) * 0.85f, gy + 0.14f, p.z + sin(a) * 0.85f, 0.32f, 0.26f, 0.32f, 0.45f, 0.42f, 0.39f)
                    }
                    acc.box(p.x, gy + 0.18f, p.z, 1.15f, 0.18f, 0.22f, 0.22f, 0.12f, 0.08f)
                    acc.box(p.x, gy + 0.2f, p.z, 0.22f, 0.18f, 1.15f, 0.22f, 0.12f, 0.08f)
                }
                PropKind.FENCE_X -> {
                    acc.box(p.x - 1.5f, gy + 0.65f, p.z, 0.2f, 1.4f, 0.2f, 0.36f, 0.24f, 0.15f)
                    acc.box(p.x + 1.5f, gy + 0.65f, p.z, 0.2f, 1.4f, 0.2f, 0.36f, 0.24f, 0.15f)
                    acc.box(p.x, gy + 0.95f, p.z, 3.2f, 0.14f, 0.14f, 0.40f, 0.27f, 0.17f)
                    acc.box(p.x, gy + 0.48f, p.z, 3.2f, 0.14f, 0.14f, 0.40f, 0.27f, 0.17f)
                }
                PropKind.FENCE_Z -> {
                    acc.box(p.x, gy + 0.65f, p.z - 1.4f, 0.2f, 1.4f, 0.2f, 0.36f, 0.24f, 0.15f)
                    acc.box(p.x, gy + 0.65f, p.z + 1.4f, 0.2f, 1.4f, 0.2f, 0.36f, 0.24f, 0.15f)
                    acc.box(p.x, gy + 0.95f, p.z, 0.14f, 0.14f, 3.0f, 0.40f, 0.27f, 0.17f)
                    acc.box(p.x, gy + 0.48f, p.z, 0.14f, 0.14f, 3.0f, 0.40f, 0.27f, 0.17f)
                }
            }
        }
        return acc.toFloatArray()
    }

    fun buildUnitBox(): FloatArray {
        val acc = MeshAccumulator(6 * 6 * 9)
        acc.box(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
        return acc.toFloatArray()
    }
}
