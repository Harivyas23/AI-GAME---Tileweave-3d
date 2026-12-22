package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.signOut
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PopPink
import com.example.ui.theme.PopViolet
import com.example.ui.theme.SignalEmber
import com.example.zip3d.AnimatedAuroraBackdrop
import com.example.zip3d.TileWeaveLogo
import com.example.zip3d.ZipLevel
import com.example.zip3d.ZipLevelRecord

@Composable
fun ZipHomeScreen(
    viewModel: ZipViewModel,
    onSignedOut: () -> Unit
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val infinite = rememberInfiniteTransition(label = "homePulse")
    val playPulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Reverse),
        label = "playBtnScale"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedAuroraBackdrop(accentColor = PopPink)
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TileWeaveLogo(size = 40.dp)
                            Text(
                                text = "TILEWEAVE",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = if (viewModel.isGuestMode) "3D Path Puzzle • Guest Mode" else "3D Path Puzzle • ${state.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                        IconButton(
                            onClick = {
                                if (viewModel.isGuestMode) {
                                    onSignedOut()
                                } else {
                                    signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                }
                            },
                            modifier = Modifier.size(48.dp).testTag("account_action_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = if (viewModel.isGuestMode) "Switch to Google Sign-In" else "Sign out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Play Card
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(SignalEmber, PopPink, GlacierCyan)),
                            shape = RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LEVEL ${state.highestUnlockedLevelId}",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = SignalEmber
                                )
                                Text(
                                    text = "Connect the numbers in order & pop every 3D tile!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { viewModel.resumeHighestLevel() },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalEmber, contentColor = PineObsidian),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(52.dp)
                                    .scale(playPulse)
                                    .testTag("play_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("PLAY", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.startDaily() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(52.dp).testTag("daily_button")
                            ) {
                                Icon(Icons.Filled.Today, contentDescription = null, tint = GlacierCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("DAILY", color = GlacierCyan, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Compact Stats Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeStatCard("SOLVED", "${state.totalSolved}", MeadowSage, Modifier.weight(1f))
                    HomeStatCard("STARS", "${state.totalStars}", SignalEmber, Modifier.weight(1f))
                    HomeStatCard("STREAK", "${state.streak}", GlacierCyan, Modifier.weight(1f))
                }
            }

            // How to Play (3 ultra-simple visual rules)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RulePill("1", "Start at 1")
                        RulePill("2", "Go in order")
                        RulePill("3", "Fill all tiles")
                    }
                }
            }

            // Levels Section Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "ENDLESS PUZZLES (∞)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }

            // Level Grid (1..24)
            items(state.levels, key = { it.id }) { lvl ->
                val record = state.records[lvl.id]
                val unlocked = lvl.id <= state.highestUnlockedLevelId
                LevelTile(
                    level = lvl,
                    record = record,
                    unlocked = unlocked,
                    isCurrent = lvl.id == state.highestUnlockedLevelId,
                    onClick = { if (unlocked) viewModel.startLevel(lvl.id) }
                )
            }
        }
    }
}

@Composable
private fun HomeStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RulePill(step: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(shape = CircleShape, color = SignalEmber, modifier = Modifier.size(20.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(step, style = MaterialTheme.typography.labelSmall, color = PineObsidian, fontWeight = FontWeight.Bold)
            }
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LevelTile(
    level: ZipLevel,
    record: ZipLevelRecord?,
    unlocked: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val borderCol = when {
        isCurrent -> level.theme.pathCore
        record != null -> level.theme.pathCore.copy(alpha = 0.72f)
        else -> level.theme.pathCore.copy(alpha = 0.25f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (unlocked) MaterialTheme.colorScheme.surface.copy(alpha = 0.92f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
        modifier = Modifier
            .height(74.dp)
            .border(if (isCurrent) 2.2.dp else 1.2.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable(enabled = unlocked) { onClick() }
            .testTag("level_tile_${level.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!unlocked) {
                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Color.Gray, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    text = "${level.id}",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isCurrent) level.theme.pathCore else MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${level.size}×${level.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    for (i in 1..3) {
                        Icon(
                            imageVector = if (record != null && i <= record.stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (record != null && i <= record.stars) SignalEmber else Color.Gray.copy(alpha = 0.4f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
        }
    }
}
