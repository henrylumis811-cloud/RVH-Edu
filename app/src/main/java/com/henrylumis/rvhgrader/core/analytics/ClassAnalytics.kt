package com.henrylumis.rvhgrader.core.analytics

import com.henrylumis.rvhgrader.core.model.RankedResult
import com.henrylumis.rvhgrader.model.GradingScale

/** Aggregate performance for one finalized historical assessment period. */
data class ClassPerformanceTrend(
    val academicYear: Int,
    val termOrder: Int,
    val sectionOrder: Int,
    val assessmentLabel: String,
    val learnerCount: Int,
    val averagePercent: Double
)

/** Aggregate subject performance for one finalized historical assessment period. */
data class ClassSubjectPerformanceTrend(
    val subjectCode: String,
    val academicYear: Int,
    val termOrder: Int,
    val sectionOrder: Int,
    val assessmentLabel: String,
    val learnerCount: Int,
    val averagePercent: Double
)

enum class SubjectTrendDirection { IMPROVING, DECLINING, MIXED_OR_STABLE, INSUFFICIENT_HISTORY }

/** Direction is based on consecutive period-to-period subject average changes. */
data class ClassSubjectTrendSignal(
    val subjectCode: String,
    val direction: SubjectTrendDirection,
    val consecutiveDeclines: Int,
    val changeFromFirstToLatest: Double?,
    val firstPeriodLearnerCount: Int,
    val latestPeriodLearnerCount: Int,
    val sampleSizeChanged: Boolean,
    /** Learners with valid marks in every period used for the direction comparison. */
    val comparableLearnerCount: Int,
    /** False when there is no shared learner cohort across all periods. */
    val sameLearnerCohortAvailable: Boolean
)

/** Aggregate view of one class assessment. No UI or database dependencies. */
data class ClassAnalyticsSummary(
    val learnerCount: Int,
    val completeCount: Int,
    val incompleteCount: Int,
    /** Learners with at least one recorded mark in this assessment. */
    val assessedCount: Int,
    val averagePercent: Double?,
    val highestPercent: Double?,
    val lowestPercent: Double?,
    val passRatePercent: Double?,
    val subjectAnalytics: List<SubjectAnalytics>,
    val riskFlags: List<RiskFlag>,
    val performanceTrend: List<ClassPerformanceTrend> = emptyList(),
    val subjectPerformanceTrends: List<ClassSubjectPerformanceTrend> = emptyList(),
    val subjectTrendSignals: List<ClassSubjectTrendSignal> = emptyList()
)

