package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CycleCalculator
import com.example.data.model.CycleDateUtil
import com.example.data.model.MoodType
import com.example.data.model.PeriodFlow
import com.example.data.model.SymptomType
import com.example.data.model.UserRole
import com.example.ui.viewmodel.CycleDashboardData
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    data: CycleDashboardData,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    onOpenLogSheet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }

    val isOwner = data.activeRole == UserRole.OWNER
    val activeProfile = if (isOwner) data.ownerCycle else data.partnerCycle
    val todayKey = remember { CycleDateUtil.todayKey() }

    val showPredictions = activeProfile != null && (isOwner || activeProfile.sharePredictions)
    val predictedPeriodDays = remember(activeProfile, showPredictions) {
        if (activeProfile != null && showPredictions) CycleCalculator.predictedPeriodDates(activeProfile) else emptySet()
    }
    val fertileDays = remember(activeProfile, showPredictions) {
        if (activeProfile != null && showPredictions) CycleCalculator.fertileWindowDates(activeProfile) else emptySet()
    }

    val ownerLogsByDate = remember(data.ownerLogs) { data.ownerLogs.associateBy { it.dateKey } }
    val sharedLogsByDate = remember(data.partnerSharedLogs) { data.partnerSharedLogs.associateBy { it.dateKey } }

    val cells = remember(displayYear, displayMonth) {
        CycleDateUtil.monthDaysGrid(displayYear, displayMonth)
    }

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
                    text = "Cycle Calendar",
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (displayMonth == 0) {
                                        displayMonth = 11
                                        displayYear -= 1
                                    } else {
                                        displayMonth -= 1
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous month"
                                )
                            }
                            Text(
                                text = CycleDateUtil.formatMonthYear(displayYear, displayMonth),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = {
                                    if (displayMonth == 11) {
                                        displayMonth = 0
                                        displayYear += 1
                                    } else {
                                        displayMonth += 1
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next month"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("S", "M", "T", "W", "T", "F", "S").forEach { dayLabel ->
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_grid")
                        ) {
                            cells.chunked(7).forEach { week ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    week.forEach { dateKey ->
                                        if (dateKey == null) {
                                            Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                                        } else {
                                            val isSelected = dateKey == selectedDateKey
                                            val isToday = dateKey == todayKey
                                            val ownerLog = if (isOwner) ownerLogsByDate[dateKey] else null
                                            val sharedLog = if (!isOwner) sharedLogsByDate[dateKey] else null

                                            val hasLoggedFlow = if (isOwner) {
                                                ownerLog != null && PeriodFlow.fromRaw(ownerLog.periodFlow) != PeriodFlow.NONE
                                            } else {
                                                sharedLog != null && activeProfile?.sharePredictions == true &&
                                                    sharedLog.periodFlow != "HIDDEN" &&
                                                    PeriodFlow.fromRaw(sharedLog.periodFlow) != PeriodFlow.NONE
                                            }

                                            val hasSymptomOrMood = if (isOwner) {
                                                ownerLog != null && (ownerLog.symptoms.isNotEmpty() || MoodType.fromRaw(ownerLog.mood) != MoodType.NONE)
                                            } else {
                                                sharedLog != null && (sharedLog.symptoms.isNotEmpty() || (sharedLog.mood != "HIDDEN" && MoodType.fromRaw(sharedLog.mood) != MoodType.NONE))
                                            }

                                            val isPredictedPeriod = dateKey in predictedPeriodDays
                                            val isFertile = dateKey in fertileDays

                                            val bgColor = when {
                                                hasLoggedFlow -> MaterialTheme.colorScheme.primary
                                                isPredictedPeriod -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                                isFertile -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                                                else -> Color.Transparent
                                            }
                                            val textColor = when {
                                                hasLoggedFlow -> MaterialTheme.colorScheme.onPrimary
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }

                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(CircleShape)
                                                    .background(bgColor)
                                                    .then(
                                                        if (isSelected) {
                                                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                                        } else if (isToday) {
                                                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                        } else Modifier
                                                    )
                                                    .clickable { onSelectDate(dateKey) }
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = dateKey.takeLast(2).toIntOrNull()?.toString() ?: "",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                        color = textColor
                                                    )
                                                    if (hasSymptomOrMood) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (hasLoggedFlow) MaterialTheme.colorScheme.onPrimary
                                                                    else MaterialTheme.colorScheme.tertiary
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CalendarLegendItem(color = MaterialTheme.colorScheme.primary, label = "Period Flow")
                            CalendarLegendItem(color = MaterialTheme.colorScheme.primaryContainer, label = "Predicted Period")
                            CalendarLegendItem(color = MaterialTheme.colorScheme.secondaryContainer, label = "Fertile Window")
                            CalendarLegendItem(color = MaterialTheme.colorScheme.tertiary, label = "Symptoms Logged")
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = CycleDateUtil.formatDisplay(selectedDateKey),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isOwner && data.ownerCycle != null) {
                                Button(
                                    onClick = { onOpenLogSheet(selectedDateKey) },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("calendar_log_day_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (ownerLogsByDate[selectedDateKey] == null) "Log Day" else "Edit Day")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isOwner) {
                            val log = ownerLogsByDate[selectedDateKey]
                            if (log == null) {
                                Text(
                                    text = if (data.ownerCycle == null) "Set up your cycle baseline on the Home tab first to log days."
                                    else "No entry recorded for this day yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val flow = PeriodFlow.fromRaw(log.periodFlow)
                                val mood = MoodType.fromRaw(log.mood)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (flow != PeriodFlow.NONE) AssistChip(onClick = {}, label = { Text("Flow: ${flow.label}") })
                                    if (mood != MoodType.NONE) AssistChip(onClick = {}, label = { Text("Mood: ${mood.label}") })
                                    AssistChip(onClick = {}, label = { Text("Energy ${log.energyLevel}/5") })
                                    if (log.painLevel > 0) AssistChip(onClick = {}, label = { Text("Pain ${log.painLevel}/5") })
                                    log.symptoms.mapNotNull { SymptomType.fromRaw(it) }.forEach {
                                        AssistChip(onClick = {}, label = { Text(it.label) })
                                    }
                                }
                                if (!log.privateNote.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Lock, contentDescription = "Private note", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(log.privateNote, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        } else {
                            val shared = sharedLogsByDate[selectedDateKey]
                            if (activeProfile == null) {
                                Text(
                                    text = "Connect with your partner via invite code to view shared calendar days.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (shared == null) {
                                Text(
                                    text = "No shared log for this date.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (activeProfile.sharePredictions && shared.periodFlow != "HIDDEN") {
                                        val flow = PeriodFlow.fromRaw(shared.periodFlow)
                                        if (flow != PeriodFlow.NONE) AssistChip(onClick = {}, label = { Text("Flow: ${flow.label}") })
                                    }
                                    if (activeProfile.shareMoods && shared.mood != "HIDDEN") {
                                        val mood = MoodType.fromRaw(shared.mood)
                                        if (mood != MoodType.NONE) AssistChip(onClick = {}, label = { Text("Mood: ${mood.label}") })
                                        if (shared.energyLevel > 0) AssistChip(onClick = {}, label = { Text("Energy ${shared.energyLevel}/5") })
                                    }
                                    if (activeProfile.shareSymptoms) {
                                        if (shared.painLevel > 0) AssistChip(onClick = {}, label = { Text("Pain ${shared.painLevel}/5") })
                                        shared.symptoms.mapNotNull { SymptomType.fromRaw(it) }.forEach {
                                            AssistChip(onClick = {}, label = { Text(it.label) })
                                        }
                                    }
                                }
                                if (activeProfile.shareNotes && !shared.partnerNote.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Partner note: \"${shared.partnerNote}\"",
                                        style = MaterialTheme.typography.bodySmall,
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
}

@Composable
private fun CalendarLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
