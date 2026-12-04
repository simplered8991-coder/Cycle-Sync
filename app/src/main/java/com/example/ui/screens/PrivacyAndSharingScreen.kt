package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CycleDateUtil
import com.example.data.model.CycleProfile
import com.example.data.model.UserRole
import com.example.ui.viewmodel.CycleDashboardData
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PrivacyAndSharingScreen(
    data: CycleDashboardData,
    userEmail: String?,
    isBusy: Boolean,
    onSwitchRole: (UserRole) -> Unit,
    onGenerateInvite: (CycleProfile) -> Unit,
    onRevokePartner: (CycleProfile) -> Unit,
    onClaimInvite: (String) -> Unit,
    onUpdatePrivacy: (
        profile: CycleProfile,
        sharePredictions: Boolean,
        shareSymptoms: Boolean,
        shareMoods: Boolean,
        shareNotes: Boolean
    ) -> Unit,
    onSaveBaseline: (ownerName: String, cycleLength: Int, periodLength: Int, lastPeriodStart: String) -> Unit,
    onNotifyCopied: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val ownerCycle = data.ownerCycle
    val partnerCycle = data.partnerCycle

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            item {
                Text(
                    text = "Sharing & Privacy",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_partner_sync),
                            contentDescription = "Consent-first partner sharing",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Workspace Role",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = data.activeRole == UserRole.OWNER,
                                onClick = { onSwitchRole(UserRole.OWNER) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.testTag("role_owner_button")
                            ) {
                                Text("My Cycle")
                            }
                            SegmentedButton(
                                selected = data.activeRole == UserRole.PARTNER,
                                onClick = { onSwitchRole(UserRole.PARTNER) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.testTag("role_partner_button")
                            ) {
                                Text("Partner View")
                            }
                        }
                    }
                }
            }

            if (data.activeRole == UserRole.OWNER) {
                item {
                    OwnerPartnerLinkCard(
                        ownerCycle = ownerCycle,
                        isBusy = isBusy,
                        onGenerateInvite = onGenerateInvite,
                        onRevokePartner = onRevokePartner,
                        onCopyCode = { code ->
                            clipboardManager.setText(AnnotatedString(code))
                            onNotifyCopied()
                        }
                    )
                }

                if (ownerCycle != null) {
                    item {
                        GranularPrivacyCard(
                            ownerCycle = ownerCycle,
                            isBusy = isBusy,
                            onUpdatePrivacy = onUpdatePrivacy
                        )
                    }

                    item {
                        CycleBaselineEditorCard(
                            ownerCycle = ownerCycle,
                            isBusy = isBusy,
                            onSaveBaseline = onSaveBaseline
                        )
                    }
                }
            } else {
                item {
                    PartnerConnectionCard(
                        partnerCycle = partnerCycle,
                        isBusy = isBusy,
                        onClaimInvite = onClaimInvite
                    )
                }
            }

            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Account & Data Isolation",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (!userEmail.isNullOrBlank()) "Signed in as $userEmail" else "Authenticated with Google",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Private journal entries are stored in an owner-only collection enforced by zero-trust Firestore security rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerPartnerLinkCard(
    ownerCycle: CycleProfile?,
    isBusy: Boolean,
    onGenerateInvite: (CycleProfile) -> Unit,
    onRevokePartner: (CycleProfile) -> Unit,
    onCopyCode: (String) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Partner Sharing Connection", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (ownerCycle == null) {
                Text(
                    text = "Set up your cycle baseline on the Home tab first before inviting your partner.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!ownerCycle.partnerUid.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Connected with ${ownerCycle.partnerName ?: "Partner"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "He can view only the categories you allow below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onRevokePartner(ownerCycle) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("revoke_partner_button")
                ) {
                    Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Revoke Partner Access Immediately")
                }
            } else {
                Text(
                    text = "Generate a single-use 8-character invite code so your husband can connect from his device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!ownerCycle.activeInviteCode.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Active Invite Code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = ownerCycle.activeInviteCode,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("active_invite_code_text")
                                )
                            }
                            IconButton(onClick = { onCopyCode(ownerCycle.activeInviteCode) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy invite code",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onGenerateInvite(ownerCycle) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("generate_invite_button")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (ownerCycle.activeInviteCode == null) "Create Invite Code" else "Rotate Invite Code")
                }
            }
        }
    }
}

