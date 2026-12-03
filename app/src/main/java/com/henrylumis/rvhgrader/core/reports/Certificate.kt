package com.henrylumis.rvhgrader.core.reports

import com.henrylumis.rvhgrader.core.model.AcademicAssessment
import com.henrylumis.rvhgrader.core.model.AcademicResult
import com.henrylumis.rvhgrader.core.model.Learner
import com.henrylumis.rvhgrader.model.SchoolClass
import com.henrylumis.rvhgrader.model.Term
import com.henrylumis.rvhgrader.model.TermSection

/** Eligibility is explicit and conservative: incomplete results never earn a certificate. */
data class Certificate(
    val schoolName: String,
    val learner: Learner,
    val schoolClass: SchoolClass,
    val academicYear: Int,
    val title: String,
    val result: AcademicResult,
    val assessmentId: String,
    val term: Term,
    val section: TermSection
)

object CertificateBuilder {
    fun build(
        schoolName: String,
        learner: Learner,
        schoolClass: SchoolClass,
        academicYear: Int,
        result: AcademicResult,
        assessment: AcademicAssessment,
        title: String = "Academic Achievement Certificate"
    ): Certificate? {
        if (!result.complete) return null
        require(result.learnerId == learner.id) { "Result belongs to a different learner" }
        require(result.assessmentId == assessment.id) { "Result belongs to a different assessment" }
        require(schoolName.isNotBlank()) { "School name is required for a certificate" }
        require(academicYear > 0) { "Academic year must be positive" }
        require(title.isNotBlank()) { "Certificate title is required" }
        return Certificate(schoolName, learner, schoolClass, academicYear, title, result, assessment.id, assessment.term, assessment.section)
    }
}
