package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ChoreDuelUiState
import com.example.R
import com.example.data.ThemeMode
import com.example.data.WeekScheduleHelper
import com.example.ui.components.HouseholdSharingCard
import com.example.ui.theme.LocalChoreDuelColors

private val REWARD_IDEAS = listOf(
    "Winner picks Friday takeaway",
    "Loser makes coffee all week",
    "Winner skips dishes for 3 days",
    "Movie night pick + snacks"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: ChoreDuelUiState,
    currentUserId: String,
    accountEmail: String?,
    onSaveNames: (String, String) -> Unit,
    onSaveReward: (String) -> Unit,
    onUpdateResetSchedule: (dayOfWeek: Int, hour: Int, minute: Int) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onEndWeekAndCrown: () -> Unit,
    onInviteByEmail: (String) -> Unit,
    onCancelInvite: () -> Unit,
    onRegenerateCode: () -> Unit,
    onJoinDifferentHousehold: (String) -> Unit,
    onRemovePartner: () -> Unit,
    onLeaveHousehold: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val duelColors = LocalChoreDuelColors.current
    val settings = uiState.settings
    val snapshot = uiState.currentWeekSnapshot

    var partnerAInput by remember(settings.partnerAName) { mutableStateOf(settings.partnerAName) }
    var partnerBInput by remember(settings.partnerBName) { mutableStateOf(settings.partnerBName) }
    var rewardInput by remember(settings.weeklyReward) { mutableStateOf(settings.weeklyReward) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showConfirmEndWeek by remember { mutableStateOf(false) }

    LaunchedEffect(settings.partnerAName) { partnerAInput = settings.partnerAName }
    LaunchedEffect(settings.partnerBName) { partnerBInput = settings.partnerBName }
    LaunchedEffect(settings.weeklyReward) { rewardInput = settings.weeklyReward }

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
            item(key = "settings_header") {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Partner profiles, weekly reset time & custom stakes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 0. Shared Household & Partner Invite Card
            item(key = "household_sharing") {
                HouseholdSharingCard(
                    household = uiState.household,
                    currentUserId = currentUserId,
                    onInviteByEmail = onInviteByEmail,
                    onCancelInvite = onCancelInvite,
                    onRegenerateCode = onRegenerateCode,
                    onJoinDifferentHousehold = onJoinDifferentHousehold,
                    onRemovePartner = onRemovePartner,
                    onLeaveHousehold = onLeaveHousehold,
                    onShowMessage = onShowMessage
                )
            }

            // 1. Partner Profiles Card
            item(key = "profiles") {
                SettingsSectionCard(
                    title = "Partner Profiles",
                    icon = Icons.Rounded.People,
                    iconTint = duelColors.partnerA
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = partnerAInput,
                            onValueChange = { partnerAInput = it },
                            label = { Text("Partner 1") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(duelColors.partnerA)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("partner_a_name_input")
                        )
                        OutlinedTextField(
                            value = partnerBInput,
                            onValueChange = { partnerBInput = it },
                            label = { Text("Partner 2") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(duelColors.partnerB)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("partner_b_name_input")
                        )
                    }
                    val namesDirty = partnerAInput.trim() != settings.partnerAName ||
                        partnerBInput.trim() != settings.partnerBName
                    if (namesDirty) {
                        Button(
                            onClick = { onSaveNames(partnerAInput, partnerBInput) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_names_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Partner Names")
                        }
                    }
                }
            }

            // 2. Weekly Winner Reward Card
            item(key = "reward") {
                SettingsSectionCard(
                    title = "Weekly Winner Reward",
                    icon = Icons.Rounded.CardGiftcard,
                    iconTint = duelColors.victoryGold
                ) {
                    OutlinedTextField(
                        value = rewardInput,
                        onValueChange = { rewardInput = it },
                        placeholder = { Text("e.g. Winner picks Friday takeaway") },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekly_reward_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        REWARD_IDEAS.forEach { idea ->
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable {
                                        rewardInput = idea
                                        onSaveReward(idea)
                                    }
                            ) {
                                Text(
                                    text = idea,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (rewardInput.trim() != settings.weeklyReward) {
                        Button(
                            onClick = { onSaveReward(rewardInput) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_reward_button")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Reward")
                        }
                    }
                }
            }

            // 3. Weekly Reset Schedule Card
            item(key = "reset_schedule") {
                SettingsSectionCard(
                    title = "Weekly Reset Schedule",
                    icon = Icons.Rounded.Schedule,
                    iconTint = duelColors.partnerB
                ) {
                    Text(
                        text = "Choose when scores automatically reset to 0–0 and crown the winner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeekScheduleHelper.orderedDays.forEach { (dayInt, dayName) ->
                            val selected = settings.resetDayOfWeek == dayInt
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) duelColors.partnerB
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        onUpdateResetSchedule(dayInt, settings.resetHour, settings.resetMinute)
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayName.take(3),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showTimePicker = true }
                            .testTag("reset_time_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reset time (${WeekScheduleHelper.dayName(settings.resetDayOfWeek)})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = WeekScheduleHelper.formatTime12Hour(settings.resetHour, settings.resetMinute),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = duelColors.partnerB
                            )
                        }
                    }

                    Text(
                        text = "Next reset: ${WeekScheduleHelper.formatCountdown(uiState.nextResetMillis, System.currentTimeMillis())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. Appearance Theme Toggle
            item(key = "appearance") {
                SettingsSectionCard(
                    title = "Appearance",
                    icon = Icons.Rounded.SettingsBrightness,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    val currentTheme = ThemeMode.fromKey(settings.themeMode)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = currentTheme == mode
                            val icon = when (mode) {
                                ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                ThemeMode.DARK -> Icons.Rounded.DarkMode
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("theme_${mode.key.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Crown Winner / End Week Action Card
            item(key = "end_week_card") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = duelColors.victoryGoldContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.5.dp,
                            color = duelColors.victoryGold.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = duelColors.victoryGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Wrap Up Current Week",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = duelColors.onVictoryGoldContainer
                            )
                        }
                        Text(
                            text = "Current score: ${settings.partnerAName} ${snapshot.partnerAScore} – ${snapshot.partnerBScore} ${settings.partnerBName}. Ending the week launches the celebration screen, archives Week ${settings.currentWeekNumber} into History, and starts fresh at 0–0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = duelColors.onVictoryGoldContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = { showConfirmEndWeek = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = duelColors.victoryGold,
                                contentColor = Color(0xFF2B1C00)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("end_week_crown_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.end_week_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                }
            }

            // 6. Cloud Account & Sign Out Card
            item(key = "cloud_account") {
                SettingsSectionCard(
                    title = "Cloud Sync Account",
                    icon = Icons.Rounded.CloudDone,
                    iconTint = duelColors.partnerB
                ) {
                    Text(
                        text = accountEmail?.let { "Signed in as $it" }
                            ?: "Signed in with Google — chores and weekly history sync securely to Cloud Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign out")
                    }
                }
            }

            item(key = "settings_bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.resetHour,
            initialMinute = settings.resetMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Set weekly reset time") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateResetSchedule(
                            settings.resetDayOfWeek,
                            pickerState.hour,
                            pickerState.minute
                        )
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    if (showConfirmEndWeek) {
        AlertDialog(
            onDismissRequest = { showConfirmEndWeek = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = duelColors.victoryGold
                )
            },
            title = { Text("End Week ${settings.currentWeekNumber} now?") },
            text = {
                Text(
                    if (snapshot.choreCount == 0) {
                        "No chores have been logged yet this week. Log at least one chore first to crown a weekly winner!"
                    } else {
                        "Finalize ${settings.partnerAName} (${snapshot.partnerAScore} pts) vs ${settings.partnerBName} (${snapshot.partnerBScore} pts), launch the winner celebration with confetti, archive this week to History, and reset to 0–0."
                    }
                )
            },
            confirmButton = {
                if (snapshot.choreCount > 0) {
                    Button(
                        onClick = {
                            showConfirmEndWeek = false
                            onEndWeekAndCrown()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = duelColors.victoryGold,
                            contentColor = Color(0xFF2B1C00)
                        ),
                        modifier = Modifier.testTag("confirm_end_week_button")
                    ) {
                        Text("Crown Winner!")
                    }
                } else {
                    Button(onClick = { showConfirmEndWeek = false }) {
                        Text("Got it")
                    }
                }
            },
            dismissButton = {
                if (snapshot.choreCount > 0) {
                    OutlinedButton(onClick = { showConfirmEndWeek = false }) {
                        Text(stringResource(R.string.cancel_action))
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    content: @Composable () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            content()
        }
    }
}