@Composable
private fun GranularPrivacyCard(
    ownerCycle: CycleProfile,
    isBusy: Boolean,
    onUpdatePrivacy: (
        profile: CycleProfile,
        sharePredictions: Boolean,
        shareSymptoms: Boolean,
        shareMoods: Boolean,
        shareNotes: Boolean
    ) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("What Your Partner Can See", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Private journal notes are never shared. Toggle any category below at any time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            PrivacyToggleRow(
                title = "Cycle Phase & Period Forecasts",
                subtitle = "Current cycle day, phase, and next period countdown",
                checked = ownerCycle.sharePredictions,
                enabled = !isBusy,
                tag = "toggle_share_predictions",
                onCheckedChange = {
                    onUpdatePrivacy(ownerCycle, it, ownerCycle.shareSymptoms, ownerCycle.shareMoods, ownerCycle.shareNotes)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            PrivacyToggleRow(
                title = "Physical Symptoms & Pain",
                subtitle = "Cramps, fatigue, headaches, and pain intensity",
                checked = ownerCycle.shareSymptoms,
                enabled = !isBusy,
                tag = "toggle_share_symptoms",
                onCheckedChange = {
                    onUpdatePrivacy(ownerCycle, ownerCycle.sharePredictions, it, ownerCycle.shareMoods, ownerCycle.shareNotes)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            PrivacyToggleRow(
                title = "Mood & Energy Level",
                subtitle = "Daily mood tag and 1–5 energy meter",
                checked = ownerCycle.shareMoods,
                enabled = !isBusy,
                tag = "toggle_share_moods",
                onCheckedChange = {
                    onUpdatePrivacy(ownerCycle, ownerCycle.sharePredictions, ownerCycle.shareSymptoms, it, ownerCycle.shareNotes)
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            PrivacyToggleRow(
                title = "Partner Notes",
                subtitle = "Optional support notes written specifically for your husband",
                checked = ownerCycle.shareNotes,
                enabled = !isBusy,
                tag = "toggle_share_notes",
                onCheckedChange = {
                    onUpdatePrivacy(ownerCycle, ownerCycle.sharePredictions, ownerCycle.shareSymptoms, ownerCycle.shareMoods, it)
                }
            )
        }
    }
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun CycleBaselineEditorCard(
    ownerCycle: CycleProfile,
    isBusy: Boolean,
    onSaveBaseline: (ownerName: String, cycleLength: Int, periodLength: Int, lastPeriodStart: String) -> Unit
) {
    var name by remember(ownerCycle.ownerName) { mutableStateOf(ownerCycle.ownerName) }
    var cycleLen by remember(ownerCycle.averageCycleLength) { mutableFloatStateOf(ownerCycle.averageCycleLength.toFloat()) }
    var periodLen by remember(ownerCycle.averagePeriodLength) { mutableFloatStateOf(ownerCycle.averagePeriodLength.toFloat()) }
    var lastStart by remember(ownerCycle.lastPeriodStart) { mutableStateOf(ownerCycle.lastPeriodStart) }
    val validDate = CycleDateUtil.parseKey(lastStart) != null

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Cycle Baseline", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 80) name = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = lastStart,
                onValueChange = { if (it.length <= 10) lastStart = it },
                label = { Text("Last Period Start (YYYY-MM-DD)") },
                isError = !validDate,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Cycle Length", style = MaterialTheme.typography.titleSmall)
                Text("${cycleLen.roundToInt()} days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = cycleLen, onValueChange = { cycleLen = it }, valueRange = 20f..45f)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Period Length", style = MaterialTheme.typography.titleSmall)
                Text("${periodLen.roundToInt()} days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = periodLen, onValueChange = { periodLen = it }, valueRange = 2f..10f)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onSaveBaseline(name, cycleLen.roundToInt(), periodLen.roundToInt(), lastStart) },
                enabled = !isBusy && validDate && name.isNotBlank(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Update Cycle Baseline")
            }
        }
    }
}

@Composable
private fun PartnerConnectionCard(
    partnerCycle: CycleProfile?,
    isBusy: Boolean,
    onClaimInvite: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Partner Connection", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            if (partnerCycle != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Connected to ${partnerCycle.ownerName}'s Cycle",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Your access is controlled by her privacy settings and can be paused or revoked by her at any time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            } else {
                Text(
                    text = "Enter the 8-character invite code generated on your wife's device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 12) code = it.uppercase(Locale.US) },
                    label = { Text("Invite Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onClaimInvite(code) },
                    enabled = !isBusy && code.trim().length >= 6,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Connect with Partner")
                }
            }
        }
    }
}
