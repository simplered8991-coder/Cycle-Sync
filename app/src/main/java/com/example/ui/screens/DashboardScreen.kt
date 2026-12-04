package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CycleDateUtil
import com.example.data.model.CycleInsights
import com.example.data.model.CycleProfile
import com.example.data.model.DailyLog
import com.example.data.model.MoodType
import com.example.data.model.PartnerCareTip
import com.example.data.model.PeriodFlow
import com.example.data.model.SharedDailyLog
import com.example.data.model.SymptomType
import com.example.data.model.UserRole
import com.example.ui.components.CycleRingHeroCard
import com.example.ui.viewmodel.CycleDashboardData
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    data: CycleDashboardData,
    displayName: String,
    isBusy: Boolean,
    onOpenLogSheet: (String) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSaveBaseline: (ownerName: String, cycleLength: Int, periodLength: Int, lastPeriodStart: String) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onClaimInviteCode: (String) -> Unit,
    onNavigateToSharing: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (data.activeRole == UserRole.OWNER) {
            OwnerDashboardContent(
                data = data,
                displayName = displayName,
                isBusy = isBusy,
                onOpenLogSheet = onOpenLogSheet,
                onDeleteLog = onDeleteLog,
                onSaveBaseline = onSaveBaseline,
                onSwitchToPartner = { onSwitchRole(UserRole.PARTNER) },
                onNavigateToSharing = onNavigateToSharing
            )
        } else {
            PartnerDashboardContent(
                data = data,
                isBusy = isBusy,
                onClaimInviteCode = onClaimInviteCode,
                onSwitchToOwner = { onSwitchRole(UserRole.OWNER) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerDashboardContent(
    data: CycleDashboardData,
    displayName: String,
    isBusy: Boolean,
    onOpenLogSheet: (String) -> Unit,
    onDeleteLog: (String) -> Unit,
    onSaveBaseline: (ownerName: String, cycleLength: Int, periodLength: Int, lastPeriodStart: String) -> Unit,
    onSwitchToPartner: () -> Unit,
    onNavigateToSharing: () -> Unit
) {
    val cycle = data.ownerCycle
    val insights = data.ownerInsights
    val todayKey = remember { CycleDateUtil.todayKey() }
    val todayLog = data.ownerLogs.firstOrNull { it.dateKey == todayKey }

    if (cycle == null || insights == null) {
        OwnerOnboardingContent(
            defaultName = displayName,
            isBusy = isBusy,
            onSaveBaseline = onSaveBaseline,
            onSwitchToPartner = onSwitchToPartner
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hello, ${cycle.ownerName}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = CycleDateUtil.formatDisplay(todayKey),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onNavigateToSharing,
                    color = if (cycle.partnerUid != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("sharing_status_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (cycle.partnerUid != null) Icons.Rounded.People else Icons.Rounded.Lock,
                            contentDescription = "Sharing status",
                            tint = if (cycle.partnerUid != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (cycle.partnerUid != null) "Shared" else "Private",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            CycleRingHeroCard(
                insights = insights,
                headerTitle = "My Cycle Rhythm",
                subtitleBadge = if (cycle.partnerUid != null) "Partner Connected" else "Private Mode",
                showPredictions = true,
                onLogTodayClick = { onOpenLogSheet(todayKey) }
            )
        }

        item {
            TodaySummaryCard(
                todayLog = todayLog,
                todayKey = todayKey,
                onEditClick = { onOpenLogSheet(todayKey) }
            )
        }

        item {
            HealthInsightsCard(
                insights = insights,
                cycleProfile = cycle,
                isPartnerView = false
            )
        }

        if (data.ownerLogs.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Check-ins",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(data.ownerLogs.take(7), key = { it.dateKey }) { log ->
                OwnerLogHistoryRow(
                    log = log,
                    onEdit = { onOpenLogSheet(log.dateKey) },
                    onDelete = { onDeleteLog(log.dateKey) }
                )
            }
        }
    }
}

@Composable
private fun OwnerOnboardingContent(
    defaultName: String,
    isBusy: Boolean,
    onSaveBaseline: (ownerName: String, cycleLength: Int, periodLength: Int, lastPeriodStart: String) -> Unit,
    onSwitchToPartner: () -> Unit
) {
    var nameInput by remember(defaultName) { mutableStateOf(defaultName) }
    var cycleLengthSlider by remember { mutableFloatStateOf(28f) }
    var periodLengthSlider by remember { mutableFloatStateOf(5f) }
    var lastStartInput by remember { mutableStateOf(CycleDateUtil.addDays(CycleDateUtil.todayKey(), -6)) }
    val isValidDate = CycleDateUtil.parseKey(lastStartInput) != null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Welcome to CycleSync",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Set up your cycle baseline or switch to Partner View if your wife shared an invite code with you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onSwitchToPartner,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_partner_onboarding_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("I'm the Partner — Enter Invite Code")
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Set Up My Cycle Baseline",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 80) nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_name_input")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = lastStartInput,
                        onValueChange = { if (it.length <= 10) lastStartInput = it },
                        label = { Text("Last Period Start (YYYY-MM-DD)") },
                        isError = !isValidDate,
                        supportingText = {
                            if (!isValidDate) Text("Enter date as YYYY-MM-DD")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_last_period_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Average Cycle Length", style = MaterialTheme.typography.titleSmall)
                        Text("${cycleLengthSlider.roundToInt()} days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = cycleLengthSlider,
                        onValueChange = { cycleLengthSlider = it },
                        valueRange = 20f..45f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Average Period Duration", style = MaterialTheme.typography.titleSmall)
                        Text("${periodLengthSlider.roundToInt()} days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = periodLengthSlider,
                        onValueChange = { periodLengthSlider = it },
                        valueRange = 2f..10f
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSaveBaseline(
                                nameInput,
                                cycleLengthSlider.roundToInt(),
                                periodLengthSlider.roundToInt(),
                                lastStartInput
                            )
                        },
                        enabled = !isBusy && isValidDate && nameInput.isNotBlank(),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_baseline_button")
                    ) {
                        Text(if (isBusy) "Creating Profile..." else "Start Tracking Privately")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerDashboardContent(
    data: CycleDashboardData,
    isBusy: Boolean,
    onClaimInviteCode: (String) -> Unit,
    onSwitchToOwner: () -> Unit
) {
    val linkedCycle = data.partnerCycle
    val partnerInsights = data.partnerInsights
    val todayKey = remember { CycleDateUtil.todayKey() }
    var codeInput by remember { mutableStateOf("") }

    if (linkedCycle == null || partnerInsights == null) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_partner_sync),
                            contentDescription = "Partner connection illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Partner Support View",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Enter the 8-character invite code from your wife's Sharing & Privacy tab to view shared cycle insights and care tips.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = {
                                if (it.length <= 12) codeInput = it.uppercase(Locale.US)
                            },
                            label = { Text("Invite Code (e.g. ROSE7429)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_code_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onClaimInviteCode(codeInput) },
                            enabled = !isBusy && codeInput.trim().length >= 6,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("join_partner_button")
                        ) {
                            Text(if (isBusy) "Connecting..." else "Connect with Partner")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onSwitchToOwner,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Switch back to My Cycle mode")
                        }
                    }
                }
            }
        }
        return
    }

    val todayShared = data.partnerSharedLogs.firstOrNull { it.dateKey == todayKey }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${linkedCycle.ownerName}'s Cycle",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Partner Support View • ${CycleDateUtil.formatDisplay(todayKey)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Consent verified",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shared",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        item {
            CycleRingHeroCard(
                insights = partnerInsights,
                headerTitle = "${linkedCycle.ownerName}'s Current Phase",
                subtitleBadge = "Read-Only",
                showPredictions = linkedCycle.sharePredictions,
                onLogTodayClick = null
            )
        }

        item {
            PartnerCareInsightsCard(
                ownerName = linkedCycle.ownerName,
                tips = partnerInsights.partnerTips,
                sharedNote = if (linkedCycle.shareNotes) todayShared?.partnerNote else null
            )
        }

        item {
            PartnerTodaySharedCard(
                cycle = linkedCycle,
                todayShared = todayShared
            )
        }

        item {
            HealthInsightsCard(
                insights = partnerInsights,
                cycleProfile = linkedCycle,
                isPartnerView = true
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodaySummaryCard(
    todayLog: DailyLog?,
    todayKey: String,
    onEditClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Check-in",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onEditClick) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (todayLog == null) "Add" else "Edit")
                }
            }
            if (todayLog == null) {
                Text(
                    text = "No flow or symptoms logged yet for ${CycleDateUtil.formatShortDisplay(todayKey)}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val flow = PeriodFlow.fromRaw(todayLog.periodFlow)
                val mood = MoodType.fromRaw(todayLog.mood)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (flow != PeriodFlow.NONE) {
                        AssistChip(onClick = onEditClick, label = { Text("Flow: ${flow.label}") })
                    }
                    if (mood != MoodType.NONE) {
                        AssistChip(onClick = onEditClick, label = { Text("Mood: ${mood.label}") })
                    }
                    AssistChip(onClick = onEditClick, label = { Text("Energy ${todayLog.energyLevel}/5") })
                    if (todayLog.painLevel > 0) {
                        AssistChip(onClick = onEditClick, label = { Text("Pain ${todayLog.painLevel}/5") })
                    }
                    todayLog.symptoms.mapNotNull { SymptomType.fromRaw(it) }.forEach { sym ->
                        AssistChip(onClick = onEditClick, label = { Text(sym.label) })
                    }
                }
                if (!todayLog.privateNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Private note",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = todayLog.privateNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerCareInsightsCard(
    ownerName: String,
    tips: List<PartnerCareTip>,
    sharedNote: String?
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "How You Can Support $ownerName Today",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            if (!sharedNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "\"$sharedNote\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            tips.forEachIndexed { idx, tip ->
                if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${tip.category.uppercase(Locale.US)} • ${tip.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tip.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartnerTodaySharedCard(
    cycle: CycleProfile,
    todayShared: SharedDailyLog?
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Today's Shared Update",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (todayShared == null) {
                Text(
                    text = "No shared update logged yet today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (cycle.sharePredictions && todayShared.periodFlow != "HIDDEN") {
                        val flow = PeriodFlow.fromRaw(todayShared.periodFlow)
                        if (flow != PeriodFlow.NONE) {
                            AssistChip(onClick = {}, label = { Text("Flow: ${flow.label}") })
                        }
                    }
                    if (cycle.shareMoods && todayShared.mood != "HIDDEN") {
                        val mood = MoodType.fromRaw(todayShared.mood)
                        if (mood != MoodType.NONE) {
                            AssistChip(onClick = {}, label = { Text("Mood: ${mood.label}") })
                        }
                        if (todayShared.energyLevel > 0) {
                            AssistChip(onClick = {}, label = { Text("Energy ${todayShared.energyLevel}/5") })
                        }
                    }
                    if (cycle.shareSymptoms) {
                        if (todayShared.painLevel > 0) {
                            AssistChip(onClick = {}, label = { Text("Pain ${todayShared.painLevel}/5") })
                        }
                        todayShared.symptoms.mapNotNull { SymptomType.fromRaw(it) }.forEach { sym ->
                            AssistChip(onClick = {}, label = { Text(sym.label) })
                        }
                    }
                }
                if (!cycle.shareSymptoms || !cycle.shareMoods) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Some categories are hidden by her privacy controls.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthInsightsCard(
    insights: CycleInsights,
    cycleProfile: CycleProfile,
    isPartnerView: Boolean
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPartnerView) "Shared Health Insights" else "Cycle & Symptom Insights",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsightMetricTile(
                    label = "Cycle / Period",
                    value = "${insights.cycleLength}d / ${insights.periodLength}d",
                    modifier = Modifier.weight(1f)
                )
                InsightMetricTile(
                    label = "Avg Energy",
                    value = if (!isPartnerView || cycleProfile.shareMoods) {
                        insights.averageEnergy?.let { String.format(Locale.US, "%.1f / 5", it) } ?: "—"
                    } else "Private",
                    modifier = Modifier.weight(1f)
                )
                InsightMetricTile(
                    label = "Logged Days",
                    value = "${insights.totalLoggedDays}",
                    modifier = Modifier.weight(1f)
                )
            }
            if ((!isPartnerView || cycleProfile.shareSymptoms) && insights.topSymptoms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Most Frequent Symptoms",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    insights.topSymptoms.forEach { (sym, count) ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "${sym.label} (${count}x)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun OwnerLogHistoryRow(
    log: DailyLog,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val flow = PeriodFlow.fromRaw(log.periodFlow)
    val mood = MoodType.fromRaw(log.mood)
    Card(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (flow != PeriodFlow.NONE) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (flow != PeriodFlow.NONE) Icons.Rounded.Favorite else Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (flow != PeriodFlow.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = CycleDateUtil.formatDisplay(log.dateKey),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val summary = buildList {
                    if (flow != PeriodFlow.NONE) add(flow.label)
                    if (mood != MoodType.NONE) add(mood.label)
                    if (log.symptoms.isNotEmpty()) add("${log.symptoms.size} symptom(s)")
                }.ifEmpty { listOf("Energy ${log.energyLevel}/5") }.joinToString(" • ")
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete log for ${log.dateKey}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
