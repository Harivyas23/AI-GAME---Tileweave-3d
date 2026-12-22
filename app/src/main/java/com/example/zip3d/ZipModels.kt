package com.example.zip3d

import androidx.compose.ui.graphics.Color
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

data class GridCell(val row: Int, val col: Int) {
    fun isOrthogonallyAdjacent(other: GridCell): Boolean =
        (abs(row - other.row) + abs(col - other.col)) == 1
}

/**
 * Normalized undirected barrier edge between two orthogonally adjacent cells.
 */
data class WallEdge(val first: GridCell, val second: GridCell) {
    companion object {
        fun of(a: GridCell, b: GridCell): WallEdge =
            if (a.row < b.row || (a.row == b.row && a.col <= b.col)) {
                WallEdge(a, b)
            } else {
                WallEdge(b, a)
            }
    }
}

enum class ZipDifficulty(val label: String) {
    WARMUP("Warmup"),
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    EXPERT("Expert"),
    DAILY("Daily")
}

data class ZipThemePalette(
    val name: String,
    val pathCore: Color,
    val pathHighlight: Color,
    val pathDepth: Color,
    val pathGlow: Color,
    val pinActive: Color
)

val ZIP_THEMES = listOf(
    ZipThemePalette(
        name = "Mango Burst",
        pathCore = Color(0xFFFFA62B),
        pathHighlight = Color(0xFFFFF099),
        pathDepth = Color(0xFFC45508),
        pathGlow = Color(0x77FFA62B),
        pinActive = Color(0xFFFF3D77)
    ),
    ZipThemePalette(
        name = "Berry Pop",
        pathCore = Color(0xFFFF4D8D),
        pathHighlight = Color(0xFFFFC1DC),
        pathDepth = Color(0xFFA81952),
        pathGlow = Color(0x77FF4D8D),
        pinActive = Color(0xFF7C3AED)
    ),
    ZipThemePalette(
        name = "Aqua Splash",
        pathCore = Color(0xFF22D3EE),
        pathHighlight = Color(0xFFC4F9FF),
        pathDepth = Color(0xFF0E7490),
        pathGlow = Color(0x7722D3EE),
        pinActive = Color(0xFFFFA62B)
    ),
    ZipThemePalette(
        name = "Mint Spark",
        pathCore = Color(0xFF34D399),
        pathHighlight = Color(0xFFD1FAE5),
        pathDepth = Color(0xFF047857),
        pathGlow = Color(0x7734D399),
        pinActive = Color(0xFFEC4899)
    ),
    ZipThemePalette(
        name = "Grape Fizz",
        pathCore = Color(0xFFA855F7),
        pathHighlight = Color(0xFFE9D5FF),
        pathDepth = Color(0xFF6B21A8),
        pathGlow = Color(0x77A855F7),
        pinActive = Color(0xFF22D3EE)
    )
)

data class ZipLevel(
    val id: Int,
    val title: String,
    val size: Int,
    val difficulty: ZipDifficulty,
    val checkpoints: Map<GridCell, Int>,
    val walls: Set<WallEdge>,
    val solution: List<GridCell>,
    val themeIndex: Int,
    val isDaily: Boolean = false
) {
    val maxCheckpoint: Int get() = checkpoints.values.maxOrNull() ?: 1
    val totalCells: Int get() = size * size
    val startCell: GridCell get() = solution.first()
    val endCell: GridCell get() = solution.last()
    val theme: ZipThemePalette get() = ZIP_THEMES[themeIndex % ZIP_THEMES.size]

    fun hasWallBetween(a: GridCell, b: GridCell): Boolean =
        WallEdge.of(a, b) in walls
}

data class ZipLevelRecord(
    val levelId: Int,
    val stars: Int,
    val bestTimeSeconds: Int
)

/**
 * Generates mathematically guaranteed-solvable Zip levels using a
 * Backbite Hamiltonian path Markov chain so every puzzle winds organically
 * across 100% of grid cells.
 */
