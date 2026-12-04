package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

object CycleDateUtil {
    private val keyFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    private val displayFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d, yyyy", Locale.US)

    private val shortDisplayFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d", Locale.US)

    private val monthYearFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMMM yyyy", Locale.US)

    fun todayKey(): String = keyFormat.format(Calendar.getInstance().time)

    fun parseKey(dateKey: String): Calendar? {
        if (dateKey.length != 10) return null
        return try {
            val date = keyFormat.parse(dateKey) ?: return null
            Calendar.getInstance().apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun formatCalendar(cal: Calendar): String = keyFormat.format(cal.time)

    fun addDays(dateKey: String, days: Int): String {
        val cal = parseKey(dateKey) ?: return dateKey
        cal.add(Calendar.DAY_OF_YEAR, days)
        return formatCalendar(cal)
    }

    fun daysBetween(startKey: String, endKey: String): Int {
        val start = parseKey(startKey) ?: return 0
        val end = parseKey(endKey) ?: return 0
        val diffMillis = end.timeInMillis - start.timeInMillis
        return (diffMillis / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun formatDisplay(dateKey: String): String {
        val cal = parseKey(dateKey) ?: return dateKey
        return displayFormat.format(cal.time)
    }

    fun formatShortDisplay(dateKey: String): String {
        val cal = parseKey(dateKey) ?: return dateKey
        return shortDisplayFormat.format(cal.time)
    }

    fun formatMonthYear(year: Int, monthZeroIndexed: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthYearFormat.format(cal.time)
    }

    fun monthDaysGrid(year: Int, monthZeroIndexed: Int): List<String?> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sun
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<String?>()
        repeat(firstDayOfWeek) { cells.add(null) }
        for (day in 1..maxDay) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            cells.add(formatCalendar(cal))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}

object CycleCalculator {

    fun computeInsights(
        profile: CycleProfile,
        logs: List<DailyLog>,
        todayKey: String = CycleDateUtil.todayKey()
    ): CycleInsights {
        val cycleLen = profile.averageCycleLength.toInt().coerceIn(20, 45)
        val periodLen = profile.averagePeriodLength.toInt().coerceIn(2, 10)
        val effectiveStart = resolveLatestPeriodStart(profile.lastPeriodStart, logs, todayKey)

        val rawDiff = CycleDateUtil.daysBetween(effectiveStart, todayKey)
        val dayInCycle = if (rawDiff >= 0) {
            (rawDiff % cycleLen) + 1
        } else {
            1
        }

        val currentCycleStart = if (rawDiff >= 0) {
            val completedCycles = rawDiff / cycleLen
            CycleDateUtil.addDays(effectiveStart, completedCycles * cycleLen)
        } else {
            effectiveStart
        }

        val nextPeriodStart = CycleDateUtil.addDays(currentCycleStart, cycleLen)
        val daysUntilNextPeriod = max(0, CycleDateUtil.daysBetween(todayKey, nextPeriodStart))

        val ovulationDay = max(periodLen + 2, cycleLen - 14)
        val ovulationDateKey = CycleDateUtil.addDays(currentCycleStart, ovulationDay - 1)
        val fertileStartKey = CycleDateUtil.addDays(ovulationDateKey, -4)
        val fertileEndKey = CycleDateUtil.addDays(ovulationDateKey, 1)

        val todayLog = logs.firstOrNull { it.dateKey == todayKey }
        val loggedFlowToday = todayLog != null &&
            PeriodFlow.fromRaw(todayLog.periodFlow) != PeriodFlow.NONE

        val isOnPeriod = loggedFlowToday || dayInCycle <= periodLen
        val isInFertileWindow = dayInCycle in max(1, ovulationDay - 4)..min(cycleLen, ovulationDay + 1)

        val currentPhase = when {
            isOnPeriod -> CyclePhase.MENSTRUAL
            dayInCycle < ovulationDay - 4 -> CyclePhase.FOLLICULAR
            dayInCycle <= ovulationDay + 1 -> CyclePhase.OVULATION
            else -> CyclePhase.LUTEAL
        }

        val symptomCounts = mutableMapOf<SymptomType, Int>()
        logs.forEach { log ->
            log.symptoms.forEach { raw ->
                SymptomType.fromRaw(raw)?.let { sym ->
                    symptomCounts[sym] = (symptomCounts[sym] ?: 0) + 1
                }
            }
        }
        val topSymptoms = symptomCounts.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key to it.value }

        val energyLogs = logs.filter { it.energyLevel in 1L..5L }
        val avgEnergy = if (energyLogs.isNotEmpty()) {
            energyLogs.map { it.energyLevel.toFloat() }.average().toFloat()
        } else null

        val painLogs = logs.filter { it.painLevel in 0L..5L }
        val avgPain = if (painLogs.isNotEmpty()) {
            painLogs.map { it.painLevel.toFloat() }.average().toFloat()
        } else null

        val tips = buildPartnerCareTips(
            phase = currentPhase,
            todayLog = todayLog,
            daysUntilNextPeriod = daysUntilNextPeriod
        )

        return CycleInsights(
            currentDayOfCycle = dayInCycle,
            cycleLength = cycleLen,
            periodLength = periodLen,
            currentPhase = currentPhase,
            daysUntilNextPeriod = daysUntilNextPeriod,
            nextPeriodStartKey = nextPeriodStart,
            ovulationDateKey = ovulationDateKey,
            fertileStartKey = fertileStartKey,
            fertileEndKey = fertileEndKey,
            isInFertileWindow = isInFertileWindow,
            isOnPeriod = isOnPeriod,
            topSymptoms = topSymptoms,
            averageEnergy = avgEnergy,
            averagePain = avgPain,
            totalLoggedDays = logs.size,
            partnerTips = tips
        )
    }

    fun computeSharedInsights(
        profile: CycleProfile,
        sharedLogs: List<SharedDailyLog>,
        todayKey: String = CycleDateUtil.todayKey()
    ): CycleInsights {
        val mappedLogs = sharedLogs.map { shared ->
            DailyLog(
                id = shared.id,
                ownerUid = shared.ownerUid,
                dateKey = shared.dateKey,
                periodFlow = if (shared.periodFlow == "HIDDEN") PeriodFlow.NONE.name else shared.periodFlow,
                symptoms = if (profile.shareSymptoms) shared.symptoms else emptyList(),
                mood = if (shared.mood == "HIDDEN") MoodType.NONE.name else shared.mood,
                energyLevel = if (shared.energyLevel in 1L..5L) shared.energyLevel else 0L,
                painLevel = shared.painLevel,
                privateNote = null,
                partnerNote = if (profile.shareNotes) shared.partnerNote else null,
                createdAt = shared.createdAt,
                updatedAt = shared.updatedAt
            )
        }
        return computeInsights(profile, mappedLogs, todayKey)
    }

    private fun resolveLatestPeriodStart(
        configuredStart: String,
        logs: List<DailyLog>,
        todayKey: String
    ): String {
        val flowDates = logs
            .filter {
                val flow = PeriodFlow.fromRaw(it.periodFlow)
                flow == PeriodFlow.LIGHT || flow == PeriodFlow.MEDIUM || flow == PeriodFlow.HEAVY
            }
            .map { it.dateKey }
            .filter { it <= todayKey }
            .sorted()

        if (flowDates.isEmpty()) {
            return if (configuredStart.length == 10) configuredStart else todayKey
        }

        // Find start dates of distinct bleeding clusters (> 7 days apart)
        val clusterStarts = mutableListOf<String>()
        for (date in flowDates) {
            if (clusterStarts.isEmpty()) {
                clusterStarts.add(date)
            } else {
                val prev = clusterStarts.last()
                if (CycleDateUtil.daysBetween(prev, date) > 10) {
                    clusterStarts.add(date)
                }
            }
        }
        val latestCluster = clusterStarts.lastOrNull() ?: configuredStart
        return if (configuredStart.length == 10 && configuredStart > latestCluster && configuredStart <= todayKey) {
            configuredStart
        } else {
            latestCluster
        }
    }

    fun predictedPeriodDates(profile: CycleProfile, cyclesAhead: Int = 2): Set<String> {
        val cycleLen = profile.averageCycleLength.toInt().coerceIn(20, 45)
        val periodLen = profile.averagePeriodLength.toInt().coerceIn(2, 10)
        val baseStart = if (profile.lastPeriodStart.length == 10) profile.lastPeriodStart else CycleDateUtil.todayKey()
        val result = mutableSetOf<String>()
        for (cycleIdx in 1..cyclesAhead) {
            val start = CycleDateUtil.addDays(baseStart, cycleIdx * cycleLen)
            for (d in 0 until periodLen) {
                result.add(CycleDateUtil.addDays(start, d))
            }
        }
        return result
    }

    fun fertileWindowDates(profile: CycleProfile, cyclesAhead: Int = 2): Set<String> {
        val cycleLen = profile.averageCycleLength.toInt().coerceIn(20, 45)
        val periodLen = profile.averagePeriodLength.toInt().coerceIn(2, 10)
        val ovulationDay = max(periodLen + 2, cycleLen - 14)
        val baseStart = if (profile.lastPeriodStart.length == 10) profile.lastPeriodStart else CycleDateUtil.todayKey()
        val result = mutableSetOf<String>()
        for (cycleIdx in 0..cyclesAhead) {
            val cycleStart = CycleDateUtil.addDays(baseStart, cycleIdx * cycleLen)
            val ovulationDate = CycleDateUtil.addDays(cycleStart, ovulationDay - 1)
            for (offset in -4..1) {
                result.add(CycleDateUtil.addDays(ovulationDate, offset))
            }
        }
        return result
    }

    private fun buildPartnerCareTips(
        phase: CyclePhase,
        todayLog: DailyLog?,
        daysUntilNextPeriod: Int
    ): List<PartnerCareTip> {
        val tips = mutableListOf<PartnerCareTip>()
        val symptoms = todayLog?.symptoms?.mapNotNull { SymptomType.fromRaw(it) } ?: emptyList()
        val mood = MoodType.fromRaw(todayLog?.mood)
        val pain = todayLog?.painLevel ?: 0L

        if (SymptomType.CRAMPS in symptoms || SymptomType.BACKACHE in symptoms || pain >= 3L) {
            tips.add(
                PartnerCareTip(
                    title = "Offer warmth & physical relief",
                    detail = "A warm heating pad, herbal tea, and taking over evening chores can noticeably ease physical tension today.",
                    category = "Comfort"
                )
            )
        }
        if (SymptomType.FATIGUE in symptoms || SymptomType.INSOMNIA in symptoms || (todayLog?.energyLevel in 1L..2L)) {
            tips.add(
                PartnerCareTip(
                    title = "Protect her rest window",
                    detail = "Energy is running low today. Keeping evening plans quiet and helping wrap up bedtime tasks early helps recovery.",
                    category = "Rest"
                )
            )
        }
        if (mood == MoodType.SENSITIVE || mood == MoodType.ANXIOUS || mood == MoodType.IRRITABLE) {
            tips.add(
                PartnerCareTip(
                    title = "Lead with calm reassurance",
                    detail = "Today feels emotionally tender. Listen without trying to immediately fix things and check in with gentle affection.",
                    category = "Connection"
                )
            )
        }

        when (phase) {
            CyclePhase.MENSTRUAL -> {
                tips.add(
                    PartnerCareTip(
                        title = "Menstrual care essentials",
                        detail = "Iron-rich warm meals, extra hydration, and cozy downtime support comfort during bleeding days.",
                        category = "Phase Care"
                    )
                )
            }
            CyclePhase.FOLLICULAR -> {
                tips.add(
                    PartnerCareTip(
                        title = "Great week for shared plans",
                        detail = "Estrogen and energy typically climb in the follicular phase—a great window for active walks, dates, or projects together.",
                        category = "Phase Care"
                    )
                )
            }
            CyclePhase.OVULATION -> {
                tips.add(
                    PartnerCareTip(
                        title = "Peak vitality & closeness",
                        detail = "Communication and energy often peak near ovulation. Make space for quality time and meaningful conversation.",
                        category = "Phase Care"
                    )
                )
            }
            CyclePhase.LUTEAL -> {
                val prepNote = if (daysUntilNextPeriod <= 4) {
                    "Her next period is estimated in $daysUntilNextPeriod days. Stock favorite snacks and keep stress low."
                } else {
                    "Progesterone rises in the luteal phase, which can bring fatigue or sensitivity. Extra patience goes a long way."
                }
                tips.add(
                    PartnerCareTip(
                        title = "Luteal phase support",
                        detail = prepNote,
                        category = "Phase Care"
                    )
                )
            }
        }
        return tips.distinctBy { it.title }.take(3)
    }
}
