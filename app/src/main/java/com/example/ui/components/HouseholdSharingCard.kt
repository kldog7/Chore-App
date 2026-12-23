package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HouseholdRecord
import com.example.data.JoinCodeHelper
import com.example.ui.theme.LocalChoreDuelColors

@Composable
fun HouseholdSharingCard(
    household: HouseholdRecord?,
    currentUserId: String,
    onInviteByEmail: (String) -> Unit,
    onCancelInvite: () -> Unit,
    onRegenerateCode: () -> Unit,
    onJoinDifferentHousehold: (String) -> Unit,
    onRemovePartner: () -> Unit,
    onLeaveHousehold: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val duelColors = LocalChoreDuelColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var emailInput by remember { mutableStateOf("") }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showConfirmUnlink by remember { mutableStateOf(false) }

    val isOwner = household?.ownerUid == currentUserId
    val memberCount = household?.memberUids?.size ?: 1
    val isPaired = memberCount >= 2
    val formattedCode = household?.joinCode?.let { JoinCodeHelper.format(it) }.orEmpty()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = null,
                        tint = duelColors.partnerB,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.household_sharing_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                // Connection status pill
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isPaired) duelColors.partnerBContainer else duelColors.victoryGoldContainer
                ) {
                    Text(
                        text = if (isPaired) "2 Connected" else "Waiting",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isPaired) duelColors.partnerB else duelColors.onVictoryGoldContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (household == null) {
                Text(
                    text = "Syncing household details...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // Member list
                if (household.memberEmails.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        household.memberEmails.forEachIndexed { idx, email ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (idx == 0) duelColors.partnerA else duelColors.partnerB)
                                )
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (!isPaired && isOwner) {
                    Text(
                        text = "Invite your partner by their Gmail address or share this code so both phones sync live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Join Code Display Box
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "HOUSEHOLD JOIN CODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formattedCode,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.5.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onRegenerateCode,
                                    modifier = Modifier.testTag("regenerate_join_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.regenerate_code_action),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(formattedCode))
                                        onShowMessage("Copied code $formattedCode")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("copy_join_code_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.copy_code_action))
                                }
                                Button(
                                    onClick = {
                                        val shareText = "Join my ChoreDuel household! Sign in with your Gmail and enter code $formattedCode."
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share Household Code"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = duelColors.partnerB),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("share_join_code_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.share_code_action))
                                }
                            }
                        }
                    }

                    // Invite by Gmail section
                    if (household.invitedEmail.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = duelColors.partnerBContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 10.dp, bottom = 12.dp, end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            tint = duelColors.partnerB,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "In-app invite ready for:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = household.invitedEmail,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onCancelInvite,
                                        modifier = Modifier.testTag("cancel_email_invite_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Cancel invite",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "No email is sent automatically. She'll see this invite inside ChoreDuel once she signs in with that Gmail—or tap below to send her an email now.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Button(
                                    onClick = {
                                        launchInviteEmail(
                                            context = context,
                                            recipientEmail = household.invitedEmail,
                                            formattedCode = formattedCode,
                                            onFallbackMessage = onShowMessage
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = duelColors.partnerB),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                        .height(48.dp)
                                        .testTag("email_pending_invite_button")
                                ) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Send Email via Mail App", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Partner's Gmail address") },
                            placeholder = { Text("wife@gmail.com") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            leadingIcon = {
                                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_email_input")
                        )
                        Text(
                            text = "Saves an in-app invite for her Gmail (no automatic email is sent). You can open your mail app to email her right after.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onInviteByEmail(emailInput)
                                emailInput = ""
                            },
                            enabled = emailInput.contains("@") && emailInput.contains("."),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = duelColors.partnerA),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("send_email_invite_button")
                        ) {
                            Text("Save Gmail Invite", fontWeight = FontWeight.Bold)
                        }
                    }

                    TextButton(
                        onClick = { showJoinDialog = true },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("join_existing_household_link")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Have a partner's code? Join instead")
                    }
                } else if (isPaired) {
                    Text(
                        text = "Both Google accounts are synced live to this ChoreDuel scoreboard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showConfirmUnlink = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (isOwner) "remove_partner_button" else "leave_household_button")
                    ) {
                        Text(
                            text = if (isOwner) {
                                stringResource(R.string.remove_partner_action)
                            } else {
                                stringResource(R.string.leave_household_action)
                            },
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showJoinDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join Partner's Household") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the 8-character code shown on your partner's phone. Your active board will switch to theirs.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            codeInput = JoinCodeHelper.format(JoinCodeHelper.normalize(raw).take(8))
                        },
                        label = { Text("Household Code") },
                        placeholder = { Text("XXXX-XXXX") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showJoinDialog = false
                        onJoinDifferentHousehold(codeInput)
                    },
                    enabled = JoinCodeHelper.isValid(codeInput)
                ) {
                    Text(stringResource(R.string.join_household_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    if (showConfirmUnlink) {
        AlertDialog(
            onDismissRequest = { showConfirmUnlink = false },
            title = {
                Text(if (isOwner) "Remove partner?" else "Leave household?")
            },
            text = {
                Text(
                    if (isOwner) {
                        "Your partner will lose access to this shared scoreboard until invited again. Your chores and history stay intact."
                    } else {
                        "You'll return to household setup and can rejoin later with an invite or join code."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmUnlink = false
                        if (isOwner) onRemovePartner() else onLeaveHousehold()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = if (isOwner) "Remove" else "Leave",
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmUnlink = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }
}

private fun launchInviteEmail(
    context: Context,
    recipientEmail: String,
    formattedCode: String,
    onFallbackMessage: (String) -> Unit
) {
    val subject = "Join my ChoreDuel household"
    val body = buildString {
        appendLine("Hi! I added $recipientEmail to my ChoreDuel household.")
        appendLine()
        appendLine("Sign in to ChoreDuel with that Gmail account and tap \"Accept & Join Household\" — or enter our join code:")
        appendLine()
        appendLine(formattedCode)
    }
    val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(Intent.createChooser(mailIntent, "Send invite email"))
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(fallback, "Share invite"))
        } catch (_: ActivityNotFoundException) {
            onFallbackMessage("No email app found. Copy or share code $formattedCode instead.")
        }
    }
}