object ZipLevelGenerator {

    private val levelTitles = listOf(
        "First Steps", "Corners", "Switchback", "Crossroads", "Timber Turn",
        "Split Path", "Winding Ridge", "Prism Gate", "Spiral Court", "Aqua Bend",
        "Amber Lattice", "Berry Twist", "Tight Loop", "Double Lock", "Candy Run",
        "Narrow Pass", "Twin Pins", "Labyrinth", "Grand Plaza", "Neon Mesa",
        "Skybridge", "Golden Knot", "Summit", "Cascade", "Prism Maze",
        "Ribbon Dash", "Starlight", "Zigzag Pro", "Velvet Coil", "Apex Grid"
    )

    fun buildCampaignLevels(count: Int = 24): List<ZipLevel> =
        (1..count).map { buildLevel(it) }

    /**
     * Generates a mathematically guaranteed-solvable level for ANY positive level id (1..infinity).
     */
    fun buildLevel(id: Int): ZipLevel {
        val safeId = id.coerceAtLeast(1)
        val size = when {
            safeId <= 4 -> 4
            safeId <= 10 -> 5
            safeId <= 20 -> 6
            safeId <= 35 -> 7
            else -> 8
        }
        val difficulty = when {
            safeId <= 3 -> ZipDifficulty.WARMUP
            safeId <= 8 -> ZipDifficulty.EASY
            safeId <= 16 -> ZipDifficulty.MEDIUM
            safeId <= 28 -> ZipDifficulty.HARD
            else -> ZipDifficulty.EXPERT
        }
        val checkpoints = when (size) {
            4 -> if (safeId <= 2) 5 else 4
            5 -> (6 - ((safeId - 5) / 3)).coerceIn(4, 6)
            6 -> (8 - ((safeId - 11) / 4)).coerceIn(5, 8)
            7 -> (9 - ((safeId - 21) / 5)).coerceIn(5, 9)
            else -> (10 - ((safeId - 36) / 10)).coerceIn(6, 10)
        }
        val maxWalls = (size * size) / 3 + 2
        val walls = when (size) {
            4 -> safeId.coerceIn(1, 3)
            5 -> (3 + (safeId - 5) / 2).coerceIn(3, 7)
            6 -> (6 + (safeId - 11) / 2).coerceIn(6, 12)
            7 -> (10 + (safeId - 21) / 3).coerceIn(10, 16)
            else -> (14 + (safeId - 36) / 4).coerceIn(14, maxWalls)
        }
        val title = levelTitles[(safeId - 1) % levelTitles.size]
        val theme = (safeId - 1) % ZIP_THEMES.size
        return generateLevel(
            id = safeId,
            title = title,
            size = size,
            difficulty = difficulty,
            checkpointCount = checkpoints,
            wallCount = walls,
            seed = 7919L * safeId + 1899L,
            themeIndex = theme,
            isDaily = false
        )
    }

    fun buildDailyLevel(): ZipLevel {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val seed = year * 10000L + month * 100L + day
        return generateLevel(
            id = 9000 + (seed % 999).toInt(),
            title = "Daily Puzzle ($month/$day)",
            size = 6,
            difficulty = ZipDifficulty.DAILY,
            checkpointCount = 7,
            wallCount = 8,
            seed = seed,
            themeIndex = (day % ZIP_THEMES.size),
            isDaily = true
        )
    }

    private data class LevelSpec(
        val id: Int,
        val title: String,
        val size: Int,
        val difficulty: ZipDifficulty,
        val checkpoints: Int,
        val walls: Int,
        val theme: Int
    )

