package com.henrylumis.rvhgrader.core.attendance

import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceSummaryTest {
    @Test
    fun lateCountsAsAttendedAndExcusedIsExcludedFromRate() {
        val summary = AttendanceLearnerSummary(
            learnerId = "learner-1", present = 6, absent = 2, late = 1, excused = 3
        )
        assertEquals(9, summary.countedDays)
        assertEquals(7, summary.attendedDays)
        assertEquals(77.777, summary.attendancePercent, 0.01)
    }

    @Test
    fun monthlySummaryUsesSameAttendanceRateRules() {
        val summary = AttendanceMonthlySummary(
            month = "2026-12", present = 15, absent = 3, late = 2, excused = 4
        )
        assertEquals(20, summary.countedDays)
        assertEquals(17, summary.attendedDays)
        assertEquals(85.0, summary.attendancePercent, 0.001)
    }

    @Test
    fun noCountedDaysProducesZeroPercentRatherThanDivisionError() {
        val summary = AttendanceLearnerSummary(
            learnerId = "learner-2", present = 0, absent = 0, late = 0, excused = 4
        )
        assertEquals(0, summary.countedDays)
        assertEquals(0.0, summary.attendancePercent, 0.0)
    }
}
