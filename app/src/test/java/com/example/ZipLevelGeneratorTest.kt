package com.example

import com.example.zip3d.ZipLevel
import com.example.zip3d.ZipLevelGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipLevelGeneratorTest {

    private fun verifyLevel(level: ZipLevel) {
        val sol = level.solution
        assertEquals("Level ${level.id} must cover all cells", level.totalCells, sol.size)
        assertEquals("Level ${level.id} must have no duplicate cells", level.totalCells, sol.toSet().size)
        for (c in sol) {
            assertTrue("Row out of bounds", c.row in 0 until level.size)
            assertTrue("Col out of bounds", c.col in 0 until level.size)
        }
        for (i in 0 until sol.size - 1) {
            val a = sol[i]
            val b = sol[i + 1]
            assertTrue("Step $i not orthogonal in level ${level.id}", a.isOrthogonallyAdjacent(b))
            assertFalse("Wall blocks true solution in level ${level.id}", level.hasWallBetween(a, b))
        }
        assertEquals("Start cell must be checkpoint 1", 1, level.checkpoints[sol.first()])
        assertEquals("End cell must be max checkpoint", level.maxCheckpoint, level.checkpoints[sol.last()])
        var prevIdx = -1
        for (num in 1..level.maxCheckpoint) {
            val cell = level.checkpoints.entries.first { it.value == num }.key
            val idx = sol.indexOf(cell)
            assertTrue("Checkpoint $num out of order in level ${level.id}", idx > prevIdx)
            prevIdx = idx
        }
    }

    @Test
    fun endlessLevelsThroughHundredAreMathematicallySolvable() {
        for (id in 1..60) {
            verifyLevel(ZipLevelGenerator.buildLevel(id))
        }
        verifyLevel(ZipLevelGenerator.buildLevel(100))
        verifyLevel(ZipLevelGenerator.buildDailyLevel())
    }
}
