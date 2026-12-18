package com.empathie.energyaccounting.domain

import com.empathie.energyaccounting.domain.model.Direction
import com.empathie.energyaccounting.domain.model.EnergyDimension
import com.empathie.energyaccounting.domain.model.Entry
import com.empathie.energyaccounting.domain.model.FeelingStateSelection
import com.empathie.energyaccounting.domain.model.SystemDimensionKey
import com.empathie.energyaccounting.domain.model.TimeSlot
import com.empathie.energyaccounting.domain.service.InsightsCalculator
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class InsightsCalculatorTest {
    private val physical = EnergyDimension(1L, "Physical", SystemDimensionKey.PHYSICAL, 0)
    private val cognitive = EnergyDimension(2L, "Cognitive", SystemDimensionKey.COGNITIVE, 1)
    private val sensory = EnergyDimension(3L, "Sensory", SystemDimensionKey.SENSORY, 2)
    private val social = EnergyDimension(4L, "Social", SystemDimensionKey.SOCIAL, 3)
    private val emotional = EnergyDimension(5L, "Emotional", SystemDimensionKey.EMOTIONAL, 4)

    private val dimensions = listOf(physical, cognitive, sensory, social, emotional)
    private val start = LocalDate.of(2026, 11, 1)
    private val end = LocalDate.of(2026, 11, 30)

    @Test
    fun `dimension breakdown attributes full energyValue to each entry dimension and computes slot averages`() {
        val entries = listOf(
            Entry(
                1L, LocalDate.of(2026, 11, 5), TimeSlot.AFTERNOON, "Team meeting",
                "Loud room", Direction.SPEND, 60, sensory, 1L
            ),
            Entry(
                2L, LocalDate.of(2026, 11, 5), TimeSlot.EVENING, "Quiet time",
                null, Direction.GAIN, 20, sensory, 2L
            ),
            Entry(
                3L, LocalDate.of(2026, 11, 6), TimeSlot.AFTERNOON, "Homework",
                null, Direction.SPEND, 40, cognitive, 3L
            ),
            Entry(
                4L, LocalDate.of(2026, 12, 1), TimeSlot.EARLY_MORNING, "Out of range",
                null, Direction.SPEND, 90, physical, 4L
            ),
        )

        val insights = InsightsCalculator.calculate(start, end, entries, dimensions)

        assertEquals(20, insights.totalGain)
        assertEquals(100, insights.totalSpend)
        assertEquals(-80, insights.netBalance)
        assertEquals(2, insights.activeDaysCount)
        assertEquals(-40, insights.averageDailyNet)

        val sensorySummary = insights.byDimension.first { it.dimension.id == sensory.id }
        assertEquals(60, sensorySummary.spend)
        assertEquals(60, sensorySummary.spendSharePercent)
        assertEquals(20, sensorySummary.gain)
        assertEquals(100, sensorySummary.gainSharePercent)

        val cognitiveSummary = insights.byDimension.first { it.dimension.id == cognitive.id }
        assertEquals(40, cognitiveSummary.spend)
        assertEquals(40, cognitiveSummary.spendSharePercent)
        assertEquals(0, cognitiveSummary.gain)
        assertEquals(0, cognitiveSummary.gainSharePercent)

        val socialSummary = insights.byDimension.first { it.dimension.id == social.id }
        assertEquals(0, socialSummary.spend)
        assertEquals(0, socialSummary.gain)

        val physicalSummary = insights.byDimension.first { it.dimension.id == physical.id }
        assertEquals(0, physicalSummary.spend)
        assertEquals(0, physicalSummary.gain)

        val afternoon = insights.byTimeSlot.first { it.timeSlot == TimeSlot.AFTERNOON }
        assertEquals(-100, afternoon.netBalance)
        assertEquals(-50, afternoon.averageNetPerActiveDay)
    }

    @Test
    fun `time slot breakdown sums back to the period totals`() {
        val entries = listOf(
            Entry(1L, LocalDate.of(2026, 11, 5), TimeSlot.EARLY_MORNING, "Routine", null, Direction.SPEND, 30, cognitive, 1L),
            Entry(2L, LocalDate.of(2026, 11, 5), TimeSlot.AFTERNOON, "Walk", null, Direction.GAIN, 40, physical, 2L),
            Entry(3L, LocalDate.of(2026, 11, 6), TimeSlot.AFTERNOON, "Meeting", null, Direction.SPEND, 50, sensory, 3L),
            Entry(4L, LocalDate.of(2026, 11, 6), TimeSlot.EVENING, "Music", null, Direction.GAIN, 10, emotional, 4L),
        )

        val insights = InsightsCalculator.calculate(start, end, entries, dimensions)

        assertEquals(TimeSlot.entries.size, insights.byTimeSlot.size)
        assertEquals(insights.totalGain, insights.byTimeSlot.sumOf { it.totalGain })
        assertEquals(insights.totalSpend, insights.byTimeSlot.sumOf { it.totalSpend })
        assertEquals(insights.netBalance, insights.byTimeSlot.sumOf { it.netBalance })

        val afternoon = insights.byTimeSlot.first { it.timeSlot == TimeSlot.AFTERNOON }
        assertEquals(40, afternoon.totalGain)
        assertEquals(50, afternoon.totalSpend)
        assertEquals(-10, afternoon.netBalance)
        assertEquals(-5, afternoon.averageNetPerActiveDay)
    }

    @Test
    fun `empty period returns zero totals and zero shares without dividing by zero`() {
        val insights = InsightsCalculator.calculate(start, end, emptyList(), dimensions)

        assertEquals(0, insights.totalGain)
        assertEquals(0, insights.totalSpend)
        assertEquals(0, insights.netBalance)
        assertEquals(0, insights.activeDaysCount)
        assertEquals(0, insights.averageDailyNet)
        assertTrue(insights.byDimension.all { it.spendSharePercent == 0 })
        assertTrue(insights.byDimension.all { it.gainSharePercent == 0 })
        assertTrue(insights.byTimeSlot.all { it.averageNetPerActiveDay == 0 })
    }

    @Test
    fun `single-day period produces 4 chronological TimeSlot chartPoints`() {
        val day = LocalDate.of(2026, 11, 13)
        val entries = listOf(
            Entry(1L, day, TimeSlot.EARLY_MORNING, "Wake up", null, Direction.SPEND, 15, cognitive, 1L),
            Entry(2L, day, TimeSlot.LATE_MORNING, "Coffee", null, Direction.GAIN, 20, sensory, 2L)
        )
        val insights = InsightsCalculator.calculate(day, day, entries, dimensions)

        assertEquals(4, insights.chartPoints.size)
        assertEquals(TimeSlot.EARLY_MORNING, insights.chartPoints[0].timeSlot)
        assertEquals(0, insights.chartPoints[0].gain)
        assertEquals(15, insights.chartPoints[0].spend)
        assertEquals(-15, insights.chartPoints[0].netBalance)
        assertEquals(TimeSlot.LATE_MORNING, insights.chartPoints[1].timeSlot)
        assertEquals(20, insights.chartPoints[1].gain)
        assertEquals(0, insights.chartPoints[1].spend)
        assertEquals(20, insights.chartPoints[1].netBalance)
    }

    @Test
    fun `feeling state summaries aggregate tagged entries by top-level state`() {
        val day = LocalDate.of(2026, 11, 5)
        val entries = listOf(
            Entry(
                1L, day, TimeSlot.EARLY_MORNING, "Overloaded depth 3", null,
                Direction.SPEND, 30, sensory, 1L,
                feelingState = FeelingStateSelection("overloaded", "fullhead", "foggy_slow"),
            ),
            Entry(
                2L, day, TimeSlot.AFTERNOON, "Overloaded depth 1", null,
                Direction.SPEND, 20, cognitive, 2L,
                feelingState = FeelingStateSelection("overloaded"),
            ),
            Entry(
                3L, day, TimeSlot.EVENING, "Regulated", null,
                Direction.GAIN, 15, physical, 3L,
                feelingState = FeelingStateSelection("regulated", "steady"),
            ),
            Entry(
                4L, day, TimeSlot.LATE_MORNING, "Untagged spend", null,
                Direction.SPEND, 10, social, 4L,
            ),
            Entry(
                5L, day, TimeSlot.LATE_MORNING, "Untagged gain", null,
                Direction.GAIN, 5, emotional, 5L,
            ),
        )

        val insights = InsightsCalculator.calculate(day, day, entries, dimensions)

        assertEquals(5, insights.totalEntriesCount)
        assertEquals(3, insights.taggedFeelingStateCount)
        assertEquals(listOf("overloaded", "regulated"), insights.byFeelingState.map { it.stateId })
        val overloaded = insights.byFeelingState[0]
        assertEquals(2, overloaded.entryCount)
        assertEquals(67, overloaded.sharePercent)
        assertEquals(50, overloaded.totalSpend)
        assertEquals(0, overloaded.totalGain)
        val regulated = insights.byFeelingState[1]
        assertEquals(1, regulated.entryCount)
        assertEquals(33, regulated.sharePercent)
        assertEquals(0, regulated.totalSpend)
        assertEquals(15, regulated.totalGain)
    }

    @Test
    fun `feeling state ties break by canonical catalog order`() {
        val day = LocalDate.of(2026, 11, 5)
        val entries = listOf(
            Entry(
                1L, day, TimeSlot.EARLY_MORNING, "Overloaded", null,
                Direction.SPEND, 10, cognitive, 1L,
                feelingState = FeelingStateSelection("overloaded"),
            ),
            Entry(
                2L, day, TimeSlot.EARLY_MORNING, "Regulated", null,
                Direction.GAIN, 10, physical, 2L,
                feelingState = FeelingStateSelection("regulated"),
            ),
        )

        val insights = InsightsCalculator.calculate(day, day, entries, dimensions)

        assertEquals(listOf("regulated", "overloaded"), insights.byFeelingState.map { it.stateId })
    }

    @Test
    fun `period with no feeling states has empty byFeelingState`() {
        val day = LocalDate.of(2026, 11, 5)
        val entries = listOf(
            Entry(1L, day, TimeSlot.EARLY_MORNING, "Plain", null, Direction.SPEND, 10, cognitive, 1L),
        )

        val insights = InsightsCalculator.calculate(day, day, entries, dimensions)

        assertEquals(1, insights.totalEntriesCount)
        assertEquals(0, insights.taggedFeelingStateCount)
        assertTrue(insights.byFeelingState.isEmpty())
    }

    @Test
    fun `multi-day period produces one chartPoint per calendar day including unlogged days`() {
        val d1 = LocalDate.of(2026, 11, 11)
        val d3 = LocalDate.of(2026, 11, 13)
        val insights = InsightsCalculator.calculate(
            d1, d3,
            listOf(
                Entry(1L, d1, TimeSlot.EARLY_MORNING, "A", null, Direction.SPEND, 30, cognitive, 1L),
                Entry(2L, d3, TimeSlot.EVENING, "B", null, Direction.GAIN, 40, sensory, 2L)
            ),
            dimensions
        )

        assertEquals(3, insights.chartPoints.size)
        assertEquals("11/11", insights.chartPoints[0].label)
        assertEquals(-30, insights.chartPoints[0].netBalance)
        assertEquals("12/11", insights.chartPoints[1].label)
        assertEquals(0, insights.chartPoints[1].gain)
        assertEquals(0, insights.chartPoints[1].spend)
        assertEquals(0, insights.chartPoints[1].netBalance)
        assertEquals("13/11", insights.chartPoints[2].label)
        assertEquals(40, insights.chartPoints[2].netBalance)
    }
}
