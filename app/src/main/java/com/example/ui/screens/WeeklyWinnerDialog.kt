package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CategoryBreakdown
import com.example.data.ChoreCategory
import com.example.data.PartnerId
import com.example.data.WeekCelebrationData
import com.example.data.WeekScheduleHelper
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.TugOfWarBar
import com.example.ui.theme.CelebrationCardBorder
import com.example.ui.theme.CelebrationDeep
import com.example.ui.theme.CelebrationGoldText
import com.example.ui.theme.CelebrationSurface
import com.example.ui.theme.PartnerACoralDark
import com.example.ui.theme.PartnerBTealDark
import com.example.ui.theme.VictoryGold
import kotlin.math.abs

@Composable
fun WeeklyWinnerDialog(
    data: WeekCelebrationData,
    onDismiss: () -> Unit
) {
    val summary = data.summary
    var confettiBurstKey by remember { mutableIntStateOf(1) }
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(summary.id) {
        revealed = true
    }

    val bannerScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "celebration_banner_scale"
    )

    val winnerHeadline = when (summary.winnerId) {
        PartnerId.A.key -> "${summary.partnerAName} Wins the Week!"
        PartnerId.B.key -> "${summary.partnerBName} Wins the Week!"
        else -> "It's a Legendary Tie!"
    }
    val winnerSubline = when (summary.winnerId) {
        PartnerId.A.key -> "Took the crown by ${abs(summary.partnerAScore - summary.partnerBScore)} points"
        PartnerId.B.key -> "Took the crown by ${abs(summary.partnerBScore - summary.partnerAScore)} points"
        else -> "Deadlocked at ${summary.partnerAScore} pts each — split the reward!"
    }
    val winnerAccent = when (summary.winnerId) {
        PartnerId.A.key -> PartnerACoralDark
        PartnerId.B.key -> PartnerBTealDark
        else -> CelebrationGoldText
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF281C2E),
                            CelebrationDeep,
                            Color(0xFF141118)
                        )
                    )
                )
        ) {
            // Scrollable Celebration Content
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 580.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top action bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = CelebrationSurface,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = CelebrationCardBorder,
                                shape = RoundedCornerShape(99.dp)
                            )
                        ) {
                            Text(
                                text = "WEEK ${summary.weekNumber} · ${WeekScheduleHelper.formatDateRange(summary.startMillis, summary.endMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CelebrationGoldText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("celebration_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close celebration",
                                tint = Color(0xFFE7E0EE)
                            )
                        }
                    }

                    // Illustrated Crown & Trophy Hero Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(bannerScale)
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(VictoryGold, winnerAccent, VictoryGold)
                                ),
                                shape = RoundedCornerShape(26.dp)
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_weekly_trophy),
                            contentDescription = "Weekly champion trophy celebration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                        )
                    }

                    // Winner Headline
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = winnerHeadline,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = winnerSubline,
                            style = MaterialTheme.typography.titleSmall,
                            color = winnerAccent,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Customized Weekly Reward Ticket Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(VictoryGold, Color(0xFFFFE599), VictoryGold)
                                ),
                                shape = RoundedCornerShape(22.dp)
                            ),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF332613)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(VictoryGold.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = null,
                                    tint = CelebrationGoldText,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.winner_reward_label),
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                    color = CelebrationGoldText
                                )
                                Text(
                                    text = summary.rewardText.ifBlank { "Bragging rights for the whole week!" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Final Score Comparison Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = CelebrationCardBorder,
                                shape = RoundedCornerShape(22.dp)
                            ),
                        shape = RoundedCornerShape(22.dp),
                        color = CelebrationSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "FINAL SCORE COMPARISON",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                color = Color(0xFFB8ADC4)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FinalScoreColumn(
                                    name = summary.partnerAName,
                                    score = summary.partnerAScore,
                                    color = PartnerACoralDark,
                                    isWinner = summary.winnerId == PartnerId.A.key,
                                    alignStart = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "VS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF9C91A8)
                                )
                                FinalScoreColumn(
                                    name = summary.partnerBName,
                                    score = summary.partnerBScore,
                                    color = PartnerBTealDark,
                                    isWinner = summary.winnerId == PartnerId.B.key,
                                    alignStart = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            TugOfWarBar(
                                partnerAName = summary.partnerAName,
                                partnerBName = summary.partnerBName,
                                partnerAScore = summary.partnerAScore,
                                partnerBScore = summary.partnerBScore,
                                partnerAColor = PartnerACoralDark,
                                partnerBColor = PartnerBTealDark,
                                labelColor = Color(0xFFD2C9DC),
                                barHeight = 14.dp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MiniSummaryPill(
                                    label = "Total Chores",
                                    value = "${summary.totalChores}"
                                )
                                MiniSummaryPill(
                                    label = "Total Points",
                                    value = "${summary.partnerAScore + summary.partnerBScore}"
                                )
                                MiniSummaryPill(
                                    label = "Time Spent",
                                    value = WeekScheduleHelper.formatDuration(summary.totalMinutes).ifBlank { "—" }
                                )
                            }
                        }
                    }

                    // Biggest Single Chore of the Week Spotlight
                    if (!summary.biggestChoreTitle.isNullOrBlank()) {
                        val bigPartnerName = if (summary.biggestChorePartnerId == PartnerId.B.key) {
                            summary.partnerBName
                        } else {
                            summary.partnerAName
                        }
                        val bigPartnerColor = if (summary.biggestChorePartnerId == PartnerId.B.key) {
                            PartnerBTealDark
                        } else {
                            PartnerACoralDark
                        }
                        val bigCategory = ChoreCategory.fromKey(summary.biggestChoreCategory)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = bigPartnerColor.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(22.dp)
                                ),
                            shape = RoundedCornerShape(22.dp),
                            color = CelebrationSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = CelebrationGoldText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.biggest_chore_label),
                                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
                                            color = CelebrationGoldText
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = bigPartnerColor.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = "${summary.biggestChoreScore} pts",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = bigPartnerColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = summary.biggestChoreTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "by $bigPartnerName",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = bigPartnerColor
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = bigCategory.icon,
                                            contentDescription = null,
                                            tint = bigCategory.accentColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = bigCategory.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFD2C9DC)
                                        )
                                    }
                                    if (summary.biggestChoreDuration > 0) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = Color(0xFFD2C9DC),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = WeekScheduleHelper.formatDuration(summary.biggestChoreDuration),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFD2C9DC)
                                            )
                                        }
                                    }
                                }

                                if (!summary.biggestChoreReasoning.isNullOrBlank()) {
                                    Text(
                                        text = "\"${summary.biggestChoreReasoning}\"",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = Color(0xFFB8ADC4)
                                    )
                                }
                            }
                        }
                    }

                    // Category Breakdown Card
                    if (data.categoryBreakdowns.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = CelebrationCardBorder,
                                    shape = RoundedCornerShape(22.dp)
                                ),
                            shape = RoundedCornerShape(22.dp),
                            color = CelebrationSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "CATEGORY BREAKDOWN",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                    color = Color(0xFFB8ADC4)
                                )
                                data.categoryBreakdowns.forEach { cat ->
                                    CelebrationCategoryRow(cat = cat)
                                }
                            }
                        }
                    }

                    // Bottom Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { confettiBurstKey++ },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("replay_confetti_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Celebration,
                                contentDescription = stringResource(R.string.replay_confetti),
                                tint = CelebrationGoldText,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VictoryGold,
                                contentColor = Color(0xFF261A00)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("start_new_week_button")
                        ) {
                            Text(
                                text = if (data.isLiveArchive) {
                                    stringResource(R.string.start_new_week)
                                } else {
                                    "Back to History"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Live Confetti Physics Overlay on top (non-blocking touches!)
            ConfettiOverlay(
                burstKey = confettiBurstKey,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun FinalScoreColumn(
    name: String,
    score: Int,
    color: Color,
    isWinner: Boolean,
    alignStart: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.End
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isWinner && alignStart) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "Winner",
                    tint = CelebrationGoldText,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isWinner && !alignStart) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = "Winner",
                    tint = CelebrationGoldText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = "$score",
            style = MaterialTheme.typography.displayLarge,
            color = Color.White
        )
    }
}

@Composable
private fun MiniSummaryPill(label: String, value: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFB8ADC4)
        )
    }
}

@Composable
private fun CelebrationCategoryRow(cat: CategoryBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = cat.category.icon,
                    contentDescription = null,
                    tint = cat.category.accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = cat.category.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
            Text(
                text = "${cat.partnerAPoints} – ${cat.partnerBPoints} pts",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD2C9DC)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(PartnerBTealDark)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(cat.partnerAShare.coerceIn(0.03f, 0.97f))
                    .clip(CircleShape)
                    .background(PartnerACoralDark)
            )
        }
    }
}
