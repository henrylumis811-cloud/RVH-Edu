package com.henrylumis.rvhgrader.core.history

import com.henrylumis.rvhgrader.core.analytics.AssessmentSnapshot
import com.henrylumis.rvhgrader.core.model.AcademicResult
import org.junit.Assert.assertEquals
import org.junit.Test

class AcademicHistoryTest {
    private fun assessment(id: String, label: String = "Term 1 • Exam"): AssessmentHistory {
        val result = AcademicResult("learner", id, 0, 0, 0.0, null, null, false, false, emptyList())
        return AssessmentHistory(id, "Term 1", "Exam", AssessmentSnapshot("learner", 2026, 1, 1, label, result, emptyList()))
    }

    private fun enrollment(id: String, stream: String?) = EnrollmentHistory(id, 2026, "Primary 5", stream, emptyList())

    @Test
    fun transferredClassHistoryUsesEnrollmentChronologyRatherThanClassNameOrder() {
        val earlier = enrollment("p5", null).copy(schoolClassName = "Primary 5", enrolledAtMillis = 100L)
        val later = enrollment("p4", null).copy(schoolClassName = "Primary 4", enrolledAtMillis = 200L)
        val built = AcademicHistoryCalculator.build("learner", "Learner", listOf(later, earlier))
        assertEquals(listOf("p5", "p4"), built.enrollments.map { it.enrollmentId })
    }

    @Test
    fun timelineOrderingIsStableForSameYearClassAndAssessmentLabel() {
        val built = AcademicHistoryCalculator.build(
            "learner", "Learner",
            listOf(
                enrollment("z-stream", "B"),
                enrollment("a-stream", "A").copy(assessments = listOf(assessment("z-assessment"), assessment("a-assessment"))),
                enrollment("a-stream-2", "A")
            )
        )
        assertEquals(listOf("a-stream", "a-stream-2", "z-stream"), built.enrollments.map { it.enrollmentId })
        assertEquals(listOf("a-assessment", "z-assessment"), built.enrollments.first().assessments.map { it.assessmentId })
    }

    @Test
    fun reEnrollmentInSameYearKeepsBothEnrollmentRecordsAndPublishedProgress() {
        val firstAssessment = assessment("first").copy(
            snapshot = assessment("first").snapshot.copy(
                termOrder = 1,
                result = assessment("first").snapshot.result.copy(average = 62.0, complete = true)
            )
        )
        val returnAssessment = assessment("return").copy(
            snapshot = assessment("return").snapshot.copy(
                termOrder = 2,
                result = assessment("return").snapshot.result.copy(average = 78.0, complete = true)
            )
        )
        val firstEnrollment = enrollment("enrollment-before-withdrawal", null).copy(
            enrolledAtMillis = 100L,
            assessments = listOf(firstAssessment)
        )
        val returnedEnrollment = enrollment("enrollment-after-return", null).copy(
            enrolledAtMillis = 300L,
            assessments = listOf(returnAssessment)
        )

        val built = AcademicHistoryCalculator.build(
            "learner", "Learner", listOf(returnedEnrollment, firstEnrollment)
        )

        assertEquals(
            listOf("enrollment-before-withdrawal", "enrollment-after-return"),
            built.enrollments.map { it.enrollmentId }
        )
        val progress = requireNotNull(built.progress)
        assertEquals(listOf("first", "return"), progress.assessments.map { it.result.assessmentId })
        assertEquals(78.0, requireNotNull(progress.latestAverage), 0.0)
        assertEquals(16.0, requireNotNull(progress.changePoints), 0.0)
    }

}
