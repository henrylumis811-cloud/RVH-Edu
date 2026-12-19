package com.henrylumis.rvhgrader.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.henrylumis.rvhgrader.core.assessment.RosterEntry
import com.henrylumis.rvhgrader.core.attendance.AttendanceStatus
import com.henrylumis.rvhgrader.core.attendance.AttendanceLearnerSummary
import com.henrylumis.rvhgrader.core.attendance.AttendanceHistoryEntry
import com.henrylumis.rvhgrader.core.attendance.AttendanceMonthlySummary
import com.henrylumis.rvhgrader.model.SchoolClass
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    year: Int,
    selectedClass: SchoolClass,
    roster: List<RosterEntry>,
    loadStatuses: (String) -> Map<String, AttendanceStatus>,
    loadSummaries: () -> Map<String, AttendanceLearnerSummary>,
    loadMonthlySummaries: () -> List<AttendanceMonthlySummary>,
    loadLearnerHistory: (String) -> List<AttendanceHistoryEntry>,
    onSave: (String, List<Triple<String, String, AttendanceStatus>>) -> String?,
    onClassChange: (SchoolClass) -> Unit,
    onOpenMenu: () -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())) }
    val statuses = remember { mutableStateMapOf<String, AttendanceStatus>() }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var classMenu by remember { mutableStateOf(false) }
    var summaries by remember { mutableStateOf<Map<String, AttendanceLearnerSummary>>(emptyMap()) }
    var monthlySummaries by remember { mutableStateOf<List<AttendanceMonthlySummary>>(emptyList()) }
    val registerKey = "$year-${selectedClass.name}-$date-${roster.joinToString("|") { it.enrollment.id }}"
    LaunchedEffect(registerKey) {
        message = null
        messageIsError = false
        statuses.clear()
        statuses.putAll(loadStatuses(date))
        summaries = loadSummaries()
        monthlySummaries = loadMonthlySummaries()
        roster.forEach { if (!statuses.containsKey(it.learner.id)) statuses[it.learner.id] = AttendanceStatus.UNMARKED }
    }
    val markedCount = statuses.values.count { it != AttendanceStatus.UNMARKED }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Attendance register") }, navigationIcon = {
            androidx.compose.material3.TextButton(onClick = onOpenMenu) { Text("Menu") }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Record attendance separately from academic marks.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val calendar = Calendar.getInstance().apply {
                        runCatching { time = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(date) ?: Date() }
                    }
                    DatePickerDialog(context, { _, y, m, d ->
                        date = String.format(Locale.ROOT, "%04d-%02d-%02d", y, m + 1, d)
                    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                }) { Text(date) }
                Spacer(Modifier.width(4.dp))
                OutlinedButton(onClick = { classMenu = true }) { Text(selectedClass.displayName) }
                DropdownMenu(expanded = classMenu, onDismissRequest = { classMenu = false }) {
                    SchoolClass.values().forEach { schoolClass ->
                        DropdownMenuItem(text = { Text(schoolClass.displayName) }, onClick = {
                            classMenu = false
                            onClassChange(schoolClass)
                        })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$markedCount of ${roster.size} marked", style = MaterialTheme.typography.titleSmall)
                FilledTonalButton(onClick = {
                    roster.forEach { statuses[it.learner.id] = AttendanceStatus.PRESENT }
                }) { Text("Mark all present") }
            }
            if (monthlySummaries.isNotEmpty()) {
                val present = monthlySummaries.sumOf { it.present }
                val absent = monthlySummaries.sumOf { it.absent }
                val late = monthlySummaries.sumOf { it.late }
                val excused = monthlySummaries.sumOf { it.excused }
                val denominator = present + absent + late
                val rate = if (denominator == 0) 0 else ((present + late) * 100 / denominator)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Year-to-date attendance", style = MaterialTheme.typography.titleSmall)
                        Text("$rate% attendance · $present present · $absent absent · $late late · $excused excused")
                        monthlySummaries.forEach { month ->
                            Text("${month.month}: ${String.format(Locale.getDefault(), "%.1f", month.attendancePercent)}% · ${month.present} present, ${month.absent} absent, ${month.late} late, ${month.excused} excused",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Attendance rate counts Present and Late as attended; Excused is excluded from the denominator.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (roster.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text("No learners are enrolled in ${selectedClass.displayName} for $year.", Modifier.padding(16.dp)) }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(roster, key = { it.enrollment.id }) { entry ->
                        var statusMenuExpanded by remember(entry.learner.id) { mutableStateOf(false) }
                        var historyExpanded by remember(entry.learner.id) { mutableStateOf(false) }
                        var history by remember(entry.learner.id) { mutableStateOf<List<AttendanceHistoryEntry>>(emptyList()) }
                        val summary = summaries[entry.learner.id]
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.learner.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(entry.learner.admissionNumber.orEmpty(), style = MaterialTheme.typography.bodySmall)
                                    if (summary != null && summary.countedDays > 0) {
                                        Text("${String.format(Locale.getDefault(), "%.1f", summary.attendancePercent)}% · ${summary.attendedDays}/${summary.countedDays} attended",
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                OutlinedButton(onClick = { statusMenuExpanded = true }) { Text(statuses[entry.learner.id]?.label ?: "Not marked") }
                                DropdownMenu(expanded = statusMenuExpanded, onDismissRequest = { statusMenuExpanded = false }) {
                                    AttendanceStatus.values().forEach { status ->
                                        DropdownMenuItem(text = { Text(status.label) }, onClick = {
                                            statuses[entry.learner.id] = status
                                            statusMenuExpanded = false
                                        })
                                    }
                                }
                            }
                            androidx.compose.material3.TextButton(onClick = {
                                historyExpanded = !historyExpanded
                                if (historyExpanded) history = loadLearnerHistory(entry.learner.id)
                            }) { Text(if (historyExpanded) "Hide history" else "View history") }
                            if (historyExpanded) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Attendance history", style = MaterialTheme.typography.labelLarge)
                                    if (history.isEmpty()) Text("No saved attendance history yet.", style = MaterialTheme.typography.bodySmall)
                                    else history.take(12).forEach { item ->
                                        Text("${item.date} · ${item.schoolClass} · ${item.status.label}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (history.size > 12) Text("Showing latest 12 of ${history.size} records", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
            message?.let { Text(it, color = if (messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            Button(
                onClick = {
                    val rows = roster.map { entry -> Triple(entry.enrollment.id, entry.learner.id, statuses[entry.learner.id] ?: AttendanceStatus.UNMARKED) }
                    val error = onSave(date, rows)
                    message = error ?: "Attendance saved for $date."
                    messageIsError = error != null
                    if (error == null) {
                        summaries = loadSummaries()
                        monthlySummaries = loadMonthlySummaries()
                    }
                },
                enabled = roster.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save attendance") }
        }
    }
}
