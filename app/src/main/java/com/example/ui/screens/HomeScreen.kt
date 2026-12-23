package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AiScoringState
import com.example.ChoreDuelUiState
import com.example.R
import com.example.data.ChoreRecord
import com.example.data.PartnerId
import com.example.data.WeekScheduleHelper
import com.example.ui.components.ChoreEntryRow
import com.example.ui.components.TugOfWarBar
import com.example.ui.theme.LocalChoreDuelColors
import java.util.Locale

private val SAMPLE_CHORE_CHIPS = listOf(
    "Took out the bins",
    "Vacuumed dog hair in living room",
    "Cooked dinner & cleaned kitchen",
    "1 hr bathroom deep clean",
    "Folded 2 loads of laundry"
)

@Composable
fun HomeScreen(
    uiState: ChoreDuelUiState,
    quickInput: String,
    aiState: AiScoringState,
    onQuickInputChanged: (String) -> Unit,
    onSubmitAiScore: () -> Unit,
    onVoiceTextReceived: (String) -> Unit,
    onVoiceUnavailable: () -> Unit,
    onSelectPartner: (PartnerId) -> Unit,
    onOpenEditChore: (ChoreRecord) -> Unit,
    onDeleteChore: (ChoreRecord) -> Unit,
    onDismissAiError: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onEndWeekClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val duelColors = LocalChoreDuelColors.current
    val settings = uiState.settings
    val snapshot = uiState.currentWeekSnapshot
    val activePartner = PartnerId.fromKey(settings.activePartnerId)
    val activeColor = if (activePartner == PartnerId.A) duelColors.partnerA else duelColors.partnerB
    val activeName = if (activePartner == PartnerId.A) settings.partnerAName else settings.partnerBName
    val keyboard = LocalSoftwareKeyboardController.current

    // Zero-permission system speech recognizer intent launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val best = matches?.firstOrNull()
            if (!best.isNullOrBlank()) {
                onVoiceTextReceived(best)
            }
        }
    }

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
            // 1. Top Header with App Mark & One-Tap Partner Switcher
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ChoreDuel",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Week ${settings.currentWeekNumber} · Fairplay scoreboard",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // One-Tap Partner Profile Switcher Pill
                    PartnerSwitcherPill(
                        partnerAName = settings.partnerAName,
                        partnerBName = settings.partnerBName,
                        activePartner = activePartner,
                        onSelect = onSelectPartner
                    )
                }
            }

            // Optional Cloud Sync Error Banner
            if (uiState.syncError != null) {
                item(key = "sync_error") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.syncError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 2. Weekly Head-to-Head Scoreboard Hero Card
            item(key = "scoreboard") {
                ScoreboardHeroCard(
                    partnerAName = settings.partnerAName,
                    partnerBName = settings.partnerBName,
                    partnerAScore = snapshot.partnerAScore,
                    partnerBScore = snapshot.partnerBScore,
                    choreCount = snapshot.choreCount,
                    totalMinutes = snapshot.totalMinutes,
                    resetDayOfWeek = settings.resetDayOfWeek,
                    resetHour = settings.resetHour,
                    resetMinute = settings.resetMinute,
                    nextResetMillis = uiState.nextResetMillis,
                    weeklyReward = settings.weeklyReward,
                    onEndWeekClicked = onEndWeekClicked
                )
            }

            // 3. Prominent Natural-Language AI Quick-Add Bar
            item(key = "quick_add") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Logging as $activeName",
                            style = MaterialTheme.typography.labelMedium,
                            color = activeColor
                        )
                        Text(
                            text = "Enter points manually",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenManualEntry() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("quick_manual_entry_button")
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.5.dp,
                                color = if (aiState is AiScoringState.Scoring) activeColor
                                else activeColor.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(24.dp)
                            ),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (quickInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.quick_add_placeholder),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = quickInput,
                                    onValueChange = onQuickInputChanged,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(activeColor),
                                    singleLine = false,
                                    maxLines = 3,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            keyboard?.hide()
                                            onSubmitAiScore()
                                        }
                                    ),
                                    enabled = aiState !is AiScoringState.Scoring,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quick_add_input")
                                )
                            }

                            // Clear or Mic IconButton
                            if (quickInput.isNotEmpty() && aiState !is AiScoringState.Scoring) {
                                IconButton(
                                    onClick = { onQuickInputChanged("") },
                                    modifier = Modifier.testTag("clear_input_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear text",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "What chore did you finish?")
                                        }
                                        try {
                                            speechLauncher.launch(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            onVoiceUnavailable()
                                        }
                                    },
                                    enabled = aiState !is AiScoringState.Scoring,
                                    modifier = Modifier.testTag("voice_input_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.voice_input_desc),
                                        tint = activeColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    keyboard?.hide()
                                    onSubmitAiScore()
                                },
                                enabled = quickInput.isNotBlank() && aiState !is AiScoringState.Scoring,
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = activeColor,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("score_chore_button")
                            ) {
                                if (aiState is AiScoringState.Scoring) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.quick_add_action),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }

                    // Scoring progress hint
                    AnimatedVisibility(
                        visible = aiState is AiScoringState.Scoring,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = duelColors.victoryGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Scoring effort, unpleasantness & time...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Transparent AI Error Banner with Retry & Manual fallback choice
                    AnimatedVisibility(
                        visible = aiState is AiScoringState.Error,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val err = aiState as? AiScoringState.Error
                        if (err != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_scoring_error_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = err.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = { onSubmitAiScore() },
                                            modifier = Modifier.testTag("retry_ai_button")
                                        ) {
                                            Text("Retry")
                                        }
                                        TextButton(
                                            onClick = onOpenManualEntry,
                                            modifier = Modifier.testTag("manual_log_button")
                                        ) {
                                            Text("Score manually")
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        TextButton(onClick = onDismissAiError) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick inspiration phrase chips (shown when input empty)
                    if (quickInput.isEmpty() && aiState !is AiScoringState.Scoring) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SAMPLE_CHORE_CHIPS.forEach { sample ->
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { onQuickInputChanged(sample) }
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Empty State or Day-Grouped Weekly Feed
            if (uiState.dayGroups.isEmpty()) {
                item(key = "empty_state") {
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
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_chores),
                                contentDescription = "Spotless home illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(168.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                            Text(
                                text = stringResource(R.string.empty_week_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.empty_week_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                uiState.dayGroups.forEach { group ->
                    item(key = "day_header_${group.dayKey}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.headerLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${group.totalPoints} pts total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(items = group.chores, key = { it.id }) { chore ->
                        ChoreEntryRow(
                            chore = chore,
                            partnerAName = settings.partnerAName,
                            partnerBName = settings.partnerBName,
                            onEdit = { onOpenEditChore(chore) },
                            onDelete = { onDeleteChore(chore) }
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PartnerSwitcherPill(
    partnerAName: String,
    partnerBName: String,
    activePartner: PartnerId,
    onSelect: (PartnerId) -> Unit
) {
    val duelColors = LocalChoreDuelColors.current
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            shape = RoundedCornerShape(99.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PartnerPillSegment(
                label = partnerAName.take(8),
                selected = activePartner == PartnerId.A,
                selectedColor = duelColors.partnerA,
                onClick = { onSelect(PartnerId.A) },
                testTag = "switch_partner_a"
            )
            PartnerPillSegment(
                label = partnerBName.take(8),
                selected = activePartner == PartnerId.B,
                selectedColor = duelColors.partnerB,
                onClick = { onSelect(PartnerId.B) },
                testTag = "switch_partner_b"
            )
        }
    }
}

@Composable
private fun PartnerPillSegment(
    label: String,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bg by animateColorAsState(
        targetValue = if (selected) selectedColor else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "partner_segment_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "partner_segment_text"
    )

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ScoreboardHeroCard(
    partnerAName: String,
    partnerBName: String,
    partnerAScore: Int,
    partnerBScore: Int,
    choreCount: Int,
    totalMinutes: Int,
    resetDayOfWeek: Int,
    resetHour: Int,
    resetMinute: Int,
    nextResetMillis: Long,
    weeklyReward: String,
    onEndWeekClicked: () -> Unit
) {
    val duelColors = LocalChoreDuelColors.current
    val aLeads = partnerAScore > partnerBScore
    val bLeads = partnerBScore > partnerAScore
    val countdown = WeekScheduleHelper.formatCountdown(nextResetMillis, System.currentTimeMillis())
    val resetScheduleText = "${WeekScheduleHelper.dayShortName(resetDayOfWeek)} ${WeekScheduleHelper.formatTime12Hour(resetHour, resetMinute)}"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(28.dp)
            ),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            duelColors.partnerAContainer.copy(alpha = if (duelColors.isDark) 0.55f else 0.65f),
                            MaterialTheme.colorScheme.surface,
                            duelColors.partnerBContainer.copy(alpha = if (duelColors.isDark) 0.55f else 0.65f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Countdown & Reward Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$resetScheduleText · $countdown",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    if (choreCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = duelColors.victoryGoldContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(99.dp))
                                .clickable(onClick = onEndWeekClicked)
                                .testTag("hero_crown_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Crown winner",
                                    tint = duelColors.victoryGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "End Week",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = duelColors.onVictoryGoldContainer
                                )
                            }
                        }
                    }
                }

                // Giant Head-to-Head Score Display
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Partner A Column
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (aLeads) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Leading",
                                    tint = duelColors.victoryGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = partnerAName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = duelColors.partnerA,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$partnerAScore",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // VS badge
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            tonalElevation = 2.dp
                        ) {
                            Text(
                                text = "VS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (choreCount > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$choreCount ${if (choreCount == 1) "task" else "tasks"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Partner B Column
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = partnerBName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = duelColors.partnerB,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (bLeads) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Leading",
                                    tint = duelColors.victoryGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "$partnerBScore",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Live Tug-of-War Progress Bar
                TugOfWarBar(
                    partnerAName = partnerAName,
                    partnerBName = partnerBName,
                    partnerAScore = partnerAScore,
                    partnerBScore = partnerBScore,
                    barHeight = 14.dp
                )

                // Current Stakes / Reward Chip
                if (weeklyReward.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = duelColors.victoryGold.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = duelColors.victoryGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Stakes: $weeklyReward",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (totalMinutes > 0) {
                                Text(
                                    text = WeekScheduleHelper.formatDuration(totalMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
