package com.henrylumis.rvhgrader.core.attendance

import android.content.ContentValues
import android.content.Context
import com.henrylumis.rvhgrader.core.database.RvhEduDatabase
import com.henrylumis.rvhgrader.data.SchoolManagementRepository
import com.henrylumis.rvhgrader.model.SchoolClass
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Locale

enum class AttendanceStatus(val label: String) {
    UNMARKED("Not marked"), PRESENT("Present"), ABSENT("Absent"), LATE("Late"), EXCUSED("Excused")
}

data class AttendanceLearnerSummary(
    val learnerId: String,
    val present: Int,
    val absent: Int,
    val late: Int,
    val excused: Int
) {
    val countedDays: Int get() = present + absent + late
    val attendedDays: Int get() = present + late
    val attendancePercent: Double get() = if (countedDays == 0) 0.0 else attendedDays * 100.0 / countedDays
}

data class AttendanceHistoryEntry(
    val date: String,
    val academicYear: Int,
    val schoolClass: String,
    val status: AttendanceStatus
)

data class AttendanceMonthlySummary(
    val month: String,
    val present: Int,
    val absent: Int,
    val late: Int,
    val excused: Int
) {
    val countedDays: Int get() = present + absent + late
    val attendedDays: Int get() = present + late
    val attendancePercent: Double get() = if (countedDays == 0) 0.0 else attendedDays * 100.0 / countedDays
}

data class AttendanceLearnerRecord(
    val enrollmentId: String,
    val learnerId: String,
    val status: AttendanceStatus
)

