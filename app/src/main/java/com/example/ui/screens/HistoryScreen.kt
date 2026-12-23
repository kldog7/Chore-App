package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ChoreDuelUiState
import com.example.R
import com.example.data.CategoryBreakdown
import com.example.data.PartnerId
import com.example.data.WeekScheduleHelper
import com.example.data.WeekSummaryRecord
import com.example.ui.components.TugOfWarBar
import com.example.ui.theme.LocalChoreDuelColors

@Composable
fun HistoryScreen(
    uiState: ChoreDuelUiState,
    onOpenPastWeek: (WeekSummaryRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val duelColors = LocalChoreDuelColors.current
    val settings = uiState.settings
    val allTime = uiState.allTimeStats

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "history_header") {
                Column {
                    Text(
                        text = "History & Stats",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Lifetime tally, category strengths & past champions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. All-Time Tally Card
            item(key = "all_time_tally") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.all_time_tally_label),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            if (allTime.currentStreakWinner != null && allTime.currentStreakCount >= 2) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = duelColors.victoryGoldContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = duelColors.victoryGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${allTime.currentStreakWinner} · ${allTime.currentStreakCount}W streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = duelColors.onVictoryGoldContainer
                                        )
                                    }
                                }
                            }
                        }

                        // Weeks Won Boxes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WinTallyTile(
                                label = "${settings.partnerAName} wins",
                                value = "${allTime.partnerAWins}",
                                accent = duelColors.partnerA,
                                container = duelColors.partnerAContainer,
                                modifier = Modifier.weight(1f)
                            )
                            WinTallyTile(
                                label = "Ties",
                                value = "${allTime.ties}",
                                accent = duelColors.victoryGold,
                                container = duelColors.victoryGoldContainer,
                                modifier = Modifier.weight(0.7f)
                            )
                            WinTallyTile(
                                label = "${settings.partnerBName} wins",
                                value = "${allTime.partnerBWins}",
                                accent = duelColors.partnerB,
                                container = duelColors.partnerBContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Lifetime Points Split
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Lifetime Points (${allTime.totalChoresLogged} chores)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${allTime.partnerALifetimePoints} vs ${allTime.partnerBLifetimePoints}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TugOfWarBar(
                                partnerAName = settings.partnerAName,
                                partnerBName = settings.partnerBName,
                                partnerAScore = allTime.partnerALifetimePoints,
                                partnerBScore = allTime.partnerBLifetimePoints,
                                barHeight = 12.dp
                            )
                        }
                    }
                }
            }

            // 2. All-Time Category Ownership Breakdown
            if (allTime.categoryBreakdowns.isNotEmpty()) {
                item(key = "category_breakdown") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.category_breakdown_label),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Who tends to handle each area of the home",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            allTime.categoryBreakdowns.forEach { cat ->
                                CategoryOwnershipRow(
                                    cat = cat,
                                    partnerAName = settings.partnerAName,
                                    partnerBName = settings.partnerBName
                                )
                            }
                        }
                    }
                }
            }

            // 3. Past Weeks Header
            item(key = "past_weeks_header") {
                Text(
                    text = stringResource(R.string.past_weeks_label),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }

            if (uiState.weekSummaries.isEmpty()) {
                item(key = "empty_history") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(22.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.no_history_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.no_history_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(items = uiState.weekSummaries, key = { it.id }) { summary ->
                    PastWeekCard(
                        summary = summary,
                        onClick = { onOpenPastWeek(summary) }
                    )
                }
            }

            item(key = "history_bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun WinTallyTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryOwnershipRow(
    cat: CategoryBreakdown,
    partnerAName: String,
    partnerBName: String
) {
    val duelColors = LocalChoreDuelColors.current
    val leaderText = when {
        cat.partnerAPoints > cat.partnerBPoints -> "$partnerAName leads"
        cat.partnerBPoints > cat.partnerAPoints -> "$partnerBName leads"
        else -> "Even split"
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(cat.category.accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = cat.category.icon,
                        contentDescription = null,
                        tint = cat.category.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = cat.category.label,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = leaderText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${cat.partnerAPoints} – ${cat.partnerBPoints}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(duelColors.partnerB)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(cat.partnerAShare.coerceIn(0.03f, 0.97f))
                    .clip(CircleShape)
                    .background(duelColors.partnerA)
            )
        }
    }
}

@Composable
private fun PastWeekCard(
    summary: WeekSummaryRecord,
    onClick: () -> Unit
) {
    val duelColors = LocalChoreDuelColors.current
    val winnerName = when (summary.winnerId) {
        PartnerId.A.key -> summary.partnerAName
        PartnerId.B.key -> summary.partnerBName
        else -> "Tie Game"
    }
    val winnerColor = when (summary.winnerId) {
        PartnerId.A.key -> duelColors.partnerA
        PartnerId.B.key -> duelColors.partnerB
        else -> duelColors.victoryGold
    }
    val total = summary.partnerAScore + summary.partnerBScore
    val aPct = if (total == 0) 50 else ((summary.partnerAScore * 100f) / total).toInt().coerceIn(0, 100)
    val bPct = if (total == 0) 50 else (100 - aPct).coerceIn(0, 100)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("past_week_card_${summary.id}")
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Week ${summary.weekNumber}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = WeekScheduleHelper.formatDateRange(summary.startMillis, summary.endMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = winnerColor.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = winnerColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = winnerName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = winnerColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${summary.partnerAName} ${summary.partnerAScore} ($aPct%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = duelColors.partnerA
                )
                Text(
                    text = "${summary.partnerBName} ${summary.partnerBScore} ($bPct%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = duelColors.partnerB
                )
            }

            TugOfWarBar(
                partnerAName = summary.partnerAName,
                partnerBName = summary.partnerBName,
                partnerAScore = summary.partnerAScore,
                partnerBScore = summary.partnerBScore,
                barHeight = 10.dp,
                showLabels = false
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.rewardText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = duelColors.victoryGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = summary.rewardText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!summary.biggestChoreTitle.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = duelColors.victoryGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${summary.biggestChoreScore} pts MVP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
