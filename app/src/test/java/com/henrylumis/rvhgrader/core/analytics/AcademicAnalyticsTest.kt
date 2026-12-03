package com.henrylumis.rvhgrader.core.analytics

import com.henrylumis.rvhgrader.core.model.AcademicResult
import com.henrylumis.rvhgrader.core.model.Mark
import com.henrylumis.rvhgrader.model.GradingScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicAnalyticsTest {
    @Test
    fun subjectAnalyticsCountsUgandanGradeBandsAndCalculatesAmgp() {
        val scores = listOf(95, 85, 75, 65, 55, 42, 20)
        val marks = scores.map { score -> Mark(assessmentId = "assessment-1", subjectCode = "MATH", mark = score) }
        val subject = AcademicAnalytics.subjectAnalytics(
            marksByLearner = marks.map { listOf(it) }, expectedLearnerCount = 8,
            expectedSubjectCodes = listOf("MATH"), gradingScale = GradingScale.default()
        ).single()
        assertEquals(2, subject.distinctionCount)
        assertEquals(3, subject.creditCount)
        assertEquals(1, subject.passCount)
        assertEquals(1, subject.failureCount)
        assertEquals(7, subject.learnerCount)
        assertEquals(1, subject.missingCount)
        assertEquals(2.14, subject.amgp!!, 0.001)
    }

    @Test
    fun subjectWithNoMarksHasNullAmgpAndZeroCoverage() {
        val subject = AcademicAnalytics.subjectAnalytics(
            marksByLearner = emptyList(), expectedLearnerCount = 12, expectedSubjectCodes = listOf("ENG")
        ).single()
        assertNull(subject.amgp)
        assertEquals(0, subject.learnerCount)
        assertEquals(12, subject.missingCount)
        assertEquals(0.0, subject.coveragePercent, 0.001)
    }

    @Test
    fun analyticsNormalizesMarksWhenMaximumIsNotOneHundred() {
        val marks = listOf(
            Mark(assessmentId = "a", subjectCode = "SCI", mark = 18, maxMark = 20),
            Mark(assessmentId = "a", subjectCode = "SCI", mark = 8, maxMark = 10)
        )
        val subject = AcademicAnalytics.subjectAnalytics(
            marksByLearner = marks.map { listOf(it) },
            expectedSubjectCodes = listOf("SCI")
        ).single()
        assertEquals(85.0, subject.averagePercent!!, 0.001)
        assertEquals(90.0, subject.highestPercent!!, 0.001)
        assertEquals(80.0, subject.lowestPercent!!, 0.001)
        assertEquals(100.0, subject.coveragePercent, 0.001)
    }

    @Test
    fun analyticsIncludesUnassessedCatalogSubjectsAndKeepsCoverageBounded() {
        val subject = AcademicAnalytics.subjectAnalytics(
            marksByLearner = listOf(emptyList(), emptyList()),
            expectedLearnerCount = 2,
            expectedSubjectCodes = listOf("ENG", "MATH")
        )
        assertEquals(listOf("ENG", "MATH"), subject.map { it.subjectCode })
        assertTrue(subject.all { it.amgp == null && it.averagePercent == null })
        assertTrue(subject.all { it.coveragePercent == 0.0 && it.missingCount == 2 })
    }

    @Test
    fun subjectPassRateUsesOnlyAssessedLearnersAndConfiguredThreshold() {
        val marks = listOf(
            Mark(assessmentId = "a", subjectCode = "SCI", mark = 80),
            Mark(assessmentId = "a", subjectCode = "SCI", mark = 40)
        )
        val subject = AcademicAnalytics.subjectAnalytics(
            marksByLearner = listOf(listOf(marks[0]), listOf(marks[1]), emptyList()),
            passPercent = 60.0,
            expectedLearnerCount = 3,
            expectedSubjectCodes = listOf("SCI")
        ).single()
        assertEquals(50.0, subject.passRatePercent!!, 0.001)
        assertEquals(66.67, subject.coveragePercent, 0.01)
        assertEquals(2, subject.learnerCount)
        assertEquals(1, subject.missingCount)
    }

    @Test
    fun analyticsRejectsDuplicateSubjectMarksForOneLearner() {
        val duplicateMarks = listOf(
            Mark(assessmentId = "a", subjectCode = "ENG", mark = 60),
            Mark(assessmentId = "a", subjectCode = "ENG", mark = 70)
        )
        val error = runCatching { AcademicAnalytics.subjectAnalytics(marksByLearner = listOf(duplicateMarks)) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }


    @Test
    fun learnerProgressCanExcludeUnfinalizedAssessmentSnapshots() {
        fun snapshot(id: String, termOrder: Int, average: Double) = AssessmentSnapshot(
            learnerId = "learner-1", academicYear = 2026, termOrder = termOrder,
            sectionOrder = 0, assessmentLabel = id,
            result = AcademicResult(
                learnerId = "learner-1", assessmentId = id, total = average.toInt(), maxTotal = 100,
                average = average, aggregateSum = null, division = null, graded = true,
                complete = true, missingSubjects = emptyList()
            ),
            marks = listOf(Mark(assessmentId = id, subjectCode = "ENG", mark = average.toInt()))
        )

        val progress = AcademicAnalytics.learnerProgress(
            snapshots = listOf(snapshot("final-1", 1, 75.0), snapshot("draft-2", 2, 20.0)),
            includedAssessmentIds = setOf("final-1")
        ).single()

        assertEquals(75.0, progress.latestAverage!!, 0.001)
        assertNull(progress.previousAverage)
        assertEquals(1, progress.assessments.size)
    }

    @Test
    fun riskThresholdsRejectPercentagesOutsideRange() {
        val error = runCatching { AcademicAnalytics.Thresholds(lowAveragePercent = 101.0) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }

    @Test
    fun riskThresholdsRejectNonFiniteValues() {
        val error = runCatching { AcademicAnalytics.Thresholds(weakSubjectPercent = Double.NaN) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }

    @Test
    fun riskThresholdsRequirePositiveDeclinePoints() {
        val error = runCatching { AcademicAnalytics.Thresholds(declinePoints = 0.0) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }

    @Test
    fun highDeclineThresholdCannotBeLowerThanWatchThreshold() {
        val error = runCatching {
            AcademicAnalytics.Thresholds(declinePoints = 15.0, highDeclinePoints = 10.0)
        }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }

    @Test
    fun riskThresholdsAcceptValidBoundaryPercentages() {
        val thresholds = AcademicAnalytics.Thresholds(
            lowAveragePercent = 0.0, weakSubjectPercent = 100.0,
            declinePoints = 0.01, highDeclinePoints = 0.01
        )
        assertEquals(0.0, thresholds.lowAveragePercent, 0.001)
        assertEquals(100.0, thresholds.weakSubjectPercent, 0.001)
    }
}