class AttendanceRepository(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val helper = RvhEduDatabase(appContext)

    fun loadRegister(year: Int, schoolClass: SchoolClass, date: String): Map<String, AttendanceStatus> {
        val schoolId = SchoolManagementRepository.activeId(appContext)
        val result = linkedMapOf<String, AttendanceStatus>()
        helper.readableDatabase.rawQuery(
            """SELECT e.learner_id, e.status FROM attendance_entry e
               JOIN attendance_session s ON s.id = e.session_id
               WHERE s.school_id = ? AND s.academic_year = ? AND s.school_class = ? AND s.attendance_date = ?""".trimIndent(),
            arrayOf(schoolId, year.toString(), schoolClass.name, date)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.getString(0)] = runCatching { AttendanceStatus.valueOf(cursor.getString(1)) }.getOrDefault(AttendanceStatus.UNMARKED)
            }
        }
        return result
    }

    fun saveRegister(year: Int, schoolClass: SchoolClass, date: String, learners: List<AttendanceLearnerRecord>) {
        val parsedDate = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(date)
        }.getOrNull()
        require(parsedDate != null && SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(parsedDate) == date) {
            "Choose a valid attendance date."
        }
        require(learners.map { it.enrollmentId }.distinct().size == learners.size) { "A learner appears more than once in this register." }
        val schoolId = SchoolManagementRepository.activeId(appContext)
        val db = helper.writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            db.execSQL(
                """INSERT OR IGNORE INTO attendance_session(id, school_id, academic_year, school_class, attendance_date, created_at, updated_at)
                   VALUES(?, ?, ?, ?, ?, ?, ?)""".trimIndent(),
                arrayOf(UUID.randomUUID().toString(), schoolId, year, schoolClass.name, date, now, now)
            )
            val sessionId = db.rawQuery(
                "SELECT id FROM attendance_session WHERE school_id = ? AND academic_year = ? AND school_class = ? AND attendance_date = ?",
                arrayOf(schoolId, year.toString(), schoolClass.name, date)
            ).use { c -> check(c.moveToFirst()) { "Could not open the attendance register." }; c.getString(0) }
            db.execSQL("UPDATE attendance_session SET updated_at = ? WHERE id = ?", arrayOf(now, sessionId))
            learners.forEach { learner ->
                val validEnrollment = db.rawQuery(
                    "SELECT COUNT(*) FROM enrollment WHERE id = ? AND learner_id = ? AND school_id = ? AND academic_year = ? AND school_class = ?",
                    arrayOf(learner.enrollmentId, learner.learnerId, schoolId, year.toString(), schoolClass.name)
                ).use { c -> c.moveToFirst() && c.getInt(0) == 1 }
                require(validEnrollment) { "A learner is no longer enrolled in this class for $year. Refresh the register and try again." }
                if (learner.status == AttendanceStatus.UNMARKED) {
                    db.delete("attendance_entry", "session_id = ? AND enrollment_id = ?", arrayOf(sessionId, learner.enrollmentId))
                    return@forEach
                }
                val values = ContentValues().apply {
                    put("id", UUID.randomUUID().toString())
                    put("session_id", sessionId)
                    put("enrollment_id", learner.enrollmentId)
                    put("learner_id", learner.learnerId)
                    put("status", learner.status.name)
                    put("updated_at", now)
                }
                db.insertWithOnConflict("attendance_entry", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    fun loadClassSummaries(year: Int, schoolClass: SchoolClass): Map<String, AttendanceLearnerSummary> {
        val schoolId = SchoolManagementRepository.activeId(appContext)
        val result = linkedMapOf<String, AttendanceLearnerSummary>()
        helper.readableDatabase.rawQuery(
            """SELECT e.learner_id,
                      SUM(CASE WHEN e.status = 'PRESENT' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'ABSENT' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'LATE' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'EXCUSED' THEN 1 ELSE 0 END)
               FROM attendance_entry e JOIN attendance_session s ON s.id = e.session_id
               WHERE s.school_id = ? AND s.academic_year = ? AND s.school_class = ?
                 AND e.status != 'UNMARKED'
               GROUP BY e.learner_id""".trimIndent(),
            arrayOf(schoolId, year.toString(), schoolClass.name)
        ).use { c ->
            while (c.moveToNext()) result[c.getString(0)] = AttendanceLearnerSummary(
                c.getString(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4)
            )
        }
        return result
    }

    fun loadMonthlySummaries(year: Int, schoolClass: SchoolClass): List<AttendanceMonthlySummary> {
        val schoolId = SchoolManagementRepository.activeId(appContext)
        val result = mutableListOf<AttendanceMonthlySummary>()
        helper.readableDatabase.rawQuery(
            """SELECT substr(s.attendance_date, 1, 7),
                      SUM(CASE WHEN e.status = 'PRESENT' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'ABSENT' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'LATE' THEN 1 ELSE 0 END),
                      SUM(CASE WHEN e.status = 'EXCUSED' THEN 1 ELSE 0 END)
               FROM attendance_entry e JOIN attendance_session s ON s.id = e.session_id
               WHERE s.school_id = ? AND s.academic_year = ? AND s.school_class = ?
                 AND e.status != 'UNMARKED'
               GROUP BY substr(s.attendance_date, 1, 7)
               ORDER BY substr(s.attendance_date, 1, 7)""".trimIndent(),
            arrayOf(schoolId, year.toString(), schoolClass.name)
        ).use { c ->
            while (c.moveToNext()) result += AttendanceMonthlySummary(
                c.getString(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4)
            )
        }
        return result
    }

    fun loadLearnerHistory(learnerId: String): List<AttendanceHistoryEntry> {
        val schoolId = SchoolManagementRepository.activeId(appContext)
        val result = mutableListOf<AttendanceHistoryEntry>()
        helper.readableDatabase.rawQuery(
            """SELECT s.attendance_date, s.academic_year, s.school_class, e.status
               FROM attendance_entry e JOIN attendance_session s ON s.id = e.session_id
               WHERE s.school_id = ? AND e.learner_id = ? AND e.status != 'UNMARKED'
               ORDER BY s.attendance_date DESC, s.academic_year DESC""".trimIndent(),
            arrayOf(schoolId, learnerId)
        ).use { c ->
            while (c.moveToNext()) result += AttendanceHistoryEntry(
                c.getString(0), c.getInt(1), c.getString(2),
                runCatching { AttendanceStatus.valueOf(c.getString(3)) }.getOrDefault(AttendanceStatus.UNMARKED)
            )
        }
        return result
    }

    override fun close() = helper.close()
}