    private fun generateLevel(
        id: Int,
        title: String,
        size: Int,
        difficulty: ZipDifficulty,
        checkpointCount: Int,
        wallCount: Int,
        seed: Long,
        themeIndex: Int,
        isDaily: Boolean
    ): ZipLevel {
        val rng = Random(seed)
        val path = generateHamiltonianPath(size, rng)

        // Distribute checkpoints evenly along the solution with slight organic jitter
        val total = path.size
        val count = checkpointCount.coerceIn(2, total)
        val indices = mutableListOf(0)
        for (k in 1 until count - 1) {
            val ideal = (k.toFloat() / (count - 1)) * (total - 1)
            val jitter = rng.nextInt(-1, 2)
            val idx = (ideal.toInt() + jitter).coerceIn(indices.last() + 2, total - 2 - (count - 1 - k))
            if (idx > indices.last()) indices.add(idx)
        }
        indices.add(total - 1)

        val checkpoints = linkedMapOf<GridCell, Int>()
        indices.forEachIndexed { order, pathIdx ->
            checkpoints[path[pathIdx]] = order + 1
        }

        // Collect all adjacent edges that are NOT part of the true solution
        val solutionEdges = HashSet<WallEdge>(path.size)
        for (i in 0 until path.size - 1) {
            solutionEdges.add(WallEdge.of(path[i], path[i + 1]))
        }
        val candidateWalls = mutableListOf<WallEdge>()
        for (r in 0 until size) {
            for (c in 0 until size) {
                val cell = GridCell(r, c)
                if (c + 1 < size) {
                    val edge = WallEdge.of(cell, GridCell(r, c + 1))
                    if (edge !in solutionEdges) candidateWalls.add(edge)
                }
                if (r + 1 < size) {
                    val edge = WallEdge.of(cell, GridCell(r + 1, c))
                    if (edge !in solutionEdges) candidateWalls.add(edge)
                }
            }
        }
        candidateWalls.shuffle(rng)
        val walls = candidateWalls.take(wallCount.coerceAtMost(candidateWalls.size)).toSet()

        return ZipLevel(
            id = id,
            title = title,
            size = size,
            difficulty = difficulty,
            checkpoints = checkpoints,
            walls = walls,
            solution = path,
            themeIndex = themeIndex,
            isDaily = isDaily
        )
    }

    /**
     * Generates a random, twisty Hamiltonian path covering every cell using
     * the Backbite move on a serpentine starting path.
     */
    private fun generateHamiltonianPath(size: Int, rng: Random): List<GridCell> {
        val cells = MutableList(size * size) { i ->
            val r = i / size
            val c = if (r % 2 == 0) i % size else (size - 1) - (i % size)
            GridCell(r, c)
        }
        val indexMap = IntArray(size * size)
        fun rebuildIndex() {
            for (i in cells.indices) {
                val cell = cells[i]
                indexMap[cell.row * size + cell.col] = i
            }
        }
        rebuildIndex()

        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        val iterations = size * size * 22
        repeat(iterations) {
            val fromEnd = rng.nextBoolean()
            if (!fromEnd) cells.reverse()
            val endCell = cells.last()
            val neighbors = mutableListOf<GridCell>()
            for ((dr, dc) in dirs) {
                val nr = endCell.row + dr
                val nc = endCell.col + dc
                if (nr in 0 until size && nc in 0 until size) {
                    neighbors.add(GridCell(nr, nc))
                }
            }
            val chosen = neighbors[rng.nextInt(neighbors.size)]
            val pos = cells.indexOf(chosen)
            if (pos in 0 until cells.size - 2) {
                var lo = pos + 1
                var hi = cells.size - 1
                while (lo < hi) {
                    val tmp = cells[lo]
                    cells[lo] = cells[hi]
                    cells[hi] = tmp
                    lo++
                    hi--
                }
            }
            if (!fromEnd) cells.reverse()
        }

        // Random symmetry transform for fresh orientation
        val rot = rng.nextInt(4)
        val flip = rng.nextBoolean()
        return cells.map { cell ->
            var r = cell.row
            var c = cell.col
            repeat(rot) {
                val nr = c
                val nc = size - 1 - r
                r = nr; c = nc
            }
            if (flip) c = size - 1 - c
            GridCell(r, c)
        }
    }
}