object ClassAnalyticsCalculator {
    fun summarize(
        results: List<RankedResult>,
        marksByLearner: Map<String, List<com.henrylumis.rvhgrader.core.model.Mark>> = emptyMap(),
        progress: List<LearnerProgress> = emptyList(),
        passPercent: Double = 50.0,
        thresholds: AcademicAnalytics.Thresholds = AcademicAnalytics.Thresholds(),
        expectedSubjectCodes: Collection<String> = emptyList(),
        gradingScale: GradingScale = GradingScale.default()
    ): ClassAnalyticsSummary {
        require(passPercent.isFinite() && passPercent in 0.0..100.0) {
            "Class pass threshold must be between 0 and 100 percent"
        }
        val complete = results.filter { it.result.complete }
        val averages = complete.map { it.result.average }
        // Class pass rate uses every learner with at least one recorded mark. A partially
        // entered assessment is assessed, not an automatic failure; learners with no marks
        // are excluded from this denominator. AcademicEngine.average is normalized over
        // the subjects actually recorded for that learner.
        val classLearnerIds = results.mapTo(hashSetOf()) { it.result.learnerId }
        // The caller may hold a broader school-wide mark map. Analytics must only
        // aggregate learners represented by this class/assessment result set.
        val classMarksByLearner = marksByLearner.filterKeys { it in classLearnerIds }
        val assessed = results.filter { !classMarksByLearner[it.result.learnerId].isNullOrEmpty() }
        val passed = assessed.count { it.result.average >= passPercent }
        val subjects = AcademicAnalytics.subjectAnalytics(
            results.map { classMarksByLearner[it.result.learnerId].orEmpty() },
            passPercent = passPercent,
            expectedLearnerCount = results.size,
            expectedSubjectCodes = expectedSubjectCodes,
            gradingScale = gradingScale
        )
        // Progress can be prepared from a wider school history by other callers. Keep
        // learner-risk cards inside the selected class just like subject statistics.
        val classProgress = progress.filter { it.learnerId in classLearnerIds }
        val risks = AcademicAnalytics.riskFlags(classProgress, thresholds)
        // Each learner contributes at most once to a period. Only complete snapshots
        // are included because partial results do not represent a comparable class average.
        val classSnapshots = classProgress.flatMap { it.assessments }
        val trend = classSnapshots
            .groupBy { Triple(it.academicYear, it.termOrder, it.sectionOrder) }
            .mapNotNull { (period, snapshots) ->
                val periodSnapshots = snapshots.sortedWith(compareBy<AssessmentSnapshot> { it.learnerId }
                    .thenBy { it.assessmentLabel })
                    .distinctBy { it.learnerId }
                    .filter { it.result.complete }
                if (periodSnapshots.isEmpty()) return@mapNotNull null
                ClassPerformanceTrend(
                    academicYear = period.first,
                    termOrder = period.second,
                    sectionOrder = period.third,
                    assessmentLabel = periodSnapshots.first().assessmentLabel,
                    learnerCount = periodSnapshots.size,
                    averagePercent = periodSnapshots.map { it.result.average }.average().round2()
                )
            }
            .sortedWith(compareBy<ClassPerformanceTrend> { it.academicYear }
                .thenBy { it.termOrder }.thenBy { it.sectionOrder })
        // Subject trends use the same class-scoped, finalized, complete snapshots as
        // the class trend. Missing subject marks are excluded rather than treated as zero.
        val subjectTrends = classSnapshots
            .groupBy { Triple(it.academicYear, it.termOrder, it.sectionOrder) }
            .flatMap { (period, snapshots) ->
                val uniqueSnapshots = snapshots.sortedWith(compareBy<AssessmentSnapshot> { it.learnerId }
                    .thenBy { it.assessmentLabel })
                    .distinctBy { it.learnerId }.filter { it.result.complete }
                uniqueSnapshots.flatMap { snapshot ->
                    snapshot.marks.asSequence()
                        .filter { it.maxMark > 0 && it.mark >= 0 && it.mark <= it.maxMark }
                        .map { snapshot.learnerId to it }
                        .toList()
                }.groupBy { it.second.subjectCode }.mapNotNull { (subjectCode, learnerMarks) ->
                    // A learner contributes once per subject and period. Invalid mark scales
                    // are omitted rather than silently converted into a zero-percent score.
                    val percentages = learnerMarks.groupBy { it.first }.mapNotNull { (_, entries) ->
                        entries.map { (_, mark) -> mark.mark.toDouble() * 100.0 / mark.maxMark }
                            .takeIf { it.isNotEmpty() }?.average()
                    }
                    if (percentages.isEmpty()) return@mapNotNull null
                    ClassSubjectPerformanceTrend(
                        subjectCode = subjectCode,
                        academicYear = period.first,
                        termOrder = period.second,
                        sectionOrder = period.third,
                        assessmentLabel = uniqueSnapshots.first().assessmentLabel,
                        learnerCount = percentages.size,
                        averagePercent = percentages.average().round2()
                    )
                }
            }
            .sortedWith(compareBy<ClassSubjectPerformanceTrend> { it.subjectCode }
                .thenBy { it.academicYear }.thenBy { it.termOrder }.thenBy { it.sectionOrder })
        // Rebuild per-learner subject scores by period. Direction signals use the
        // intersection of learners present in every period, preventing roster changes
        // from masquerading as improvement or decline.
        val subjectScoresByPeriod = classSnapshots
            .groupBy { Triple(it.academicYear, it.termOrder, it.sectionOrder) }
            .mapValues { (_, snapshots) ->
                snapshots.sortedWith(compareBy<AssessmentSnapshot> { it.learnerId }
                    .thenBy { it.assessmentLabel })
                    .distinctBy { it.learnerId }
                    .filter { it.result.complete }
                    .flatMap { snapshot ->
                        snapshot.marks.asSequence()
                            .filter { it.maxMark > 0 && it.mark >= 0 && it.mark <= it.maxMark }
                            .groupBy { it.subjectCode }
                            .map { (subjectCode, marks) ->
                                Triple(subjectCode, snapshot.learnerId,
                                    marks.map { it.mark.toDouble() * 100.0 / it.maxMark }.average())
                            }
                    }
                    .groupBy { it.first }
                    .mapValues { (_, entries) -> entries.associate { it.second to it.third } }
            }
        val allPeriodKeys = classSnapshots.filter { it.result.complete }
            .map { Triple(it.academicYear, it.termOrder, it.sectionOrder) }
            .distinct().sortedWith(compareBy<Triple<Int, Int, Int>> { it.first }
                .thenBy { it.second }.thenBy { it.third })
        val subjectSignals = subjectTrends.groupBy { it.subjectCode }.map { (subjectCode, periods) ->
            val ordered = periods.sortedWith(compareBy<ClassSubjectPerformanceTrend> { it.academicYear }
                .thenBy { it.termOrder }.thenBy { it.sectionOrder })
            // Keep every finalized history period in the signal, including periods where
            // this subject has no valid marks. Otherwise a missing period is skipped and
            // two non-adjacent assessments can be presented as consecutive movement.
            val firstSubjectPeriod = Triple(ordered.first().academicYear, ordered.first().termOrder, ordered.first().sectionOrder)
            val latestSubjectPeriod = Triple(ordered.last().academicYear, ordered.last().termOrder, ordered.last().sectionOrder)
            val firstPeriodIndex = allPeriodKeys.indexOf(firstSubjectPeriod)
            val latestPeriodIndex = allPeriodKeys.indexOf(latestSubjectPeriod)
            val relevantPeriodKeys = if (firstPeriodIndex >= 0 && latestPeriodIndex >= firstPeriodIndex)
                allPeriodKeys.subList(firstPeriodIndex, latestPeriodIndex + 1) else emptyList()
            val scoresByPeriod = relevantPeriodKeys.map { key ->
                subjectScoresByPeriod[key]?.get(subjectCode).orEmpty()
            }
            val commonLearners = if (scoresByPeriod.isEmpty()) emptySet()
                else scoresByPeriod.map { it.keys }.reduce { common, ids -> common intersect ids }
            val cohortMeans = if (commonLearners.isEmpty()) emptyList() else scoresByPeriod.map { scores ->
                commonLearners.mapNotNull { scores[it] }.average().round2()
            }
            val changes = cohortMeans.zipWithNext { previous, latest -> latest - previous }
            var declineRun = 0
            var longestDeclineRun = 0
            changes.forEach { change ->
                if (change < 0.0) {
                    declineRun++
                    longestDeclineRun = maxOf(longestDeclineRun, declineRun)
                } else declineRun = 0
            }
            val direction = when {
                ordered.size < 2 || commonLearners.isEmpty() -> SubjectTrendDirection.INSUFFICIENT_HISTORY
                changes.all { it < 0.0 } -> SubjectTrendDirection.DECLINING
                changes.all { it > 0.0 } -> SubjectTrendDirection.IMPROVING
                else -> SubjectTrendDirection.MIXED_OR_STABLE
            }
            ClassSubjectTrendSignal(
                subjectCode = subjectCode,
                direction = direction,
                consecutiveDeclines = longestDeclineRun,
                changeFromFirstToLatest = if (cohortMeans.size < 2) null
                    else (cohortMeans.last() - cohortMeans.first()).round2(),
                firstPeriodLearnerCount = scoresByPeriod.firstOrNull()?.size ?: 0,
                latestPeriodLearnerCount = scoresByPeriod.lastOrNull()?.size ?: 0,
                sampleSizeChanged = (scoresByPeriod.firstOrNull()?.size ?: 0) !=
                    (scoresByPeriod.lastOrNull()?.size ?: 0),
                comparableLearnerCount = commonLearners.size,
                sameLearnerCohortAvailable = commonLearners.isNotEmpty()
            )
        }.sortedBy { it.subjectCode }
        return ClassAnalyticsSummary(
            learnerCount = results.size,
            completeCount = complete.size,
            incompleteCount = results.size - complete.size,
            assessedCount = assessed.size,
            averagePercent = averages.averageOrNull()?.round2(),
            highestPercent = averages.maxOrNull()?.round2(),
            lowestPercent = averages.minOrNull()?.round2(),
            passRatePercent = if (assessed.isEmpty()) null else (passed * 100.0 / assessed.size).round2(),
            subjectAnalytics = subjects,
            riskFlags = risks,
            performanceTrend = trend,
            subjectPerformanceTrends = subjectTrends,
            subjectTrendSignals = subjectSignals
        )
    }

    private fun Iterable<Double>.averageOrNull(): Double? {
        val values = toList()
        return if (values.isEmpty()) null else values.average()
    }

    private fun Double.round2(): Double = kotlin.math.round(this * 100.0) / 100.0
}
