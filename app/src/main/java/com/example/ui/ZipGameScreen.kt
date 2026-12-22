package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.SignalEmber
import com.example.zip3d.AnimatedAuroraBackdrop
import com.example.zip3d.ConfettiBurstOverlay
import com.example.zip3d.ZipBoard3D
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ZipGameScreen(viewModel: ZipViewModel) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val level = state.currentLevel ?: return

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(2100L)
            viewModel.clearStatus()
        }
    }

    BackHandler {
        viewModel.openHome()
    }

    val visitedCheckpoints = state.path.mapNotNull { level.checkpoints[it] }.toSet()
    val nextNum = (visitedCheckpoints.maxOrNull() ?: 0) + 1

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedAuroraBackdrop(accentColor = level.theme.pathCore)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Minimal Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    IconButton(
                        onClick = { viewModel.openHome() },
                        modifier = Modifier.size(48.dp).testTag("back_to_levels_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to levels",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (level.isDaily) "DAILY ZIP" else "LEVEL ${level.id}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${level.size}×${level.size} • ${level.difficulty.label} • ${level.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 3D / 2D Perspective Toggle
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (state.tilt3dEnabled) level.theme.pathCore else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { viewModel.toggle3dTilt() }
                        .testTag("toggle_3d_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.ViewInAr,
                            contentDescription = "Toggle 3D tilt",
                            tint = if (state.tilt3dEnabled) PineObsidian else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (state.tilt3dEnabled) "3D" else "2D",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.tilt3dEnabled) PineObsidian else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. Progress + Timer Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = SignalEmber, modifier = Modifier.size(14.dp))
                        Text(
                            text = formatSeconds(state.elapsedSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { state.progressFraction },
                    color = level.theme.pathCore,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Text(
                    text = "${state.path.size}/${level.totalCells}",
                    style = MaterialTheme.typography.labelMedium,
                    color = level.theme.pathHighlight
                )
            }

            // Transient helper toast (blocked by wall, checkpoint order, etc.)
            Box(
                modifier = Modifier.height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                state.statusMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = level.theme.pathCore.copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = PineObsidian,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                } ?: Text(
                    text = if (state.solved) "PUZZLE COMPLETE!" else "Drag 1 → ${level.maxCheckpoint} and fill every tile",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 3. Centerpiece Tactile 3D Extruded Zip Board
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                contentAlignment = Alignment.Center
            ) {
                ZipBoard3D(
                    level = level,
                    path = state.path,
                    nextHintCell = state.nextHintCell,
                    solved = state.solved,
                    tilt3dEnabled = state.tilt3dEnabled,
                    shakeTrigger = state.shakeTrigger,
                    onStepToCell = { viewModel.onStepToCell(it) },
                    onTapCell = { viewModel.onTapCell(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4. Checkpoint Sequence Chips (1 -> 2 -> 3 -> ... -> N)
            Row(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (num in 1..level.maxCheckpoint) {
                    val done = num in visitedCheckpoints
                    val isTarget = !done && num == nextNum && !state.solved
                    val chipScale by animateFloatAsState(
                        targetValue = when {
                            isTarget -> 1.18f
                            done -> 1.04f
                            else -> 0.94f
                        },
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "chipScale_$num"
                    )
                    Surface(
                        shape = CircleShape,
                        color = when {
                            done -> level.theme.pathCore
                            isTarget -> Color(0xFF2E2661)
                            else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                        },
                        modifier = Modifier
                            .scale(chipScale)
                            .size(32.dp)
                            .border(
                                width = if (isTarget) 2.2.dp else 1.dp,
                                color = if (isTarget) level.theme.pathHighlight else Color.White.copy(alpha = 0.22f),
                                shape = CircleShape
                            )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = num.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) PineObsidian else MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Bottom Tactile Control Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DockButton(
                    label = "UNDO",
                    icon = Icons.AutoMirrored.Filled.Undo,
                    enabled = state.path.size > 1 && !state.solved,
                    accent = MaterialTheme.colorScheme.onSurface,
                    tag = "undo_button",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.undoStep() }
                )
                DockButton(
                    label = "CLEAR",
                    icon = Icons.Filled.Refresh,
                    enabled = state.path.size > 1 && !state.solved,
                    accent = MaterialTheme.colorScheme.onSurface,
                    tag = "clear_button",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.clearPath() }
                )
                DockButton(
                    label = "HINT",
                    icon = Icons.Filled.Lightbulb,
                    enabled = !state.solved,
                    accent = SignalEmber,
                    tag = "hint_button",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.showHint() }
                )
                DockButton(
                    label = "LEVELS",
                    icon = Icons.Filled.GridView,
                    enabled = true,
                    accent = level.theme.pathCore,
                    tag = "levels_button",
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.openHome() }
                )
            }
        }

        // 6. Rainbow Confetti Fountain
        ConfettiBurstOverlay(trigger = if (state.solved) level.id + state.moves else 0)

        // 7. Celebratory Solved Overlay
        AnimatedVisibility(
            visible = state.solved,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PineObsidian.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 340.dp)
                        .border(2.dp, level.theme.pathCore.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = if (level.isDaily) "DAILY WEAVED!" else "LEVEL WEAVED!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = level.theme.pathCore
                        )
                        // 3 Stars Display with bouncy scale pop
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (i in 1..3) {
                                val earned = i <= state.earnedStars
                                val starScale by animateFloatAsState(
                                    targetValue = if (state.solved && earned) 1.18f else 0.92f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                                    label = "star_$i"
                                )
                                Icon(
                                    imageVector = if (earned) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = if (earned) "Star earned" else "Star not earned",
                                    tint = if (earned) SignalEmber else Color.Gray,
                                    modifier = Modifier.size(42.dp).scale(starScale)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MiniStat("TIME", formatSeconds(state.elapsedSeconds))
                            MiniStat("MOVES", state.moves.toString())
                            MiniStat("STREAK", "${state.streak}")
                        }
                        Button(
                            onClick = { viewModel.nextLevel() },
                            colors = ButtonDefaults.buttonColors(containerColor = level.theme.pathCore, contentColor = PineObsidian),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("next_level_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (level.isDaily) "BACK TO LEVELS" else "NEXT LEVEL",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.replayLevel() },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("replay_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("REPLAY")
                            }
                            OutlinedButton(
                                onClick = { viewModel.openHome() },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("LEVELS")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 0.92f else 0.42f),
        modifier = modifier
            .height(54.dp)
            .clickable(enabled = enabled) { onClick() }
            .testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) accent else Color.Gray,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else Color.Gray,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MeadowSage)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun formatSeconds(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
