package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.PendingSheetState
import com.example.data.ChoreCategory
import com.example.data.PartnerId
import com.example.ui.theme.LocalChoreDuelColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScoreConfirmationSheet(
    sheetState: PendingSheetState,
    partnerAName: String,
    partnerBName: String,
    isSaving: Boolean,
    saveError: String?,
    onDismiss: () -> Unit,
    onSaveNew: (
        title: String,
        rawInput: String,
        category: ChoreCategory,
        durationMinutes: Int,
        effortScore: Int,
        reasoning: String,
        partnerId: PartnerId
    ) -> Unit,
    onUpdateExisting: (
        original: com.example.data.ChoreRecord,
        title: String,
        category: ChoreCategory,
        durationMinutes: Int,
        effortScore: Int,
        reasoning: String,
        partnerId: PartnerId
    ) -> Unit,
    onDeleteExisting: (com.example.data.ChoreRecord) -> Unit
) {
    if (sheetState is PendingSheetState.None) return

    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val duelColors = LocalChoreDuelColors.current

    val isEditing = sheetState is PendingSheetState.EditExisting
    val initialTitle = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.title
        is PendingSheetState.EditExisting -> sheetState.chore.title
        PendingSheetState.None -> ""
    }
    val initialDuration = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.durationMinutes
        is PendingSheetState.EditExisting -> sheetState.chore.durationMinutes
        PendingSheetState.None -> 20
    }
    val initialScore = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.effortScore
        is PendingSheetState.EditExisting -> sheetState.chore.effortScore
        PendingSheetState.None -> 25
    }
    val initialCategory = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.category
        is PendingSheetState.EditExisting -> ChoreCategory.fromKey(sheetState.chore.category)
        PendingSheetState.None -> ChoreCategory.CLEANING
    }
    val initialReasoning = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.reasoning
        is PendingSheetState.EditExisting -> sheetState.chore.aiReasoning
        PendingSheetState.None -> ""
    }
    val initialPartner = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.partnerId
        is PendingSheetState.EditExisting -> PartnerId.fromKey(sheetState.chore.partnerId)
        PendingSheetState.None -> PartnerId.A
    }
    val rawInput = when (sheetState) {
        is PendingSheetState.ConfirmNew -> sheetState.parsed.rawInput
        is PendingSheetState.EditExisting -> sheetState.chore.rawInput
        PendingSheetState.None -> ""
    }

    var title by remember(sheetState) { mutableStateOf(initialTitle) }
    var durationMinutes by remember(sheetState) { mutableIntStateOf(initialDuration) }
    var effortScore by remember(sheetState) { mutableIntStateOf(initialScore) }
    var category by remember(sheetState) { mutableStateOf(initialCategory) }
    var partnerId by remember(sheetState) { mutableStateOf(initialPartner) }

    val activeColor = if (partnerId == PartnerId.A) duelColors.partnerA else duelColors.partnerB
    val activeContainer = if (partnerId == PartnerId.A) duelColors.partnerAContainer else duelColors.partnerBContainer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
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
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(duelColors.victoryGoldContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = duelColors.victoryGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (isEditing) "Edit Chore" else "AI Effort Score",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Effort Score Hero Pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = activeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "$effortScore",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = activeColor
                        )
                        Text(
                            text = "pts",
                            style = MaterialTheme.typography.labelMedium,
                            color = activeColor.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }
            }

            // AI Reasoning Quote Card
            if (initialReasoning.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = duelColors.victoryGold,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                        )
                        Text(
                            text = initialReasoning,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Editable Title
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_title_input")
            )

            // Who did it? Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Who completed it?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PartnerChoiceChip(
                        name = partnerAName,
                        selected = partnerId == PartnerId.A,
                        color = duelColors.partnerA,
                        container = duelColors.partnerAContainer,
                        onClick = { partnerId = PartnerId.A },
                        modifier = Modifier.weight(1f).testTag("sheet_partner_a")
                    )
                    PartnerChoiceChip(
                        name = partnerBName,
                        selected = partnerId == PartnerId.B,
                        color = duelColors.partnerB,
                        container = duelColors.partnerBContainer,
                        onClick = { partnerId = PartnerId.B },
                        modifier = Modifier.weight(1f).testTag("sheet_partner_b")
                    )
                }
            }

            // Adjust Effort Score Slider & Steppers
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Adjust effort score",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { effortScore = (effortScore - 5).coerceAtLeast(1) },
                            modifier = Modifier.testTag("score_minus_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease points by 5",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "$effortScore",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = activeColor,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { effortScore = (effortScore + 5).coerceAtMost(100) },
                            modifier = Modifier.testTag("score_plus_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase points by 5",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Slider(
                    value = effortScore.toFloat(),
                    onValueChange = { effortScore = it.roundToInt().coerceIn(1, 100) },
                    valueRange = 1f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = activeColor,
                        activeTrackColor = activeColor
                    ),
                    modifier = Modifier.testTag("effort_score_slider")
                )
            }

            // Duration stepper row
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
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Estimated time",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { durationMinutes = (durationMinutes - 5).coerceAtLeast(1) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease minutes", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "$durationMinutes min",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = { durationMinutes = (durationMinutes + 5).coerceAtMost(480) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase minutes", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Category Pills
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChoreCategory.entries.forEach { cat ->
                        val selected = category == cat
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(
                                    if (selected) cat.accentColor.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) cat.accentColor else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(99.dp)
                                )
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = if (selected) cat.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) cat.accentColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Inline Save Error Banner (visible above the ModalBottomSheet window!)
            if (!saveError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_save_error_banner")
                ) {
                    Text(
                        text = saveError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Primary Save + optional Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sheetState is PendingSheetState.EditExisting) {
                    OutlinedButton(
                        onClick = { onDeleteExisting(sheetState.chore) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("sheet_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete chore",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        when (sheetState) {
                            is PendingSheetState.ConfirmNew -> onSaveNew(
                                title, rawInput, category, durationMinutes, effortScore, initialReasoning, partnerId
                            )
                            is PendingSheetState.EditExisting -> onUpdateExisting(
                                sheetState.chore, title, category, durationMinutes, effortScore, initialReasoning, partnerId
                            )
                            PendingSheetState.None -> Unit
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = activeColor),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("sheet_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = androidx.compose.ui.graphics.Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Saving...",
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEditing) "Update Chore" else "Save +$effortScore pts",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerChoiceChip(
    name: String,
    selected: Boolean,
    color: androidx.compose.ui.graphics.Color,
    container: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) container else MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) color else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
            ),
            color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
