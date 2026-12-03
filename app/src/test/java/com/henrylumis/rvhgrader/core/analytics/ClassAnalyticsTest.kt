package com.henrylumis.rvhgrader.core.analytics

import com.henrylumis.rvhgrader.core.model.AcademicResult
import com.henrylumis.rvhgrader.core.model.Mark
import com.henrylumis.rvhgrader.core.model.RankedResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassAnalyticsTest {
    @Test
    fun classPassRateUsesAllLearnersWithRecordedMarksNotOnlyCompleteLearners() {
        val results = listOf(
            RankedResult(result("a", 80.0, complete = true), 1),
            RankedResult(result("b", 30.0, complete = false), 2),
            RankedResult(result("c", 0.0, complete = false), 3)
        )
        val marks = mapOf(
            "a" to listOf(mark("a", 80)),
            "b" to listOf(mark("b", 30)),
            "c" to emptyList()
        )

        val summary = ClassAnalyticsCalculator.summarize(results, marksByLearner = marks, passPercent = 50.0)

        assertEquals(1, summary.completeCount)
        assertEquals(2, summary.incompleteCount)
        assertEquals(2, summary.assessedCount)
        assertEquals(50.0, summary.passRatePercent!!, 0.001)
        // The complete-only class average remains unchanged.
        assertEquals(80.0, summary.averagePercent!!, 0.001)
    }

    @Test
    fun classPassRateIsNullWhenNoLearnerHasRecordedMarks() {
        val results = listOf(RankedResult(result("a", 0.0, complete = false), 1))
        val summary = ClassAnalyticsCalculator.summarize(results, marksByLearner = mapOf("a" to emptyList()))
        assertEquals(0, summary.assessedCount)
        assertNull(summary.passRatePercent)
    }


    @Test
    fun riskFlagsExcludeLearnersOutsideSelectedClass() {
        val results = listOf(RankedResult(result("in-class", 35.0, complete = true), 1))
        val inClassProgress = LearnerProgress(
            learnerId = "in-class", assessments = emptyList(), latestAverage = 35.0,
            previousAverage = null, changePoints = null, changePercent = null,
            strongestSubject = null, weakestSubject = null, improving = false, declining = false
        )
        val outsideProgress = inClassProgress.copy(learnerId = "other-class")

        val summary = ClassAnalyticsCalculator.summarize(
            results,
            progress = listOf(inClassProgress, outsideProgress)
        )

        assertEquals(listOf("in-class"), summary.riskFlags.map { it.learnerId })
    }

    @Test
    fun classPerformanceTrendAggregatesCompleteSnapshotsInChronologicalOrder() {
        fun snapshot(learnerId: String, year: Int, term: Int, section: Int, average: Double, complete: Boolean = true) =
            AssessmentSnapshot(
                learnerId = learnerId,
                academicYear = year,
                termOrder = term,
                sectionOrder = section,
                assessmentLabel = "Term $term · Section $section",
                result = result(learnerId, average, complete),
                marks = emptyList()
            )
        fun progress(learnerId: String, vararg snapshots: AssessmentSnapshot) = LearnerProgress(
            learnerId = learnerId,
            assessments = snapshots.toList(),
            latestAverage = snapshots.lastOrNull()?.result?.average,
            previousAverage = null,
            changePoints = null,
            changePercent = null,
            strongestSubject = null,
            weakestSubject = null,
            improving = false,
            declining = false
        )

        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 70.0, true), 1), RankedResult(result("b", 80.0, true), 2)),
            progress = listOf(
                progress("a", snapshot("a", 2025, 1, 1, 60.0), snapshot("a", 2025, 2, 1, 80.0)),
                progress("b", snapshot("b", 2025, 1, 1, 80.0), snapshot("b", 2025, 2, 1, 100.0, complete = false))
            )
        )

        assertEquals(2, summary.performanceTrend.size)
        assertEquals(1, summary.performanceTrend.first().termOrder)
        assertEquals(70.0, summary.performanceTrend.first().averagePercent, 0.001)
        assertEquals(2, summary.performanceTrend.first().learnerCount)
        assertEquals(80.0, summary.performanceTrend.last().averagePercent, 0.001)
        assertEquals(1, summary.performanceTrend.last().learnerCount)
    }

    @Test
    fun classPerformanceTrendExcludesProgressFromLearnersOutsideSelectedClass() {
        val inClass = LearnerProgress(
            learnerId = "in-class",
            assessments = listOf(AssessmentSnapshot("in-class", 2025, 1, 1, "Term 1", result("in-class", 70.0, true), emptyList())),
            latestAverage = 70.0, previousAverage = null, changePoints = null, changePercent = null,
            strongestSubject = null, weakestSubject = null, improving = false, declining = false
        )
        val outside = inClass.copy(learnerId = "outside", assessments = inClass.assessments.map { it.copy(learnerId = "outside", result = result("outside", 0.0, true)) })
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("in-class", 70.0, true), 1)),
            progress = listOf(inClass, outside)
        )

        assertEquals(1, summary.performanceTrend.single().learnerCount)
        assertEquals(70.0, summary.performanceTrend.single().averagePercent, 0.001)
    }


    @Test
    fun subjectPerformanceTrendAggregatesEachSubjectAcrossCompleteClassSnapshots() {
        fun snapshot(id: String, term: Int, average: Double, english: Int, maths: Int, complete: Boolean = true) =
            AssessmentSnapshot(
                learnerId = id, academicYear = 2025, termOrder = term, sectionOrder = 1,
                assessmentLabel = "Term $term", result = result(id, average, complete),
                marks = listOf(mark(id, english).copy(subjectCode = "ENG"), mark(id, maths).copy(subjectCode = "MTH"))
            )
        fun progress(id: String, vararg snapshots: AssessmentSnapshot) = LearnerProgress(
            learnerId = id, assessments = snapshots.toList(), latestAverage = null, previousAverage = null,
            changePoints = null, changePercent = null, strongestSubject = null, weakestSubject = null,
            improving = false, declining = false
        )

        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 70.0, true), 1), RankedResult(result("b", 80.0, true), 2)),
            progress = listOf(
                progress("a", snapshot("a", 1, 70.0, 60, 80), snapshot("a", 2, 75.0, 80, 90)),
                progress("b", snapshot("b", 1, 80.0, 80, 60), snapshot("b", 2, 85.0, 100, 100, complete = false))
            )
        )

        val english = summary.subjectPerformanceTrends.filter { it.subjectCode == "ENG" }
        assertEquals(2, english.size)
        assertEquals(70.0, english[0].averagePercent, 0.001)
        assertEquals(1, english[1].learnerCount)
        assertEquals(80.0, english[1].averagePercent, 0.001)
        val mathsTermOne = summary.subjectPerformanceTrends.single { it.subjectCode == "MTH" && it.termOrder == 1 }
        assertEquals(70.0, mathsTermOne.averagePercent, 0.001)
    }

    @Test
    fun subjectPerformanceTrendExcludesLearnersOutsideSelectedClass() {
        val inClass = LearnerProgress(
            learnerId = "in-class",
            assessments = listOf(AssessmentSnapshot("in-class", 2025, 1, 1, "Term 1", result("in-class", 70.0, true), listOf(mark("in-class", 70)))),
            latestAverage = 70.0, previousAverage = null, changePoints = null, changePercent = null,
            strongestSubject = null, weakestSubject = null, improving = false, declining = false
        )
        val outside = inClass.copy(learnerId = "outside", assessments = inClass.assessments.map {
            it.copy(learnerId = "outside", result = result("outside", 0.0, true), marks = listOf(mark("outside", 0)))
        })
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("in-class", 70.0, true), 1)), progress = listOf(inClass, outside)
        )
        assertEquals(1, summary.subjectPerformanceTrends.single().learnerCount)
        assertEquals(70.0, summary.subjectPerformanceTrends.single().averagePercent, 0.001)
    }

    @Test
    fun subjectAnalyticsExcludesLearnersOutsideSelectedClass() {
        val results = listOf(
            RankedResult(result("class-a", 80.0, complete = true), 1),
            RankedResult(result("class-b", 60.0, complete = true), 2)
        )
        val marks = mapOf(
            "class-a" to listOf(mark("class-a", 80)),
            "class-b" to listOf(mark("class-b", 60)),
            // This learner may exist in the school-wide map but is not in this class.
            "other-class" to listOf(mark("other-class", 0))
        )

        val summary = ClassAnalyticsCalculator.summarize(
            results,
            marksByLearner = marks,
            expectedSubjectCodes = listOf("ENG")
        )

        val english = summary.subjectAnalytics.single()
        assertEquals(2, english.learnerCount)
        assertEquals(0, english.missingCount)
        assertEquals(70.0, english.averagePercent!!, 0.001)
        assertEquals(100.0, english.coveragePercent, 0.001)
    }

    @Test
    fun subjectTrendReportsChangingSampleSizeAndExcludesInvalidMarks() {
        val snapshots = listOf(
            AssessmentSnapshot("a", 2025, 1, 1, "Term 1", result("a", 80.0, true), listOf(mark("a", 80))),
            AssessmentSnapshot("b", 2025, 1, 1, "Term 1", result("b", 60.0, true), listOf(mark("b", 60))),
            AssessmentSnapshot("a", 2025, 2, 1, "Term 2", result("a", 40.0, true), listOf(
                mark("a", 40),
                Mark(assessmentId = "assessment-a", subjectCode = "BAD", mark = 0, maxMark = 0)
            ))
        )
        val progress = listOf("a", "b").map { id ->
            LearnerProgress(id, snapshots.filter { it.learnerId == id }, 0.0, null, null, null,
                null, null, false, false)
        }
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 40.0, true), 1), RankedResult(result("b", 60.0, true), 2)),
            progress = progress
        )
        val periods = summary.subjectPerformanceTrends.filter { it.subjectCode == "ENG" }
        assertEquals(listOf(2, 1), periods.map { it.learnerCount })
        assertEquals(70.0, periods.first().averagePercent, 0.001)
        assertEquals(40.0, periods.last().averagePercent, 0.001)
        assertEquals(listOf("ENG"), summary.subjectPerformanceTrends.map { it.subjectCode }.distinct())
        val signal = summary.subjectTrendSignals.single()
        assertEquals(true, signal.sampleSizeChanged)
        assertEquals(2, signal.firstPeriodLearnerCount)
        assertEquals(1, signal.latestPeriodLearnerCount)
    }

    @Test
    fun subjectTrendDirectionUsesSameLearnersAcrossEveryPeriod() {
        val snapshots = listOf(
            AssessmentSnapshot("a", 2025, 1, 1, "Term 1", result("a", 80.0, true), listOf(mark("a", 80))),
            AssessmentSnapshot("b", 2025, 1, 1, "Term 1", result("b", 100.0, true), listOf(mark("b", 100))),
            AssessmentSnapshot("a", 2025, 2, 1, "Term 2", result("a", 90.0, true), listOf(mark("a", 90))),
            AssessmentSnapshot("c", 2025, 2, 1, "Term 2", result("c", 0.0, true), listOf(mark("c", 0)))
        )
        val progress = snapshots.groupBy { it.learnerId }.map { (id, learnerSnapshots) ->
            LearnerProgress(id, learnerSnapshots, 0.0, null, null, null,
                null, null, false, false)
        }
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf("a", "b", "c").mapIndexed { index, id ->
                RankedResult(result(id, 50.0, true), index + 1)
            },
            progress = progress
        )
        val signal = summary.subjectTrendSignals.single()
        // The overall period averages fall from 90% to 45%, but learner A improves
        // from 80% to 90%; changing cohort composition must not reverse that signal.
        assertEquals(SubjectTrendDirection.IMPROVING, signal.direction)
        assertEquals(1, signal.comparableLearnerCount)
        assertEquals(true, signal.sameLearnerCohortAvailable)
        assertEquals(10.0, signal.changeFromFirstToLatest!!, 0.001)
    }

    @Test
    fun subjectTrendNormalizesDifferentMaximumMarksBeforeComparingPeriods() {
        val first = AssessmentSnapshot(
            "a", 2025, 1, 1, "Term 1", result("a", 90.0, true),
            listOf(Mark(assessmentId = "first", subjectCode = "ENG", mark = 45, maxMark = 50))
        )
        val second = AssessmentSnapshot(
            "a", 2025, 2, 1, "Term 2", result("a", 90.0, true),
            listOf(Mark(assessmentId = "second", subjectCode = "ENG", mark = 90, maxMark = 100))
        )
        val progress = LearnerProgress(
            "a", listOf(first, second), 90.0, 90.0, 0.0, 0.0,
            "ENG", "ENG", false, false
        )

        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 90.0, true), 1)),
            progress = listOf(progress)
        )

        assertEquals(listOf(90.0, 90.0), summary.subjectPerformanceTrends.map { it.averagePercent })
        assertEquals(SubjectTrendDirection.MIXED_OR_STABLE, summary.subjectTrendSignals.single().direction)
        assertEquals(0.0, summary.subjectTrendSignals.single().changeFromFirstToLatest!!, 0.001)
    }

    @Test
    fun subjectTrendDoesNotBridgeACompletedPeriodWithNoSubjectMarks() {
        val snapshots = listOf(
            AssessmentSnapshot("a", 2025, 1, 1, "Term 1", result("a", 70.0, true), listOf(mark("a", 70))),
            AssessmentSnapshot("a", 2025, 2, 1, "Term 2", result("a", 75.0, true), emptyList()),
            AssessmentSnapshot("a", 2025, 3, 1, "Term 3", result("a", 90.0, true), listOf(mark("a", 90)))
        )
        val progress = listOf(
            LearnerProgress("a", snapshots, 90.0, 75.0, 15.0, 20.0,
                "ENG", "ENG", true, false)
        )
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 90.0, true), 1)),
            progress = progress
        )

        assertEquals(listOf(1, 3), summary.subjectPerformanceTrends.map { it.termOrder })
        val signal = summary.subjectTrendSignals.single()
        assertEquals(SubjectTrendDirection.INSUFFICIENT_HISTORY, signal.direction)
        assertEquals(0, signal.comparableLearnerCount)
        assertEquals(false, signal.sameLearnerCohortAvailable)
        assertNull(signal.changeFromFirstToLatest)
    }

    @Test
    fun subjectTrendDirectionIsUnavailableWhenPeriodsHaveNoSharedLearners() {
        val snapshots = listOf(
            AssessmentSnapshot("a", 2025, 1, 1, "Term 1", result("a", 70.0, true), listOf(mark("a", 70))),
            AssessmentSnapshot("b", 2025, 2, 1, "Term 2", result("b", 60.0, true), listOf(mark("b", 60)))
        )
        val progress = snapshots.map { snapshot ->
            LearnerProgress(snapshot.learnerId, listOf(snapshot), 0.0, null, null, null,
                null, null, false, false)
        }
        val summary = ClassAnalyticsCalculator.summarize(
            results = snapshots.mapIndexed { index, snapshot ->
                RankedResult(snapshot.result, index + 1)
            }, progress = progress
        )
        val signal = summary.subjectTrendSignals.single()
        assertEquals(SubjectTrendDirection.INSUFFICIENT_HISTORY, signal.direction)
        assertEquals(0, signal.comparableLearnerCount)
        assertEquals(false, signal.sameLearnerCohortAvailable)
        assertNull(signal.changeFromFirstToLatest)
    }

    @Test
    fun subjectTrendSignalsIdentifyConsistentDeclineAcrossPeriods() {
        val snapshots = listOf(70, 60, 45).mapIndexed { index, score ->
            AssessmentSnapshot(
                learnerId = "a", academicYear = 2025, termOrder = index + 1, sectionOrder = 1,
                assessmentLabel = "Term ${index + 1}", result = result("a", score.toDouble(), true),
                marks = listOf(mark("a", score))
            )
        }
        val progress = LearnerProgress(
            learnerId = "a", assessments = snapshots, latestAverage = 45.0, previousAverage = 60.0,
            changePoints = -15.0, changePercent = -25.0, strongestSubject = "ENG", weakestSubject = "ENG",
            improving = false, declining = true
        )
        val summary = ClassAnalyticsCalculator.summarize(
            results = listOf(RankedResult(result("a", 45.0, true), 1)), progress = listOf(progress)
        )
        val signal = summary.subjectTrendSignals.single()
        assertEquals(SubjectTrendDirection.DECLINING, signal.direction)
        assertEquals(2, signal.consecutiveDeclines)
        assertEquals(-25.0, signal.changeFromFirstToLatest!!, 0.001)
    }

    private fun result(id: String, average: Double, complete: Boolean) = AcademicResult(
        learnerId = id, assessmentId = "assessment-$id", total = average.toInt(), maxTotal = 100,
        average = average, aggregateSum = null, division = null, graded = complete,
        complete = complete, missingSubjects = if (complete) emptyList() else listOf("ENG")
    )

    private fun mark(id: String, score: Int) = Mark(
        assessmentId = "assessment-$id", subjectCode = "ENG", mark = score
    )
}
