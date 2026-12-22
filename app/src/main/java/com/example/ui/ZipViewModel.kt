package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SurvivalRepository
import com.example.data.SurvivorProfile
import com.example.zip3d.GridCell
import com.example.zip3d.ZipLevel
import com.example.zip3d.ZipLevelGenerator
import com.example.zip3d.ZipLevelRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ZipScreen { HOME, PLAY }

data class ZipUiState(
    val screen: ZipScreen = ZipScreen.PLAY,
    val levels: List<ZipLevel> = emptyList(),
    val dailyLevel: ZipLevel? = null,
    val currentLevel: ZipLevel? = null,
    val path: List<GridCell> = emptyList(),
    val elapsedSeconds: Int = 0,
    val moves: Int = 0,
    val hintsUsed: Int = 0,
    val nextHintCell: GridCell? = null,
    val solved: Boolean = false,
    val earnedStars: Int = 0,
    val tilt3dEnabled: Boolean = true,
    val shakeTrigger: Int = 0,
    val statusMessage: String? = null,
    val records: Map<Int, ZipLevelRecord> = emptyMap(),
    val streak: Int = 0,
    val totalSolved: Int = 0,
    val displayName: String = "Guest"
) {
    val highestUnlockedLevelId: Int
        get() {
            val maxSolved = records.keys.filter { it < 9000 }.maxOrNull() ?: 0
            return maxSolved + 1
        }

    val totalStars: Int
        get() = records.values.sumOf { it.stars }

    val progressFraction: Float
        get() {
            val lvl = currentLevel ?: return 0f
            return (path.size.toFloat() / lvl.totalCells.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
}

class ZipViewModel(
    private val repository: SurvivalRepository?,
    val currentUserId: String,
    defaultDisplayName: String,
    val isGuestMode: Boolean = false
) : ViewModel() {

    private val levelCache = mutableMapOf<Int, ZipLevel>()
    private val campaignLevels = ZipLevelGenerator.buildCampaignLevels(24).also { list ->
        list.forEach { levelCache[it.id] = it }
    }
    private val dailyPuzzle = ZipLevelGenerator.buildDailyLevel()

    private val _ui = MutableStateFlow(
        ZipUiState(
            screen = ZipScreen.HOME,
            levels = campaignLevels,
            dailyLevel = dailyPuzzle,
            currentLevel = campaignLevels.first(),
            path = listOf(campaignLevels.first().startCell),
            displayName = defaultDisplayName.ifBlank { if (isGuestMode) "Guest" else "Player" }
        )
    )
    val ui: StateFlow<ZipUiState> = _ui.asStateFlow()

    private var timerJob: Job? = null
    private var cloudProfile: SurvivorProfile? = null

    init {
        val repo = repository
        if (repo != null && !isGuestMode) {
            viewModelScope.launch {
                val res = repo.ensureProfile(defaultDisplayName.ifBlank { "Player" })
                res.onSuccess { p ->
                    cloudProfile = p
                    val unlockedCount = p.level.toInt().coerceAtLeast(1)
                    val restoredRecords = mutableMapOf<Int, ZipLevelRecord>()
                    for (id in 1 until unlockedCount) {
                        restoredRecords[id] = ZipLevelRecord(id, stars = 3, bestTimeSeconds = 0)
                    }
                    _ui.update { state ->
                        val windowSize = maxOf(24, ((unlockedCount + 11) / 4) * 4)
                        state.copy(
                            displayName = p.callsign.ifBlank { state.displayName },
                            streak = p.daysSurvived.toInt().coerceAtLeast(state.streak),
                            totalSolved = p.kills.toInt().coerceAtLeast(state.totalSolved),
                            records = restoredRecords + state.records,
                            levels = buildVisibleLevels(windowSize)
                        )
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Profile sync unavailable", err)
                }
            }
        }
    }

    private fun levelForId(id: Int): ZipLevel =
        levelCache.getOrPut(id) { ZipLevelGenerator.buildLevel(id) }

    private fun buildVisibleLevels(upToCount: Int): List<ZipLevel> =
        (1..upToCount).map { levelForId(it) }

    fun openHome() {
        stopTimer()
        _ui.update { st ->
            val targetCount = maxOf(24, ((st.highestUnlockedLevelId + 11) / 4) * 4)
            st.copy(
                screen = ZipScreen.HOME,
                levels = buildVisibleLevels(targetCount),
                statusMessage = null
            )
        }
    }

    fun startLevel(levelId: Int) {
        loadLevel(levelForId(levelId))
    }

    fun resumeHighestLevel() {
        startLevel(_ui.value.highestUnlockedLevelId)
    }

    fun startDaily() {
        loadLevel(dailyPuzzle)
    }

    fun nextLevel() {
        val cur = _ui.value.currentLevel ?: return
        if (cur.isDaily) {
            openHome()
            return
        }
        val nextId = cur.id + 1
        loadLevel(levelForId(nextId))
    }

    fun replayLevel() {
        val cur = _ui.value.currentLevel ?: return
        loadLevel(cur)
    }

    private fun loadLevel(level: ZipLevel) {
        stopTimer()
        _ui.update {
            it.copy(
                screen = ZipScreen.PLAY,
                currentLevel = level,
                path = listOf(level.startCell),
                elapsedSeconds = 0,
                moves = 0,
                hintsUsed = 0,
                nextHintCell = null,
                solved = false,
                earnedStars = 0,
                statusMessage = null
            )
        }
        startTimer()
    }

    fun toggle3dTilt() {
        _ui.update { it.copy(tilt3dEnabled = !it.tilt3dEnabled) }
    }

    fun clearPath() {
        val lvl = _ui.value.currentLevel ?: return
        if (_ui.value.solved) return
        _ui.update {
            it.copy(
                path = listOf(lvl.startCell),
                nextHintCell = null,
                moves = it.moves + 1,
                statusMessage = null
            )
        }
    }

    fun undoStep() {
        val state = _ui.value
        if (state.solved || state.path.size <= 1) return
        _ui.update {
            it.copy(
                path = it.path.dropLast(1),
                nextHintCell = null,
                moves = it.moves + 1,
                statusMessage = null
            )
        }
    }

    /**
     * Reveals the next guaranteed-correct step along the true Hamiltonian solution.
     * If the player branched off early, gently rewinds to the shared prefix first.
     */
    fun showHint() {
        val state = _ui.value
        val lvl = state.currentLevel ?: return
        if (state.solved) return

        val sol = lvl.solution
        // Find longest prefix matching true solution
        var matchLen = 0
        while (matchLen < state.path.size && matchLen < sol.size && state.path[matchLen] == sol[matchLen]) {
            matchLen++
        }

        if (matchLen < state.path.size) {
            val rewound = sol.take(matchLen.coerceAtLeast(1))
            val hintCell = sol.getOrNull(rewound.size)
            _ui.update {
                it.copy(
                    path = rewound,
                    nextHintCell = hintCell,
                    hintsUsed = it.hintsUsed + 1,
                    statusMessage = "Rewound to last valid step — follow the golden tile"
                )
            }
        } else {
            val hintCell = sol.getOrNull(matchLen)
            _ui.update {
                it.copy(
                    nextHintCell = hintCell,
                    hintsUsed = it.hintsUsed + 1,
                    statusMessage = "Next step highlighted"
                )
            }
        }
    }

    fun onTapCell(cell: GridCell) {
        val state = _ui.value
        val lvl = state.currentLevel ?: return
        if (state.solved) return

        val existingIdx = state.path.indexOf(cell)
        if (existingIdx >= 0) {
            // Tapping an earlier cell smoothly rewinds path to it
            if (existingIdx < state.path.lastIndex) {
                _ui.update {
                    it.copy(
                        path = state.path.take(existingIdx + 1),
                        nextHintCell = null,
                        moves = it.moves + 1
                    )
                }
            }
            return
        }
        onStepToCell(cell)
    }

    fun onStepToCell(cell: GridCell) {
        val state = _ui.value
        val lvl = state.currentLevel ?: return
        if (state.solved) return

        val path = state.path
        if (path.isEmpty()) {
            if (cell == lvl.startCell) {
                _ui.update { it.copy(path = listOf(cell)) }
            }
            return
        }

        // Backtracking smoothly over the previous cell
        if (path.size >= 2 && cell == path[path.lastIndex - 1]) {
            _ui.update {
                it.copy(
                    path = path.dropLast(1),
                    nextHintCell = null,
                    moves = it.moves + 1,
                    statusMessage = null
                )
            }
            return
        }

        // Ignore if already on current cell or earlier in path (handled by tap to truncate)
        val existingIdx = path.indexOf(cell)
        if (existingIdx >= 0) {
            if (existingIdx < path.lastIndex) {
                _ui.update {
                    it.copy(
                        path = path.take(existingIdx + 1),
                        nextHintCell = null,
                        moves = it.moves + 1
                    )
                }
            }
            return
        }

        val head = path.last()
        if (!head.isOrthogonallyAdjacent(cell)) return

        // Check raised 3D barrier wall
        if (lvl.hasWallBetween(head, cell)) {
            _ui.update { it.copy(statusMessage = "Blocked by wall") }
            return
        }

        // Check ascending checkpoint order
        val cellNum = lvl.checkpoints[cell]
        if (cellNum != null) {
            val highestVisited = path.mapNotNull { lvl.checkpoints[it] }.maxOrNull() ?: 0
            if (cellNum != highestVisited + 1) {
                _ui.update { it.copy(statusMessage = "Visit ${highestVisited + 1} before $cellNum") }
                return
            }
            // Do not finish on the final checkpoint until EVERY tile is filled!
            if (cellNum == lvl.maxCheckpoint && path.size + 1 < lvl.totalCells) {
                _ui.update { it.copy(statusMessage = "Fill every tile before ending on $cellNum") }
                return
            }
        }

        val newPath = path + cell
        val isWin = newPath.size == lvl.totalCells && lvl.checkpoints[cell] == lvl.maxCheckpoint
        if (isWin) {
            handleWin(lvl, newPath, state)
        } else {
            _ui.update {
                it.copy(
                    path = newPath,
                    nextHintCell = if (it.nextHintCell == cell) null else it.nextHintCell,
                    moves = it.moves + 1,
                    statusMessage = null
                )
            }
        }
    }

    private fun handleWin(lvl: ZipLevel, finalPath: List<GridCell>, prev: ZipUiState) {
        stopTimer()
        val stars = when {
            prev.hintsUsed == 0 && prev.elapsedSeconds <= lvl.totalCells * 3 -> 3
            prev.hintsUsed <= 1 -> 2
            else -> 1
        }
        val oldRec = prev.records[lvl.id]
        val bestStars = maxOf(oldRec?.stars ?: 0, stars)
        val bestTime = if (oldRec == null || oldRec.bestTimeSeconds == 0) {
            prev.elapsedSeconds
        } else {
            minOf(oldRec.bestTimeSeconds, prev.elapsedSeconds)
        }
        val updatedRecords = prev.records + (lvl.id to ZipLevelRecord(lvl.id, bestStars, bestTime))
        val newStreak = prev.streak + 1
        val newTotalSolved = if (oldRec == null) prev.totalSolved + 1 else prev.totalSolved

        _ui.update {
            it.copy(
                path = finalPath,
                nextHintCell = null,
                solved = true,
                earnedStars = stars,
                moves = it.moves + 1,
                records = updatedRecords,
                streak = newStreak,
                totalSolved = newTotalSolved,
                statusMessage = null
            )
        }

        // Persist lightweight progress to Firestore if signed in with Google
        val repo = repository
        val base = cloudProfile
        if (repo != null && base != null && !isGuestMode) {
            val updatedProfile = base.copy(
                level = maxOf(base.level, (_ui.value.highestUnlockedLevelId).toLong()),
                xp = (updatedRecords.values.sumOf { it.stars } * 100L),
                kills = newTotalSolved.toLong(),
                daysSurvived = newStreak.toLong()
            )
            cloudProfile = updatedProfile
            viewModelScope.launch {
                repo.saveProfileProgress(updatedProfile)
            }
        }
    }

    fun clearStatus() {
        _ui.update { it.copy(statusMessage = null) }
    }

    private fun startTimer() {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _ui.update { st ->
                    if (!st.solved && st.screen == ZipScreen.PLAY) {
                        st.copy(elapsedSeconds = st.elapsedSeconds + 1)
                    } else {
                        st
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTimer()
    }

    private companion object {
        const val TAG = "ZipViewModel"
    }
}
