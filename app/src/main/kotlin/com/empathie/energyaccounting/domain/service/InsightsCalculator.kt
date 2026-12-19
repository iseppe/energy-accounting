package com.empathie.energyaccounting.domain.service

import com.empathie.energyaccounting.domain.model.DimensionImpactSummary
import com.empathie.energyaccounting.domain.model.Direction
import com.empathie.energyaccounting.domain.model.EnergyChartPoint
import com.empathie.energyaccounting.domain.model.EnergyDimension
import com.empathie.energyaccounting.domain.model.Entry
import com.empathie.energyaccounting.domain.model.FeelingStateCatalog
import com.empathie.energyaccounting.domain.model.FeelingStateSummary
import com.empathie.energyaccounting.domain.model.PeriodInsights
import com.empathie.energyaccounting.domain.model.TimeSlot
import com.empathie.energyaccounting.domain.model.TimeSlotImpactSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Pure math behind the Insights tab.
 *
 * Each entry attributes its full energy value to its single dimension, so the dimension
 * breakdown always adds up to the period's gain and spend.
 */
object InsightsCalculator {

    fun calculate(
        startDate: LocalDate,
        endDate: LocalDate,
        entries: List<Entry>,
        allDimensions: List<EnergyDimension>,
    ): PeriodInsights {
        val inRange = entries.filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }

        val totalGain = inRange.filter { it.direction == Direction.GAIN }.sumOf { it.energyValue }
        val totalSpend = inRange.filter { it.direction == Direction.SPEND }.sumOf { it.energyValue }
        val netBalance = totalGain - totalSpend
        val activeDaysCount = inRange.map { it.date }.distinct().size
        val averageDailyNet = if (activeDaysCount == 0) 0 else netBalance / activeDaysCount

        val byDimension = allDimensions.map { dimension ->
            val spend = inRange
                .filter { it.dimension.id == dimension.id && it.direction == Direction.SPEND }
                .sumOf { it.energyValue }
            val gain = inRange
                .filter { it.dimension.id == dimension.id && it.direction == Direction.GAIN }
                .sumOf { it.energyValue }

            DimensionImpactSummary(
                dimension = dimension,
                spend = spend,
                spendSharePercent = sharePercent(spend, totalSpend),
                gain = gain,
                gainSharePercent = sharePercent(gain, totalGain),
            )
        }

        val byTimeSlot = TimeSlot.entries.map { timeSlot ->
            val slotEntries = inRange.filter { it.timeSlot == timeSlot }
            val gain = slotEntries.filter { it.direction == Direction.GAIN }.sumOf { it.energyValue }
            val spend = slotEntries.filter { it.direction == Direction.SPEND }.sumOf { it.energyValue }
            val slotNet = gain - spend
            val slotActiveDays = slotEntries.map { it.date }.distinct().size
            TimeSlotImpactSummary(
                timeSlot = timeSlot,
                totalGain = gain,
                totalSpend = spend,
                netBalance = slotNet,
                averageNetPerActiveDay = if (slotActiveDays == 0) 0 else slotNet / slotActiveDays,
            )
        }

        val chartPoints = if (startDate == endDate) {
            byTimeSlot.map { slot ->
                EnergyChartPoint(
                    label = slot.timeSlot.name,
                    timeSlot = slot.timeSlot,
                    gain = slot.totalGain,
                    spend = slot.totalSpend,
                    netBalance = slot.netBalance,
                )
            }
        } else {
            generateSequence(startDate) { date -> date.plusDays(1) }
                .takeWhile { date -> !date.isAfter(endDate) }
                .map { date ->
                    val dayEntries = inRange.filter { it.date == date }
                    val gain = dayEntries.filter { it.direction == Direction.GAIN }.sumOf { it.energyValue }
                    val spend = dayEntries.filter { it.direction == Direction.SPEND }.sumOf { it.energyValue }
                    EnergyChartPoint(
                        label = date.format(CHART_DATE_FORMATTER),
                        date = date,
                        gain = gain,
                        spend = spend,
                        netBalance = gain - spend,
                    )
                }
                .toList()
        }

        val taggedEntries = inRange.mapNotNull { entry ->
            entry.feelingState?.let { state -> state.stateId to entry }
        }
        val taggedFeelingStateCount = taggedEntries.size
        val catalogOrder = FeelingStateCatalog.states
            .mapIndexed { index, state -> state.id to index }
            .toMap()
        val byFeelingState = taggedEntries
            .groupBy({ it.first }, { it.second })
            .map { (stateId, stateEntries) ->
                FeelingStateSummary(
                    stateId = stateId,
                    entryCount = stateEntries.size,
                    sharePercent = sharePercent(stateEntries.size, taggedFeelingStateCount),
                    totalSpend = stateEntries
                        .filter { it.direction == Direction.SPEND }
                        .sumOf { it.energyValue },
                    totalGain = stateEntries
                        .filter { it.direction == Direction.GAIN }
                        .sumOf { it.energyValue },
                )
            }
            .sortedWith(
                compareByDescending<FeelingStateSummary> { it.entryCount }
                    .thenBy { catalogOrder[it.stateId] ?: Int.MAX_VALUE }
            )

        return PeriodInsights(
            startDate = startDate,
            endDate = endDate,
            activeDaysCount = activeDaysCount,
            totalGain = totalGain,
            totalSpend = totalSpend,
            netBalance = netBalance,
            averageDailyNet = averageDailyNet,
            byDimension = byDimension,
            byTimeSlot = byTimeSlot,
            chartPoints = chartPoints,
            totalEntriesCount = inRange.size,
            taggedFeelingStateCount = taggedFeelingStateCount,
            byFeelingState = byFeelingState,
        )
    }

    private fun sharePercent(part: Int, total: Int): Int =
        if (total == 0 || part == 0) 0 else (part * 100.0 / total).roundToInt()

    private val CHART_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM")
}
