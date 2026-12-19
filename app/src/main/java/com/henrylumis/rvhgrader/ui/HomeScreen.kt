package com.henrylumis.rvhgrader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.henrylumis.rvhgrader.model.SchoolClass
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class HomeLearnerSummary(val learnerId: String, val fullName: String, val admissionNumber: String?, val schoolClass: SchoolClass)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    schoolName: String,
    academicYear: Int,
    learnerCount: Int,
    classCounts: Map<SchoolClass, Int>,
    schoolLearners: List<HomeLearnerSummary>,
    onClassSelected: (SchoolClass) -> Unit,
    onLearnerSelected: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onEnrollLearners: () -> Unit,
    onEnterMarks: () -> Unit,
    onBulkMarks: () -> Unit,
    onAttendance: () -> Unit,
    onResults: () -> Unit,
    onAnalytics: () -> Unit,
    onHistory: () -> Unit,
    onImport: () -> Unit,
    onSettings: () -> Unit,
    onBackup: () -> Unit
) {
    var learnerSearch by remember { mutableStateOf("") }
    var showAllClasses by remember { mutableStateOf(false) }
    var showAllLearnerMatches by remember { mutableStateOf(false) }
    var showDirectory by remember { mutableStateOf(false) }
    var directoryClassMenu by remember { mutableStateOf(false) }
    var directoryClassFilter by remember { mutableStateOf<SchoolClass?>(null) }
    var directorySearch by remember { mutableStateOf("") }
    var directoryExactAdmissionFilter by remember { mutableStateOf<String?>(null) }
    var directoryLearnerIdFilter by remember { mutableStateOf<String?>(null) }
    var directorySortMenu by remember { mutableStateOf(false) }
    var directorySortMode by remember { mutableStateOf(0) }
    var showDuplicateAdmissionDetails by remember { mutableStateOf(false) }
    var showMissingAdmissionDetails by remember { mutableStateOf(false) }
    val duplicateAdmissionGroups = remember(schoolLearners) {
        schoolLearners.filter { !it.admissionNumber.isNullOrBlank() }
            .groupBy { it.admissionNumber!!.trim().lowercase() }
            .filterValues { it.size > 1 }
            .toSortedMap()
    }
    val duplicateAdmissionNumberCount = duplicateAdmissionGroups.size
    val learnersWithDuplicateAdmission = remember(duplicateAdmissionGroups) {
        duplicateAdmissionGroups.values.sumOf { it.size }
    }
    val populatedClasses = SchoolClass.values().filter { (classCounts[it] ?: 0) > 0 }
    val visibleClasses = if (showAllClasses || populatedClasses.isEmpty()) SchoolClass.values().toList() else populatedClasses
    val matchingLearners = remember(learnerSearch, schoolLearners) {
        val query = learnerSearch.trim().lowercase()
        if (query.isBlank()) emptyList() else schoolLearners
            .filter {
                it.fullName.lowercase().contains(query) || it.admissionNumber.orEmpty().lowercase().contains(query)
            }
            .sortedWith(compareBy<HomeLearnerSummary> {
                val name = it.fullName.trim().lowercase()
                val admission = it.admissionNumber.orEmpty().trim().lowercase()
                when {
                    admission == query || name == query -> 0
                    admission.startsWith(query) || name.startsWith(query) -> 1
                    else -> 2
                }
            }.thenBy { it.fullName.lowercase() })
    }
                        val directoryLearners = remember(schoolLearners, directoryClassFilter, directorySearch, directoryExactAdmissionFilter, directoryLearnerIdFilter, directorySortMode) {
                            val query = directorySearch.trim()
                            schoolLearners.filter { learner ->
                                (directoryClassFilter == null || learner.schoolClass == directoryClassFilter) &&
                                    (directoryLearnerIdFilter?.let { it == learner.learnerId } ?: true) &&
                                    (directoryExactAdmissionFilter?.let { exact ->
                                        learner.admissionNumber?.trim()?.equals(exact, ignoreCase = true) == true
                                    } ?: (query.isBlank() || learner.fullName.contains(query, ignoreCase = true) ||
                                        learner.admissionNumber.orEmpty().contains(query, ignoreCase = true)))
                            }.sortedWith(
                                when (directorySortMode) {
                                    1 -> compareBy<HomeLearnerSummary> { it.schoolClass.ordinal }
                                        .thenBy { it.fullName.trim().lowercase() }
                                    2 -> Comparator<HomeLearnerSummary> { left, right ->
                                        val leftBlank = left.admissionNumber.isNullOrBlank()
                                        val rightBlank = right.admissionNumber.isNullOrBlank()
                                        when {
                                            leftBlank != rightBlank -> if (leftBlank) 1 else -1
                                            !leftBlank -> compareAdmissionNumbers(
                                                left.admissionNumber.orEmpty().trim(),
                                                right.admissionNumber.orEmpty().trim()
                                            ).takeIf { it != 0 } ?: left.fullName.trim().compareTo(right.fullName.trim(), ignoreCase = true)
                                            else -> left.fullName.trim().compareTo(right.fullName.trim(), ignoreCase = true)
                                        }
                                    }
                                    else -> compareBy<HomeLearnerSummary> { it.fullName.trim().lowercase() }
                                }
                            )
                        }
    val actions = listOf(
        HomeAction("Class mark entry", "Enter marks across the class", Icons.Filled.Assignment, onBulkMarks),
        HomeAction("Attendance", "Record daily class attendance", Icons.Filled.Groups, onAttendance),
        HomeAction("Class results", "Review results and completion", Icons.Filled.QueryStats, onResults),
        HomeAction("Performance", "Explore subject and class trends", Icons.Filled.QueryStats, onAnalytics),
        HomeAction("Academic history", "Find previous learner records", Icons.Filled.History, onHistory),
        HomeAction("Import results", "Review a CSV or Excel file", Icons.Filled.ImportExport, onImport),
        HomeAction("School settings", "Subjects, grading and setup", Icons.Filled.Settings, onSettings),
        HomeAction("Backup & restore", "Protect your school records", Icons.Filled.Backup, onBackup)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("RVH EDU", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("SCHOOL MANAGEMENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onOpenMenu) { Icon(Icons.Filled.Menu, contentDescription = "Open navigation") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.fillMaxWidth().padding(22.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text("OFFLINE WORKSPACE", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(15.dp))
                        Text(
                            if (schoolName.isBlank()) "Your school, organised." else schoolName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(5.dp))
                        Text("A clearer way to manage learners, assessments and results.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f))
                        Spacer(Modifier.height(22.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricPanel("$learnerCount", "Learners in school", Modifier.weight(1f))
                            MetricPanel(academicYear.toString(), "Academic year", Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onEnrollLearners, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(7.dp))
                        Text("Enroll learners")
                    }
                    FilledTonalButton(onClick = onEnterMarks, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(7.dp))
                        Text("Enter marks")
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Find a learner", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = learnerSearch,
                        onValueChange = { learnerSearch = it; showAllLearnerMatches = false },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search school-wide by name or admission number") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = { if (learnerSearch.isNotEmpty()) TextButton(onClick = { learnerSearch = "" }) { Text("Clear") } }
                    )
                    if (learnerSearch.isNotBlank()) {
                        if (matchingLearners.isEmpty()) {
                            Text("No learners match this search.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(
                                if (matchingLearners.size > 8 && !showAllLearnerMatches) "${matchingLearners.size} matches · showing the first 8; refine your search"
                                else "${matchingLearners.size} match${if (matchingLearners.size == 1) "" else "es"} · tap a learner to open their profile",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            (if (showAllLearnerMatches) matchingLearners else matchingLearners.take(8)).forEach { learner ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { onLearnerSelected(learner.learnerId) },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(learner.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(buildString { append(learner.schoolClass.displayName); learner.admissionNumber?.takeIf { it.isNotBlank() }?.let { append(" · "); append(it) } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Filled.ChevronRight, contentDescription = "Open ${learner.fullName} profile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (matchingLearners.size > 8) {
                                TextButton(onClick = { showAllLearnerMatches = !showAllLearnerMatches }) {
                                    Text(if (showAllLearnerMatches) "Show first 8" else "Show all ${matchingLearners.size} matches")
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("School-wide directory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("${schoolLearners.size} learners · browse without searching", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { showDirectory = !showDirectory }) {
                            Text(if (showDirectory) "Hide directory" else "Browse all")
                        }
                    }
                }
            }
            if (showDirectory) {
                item {
                    OutlinedTextField(
                        value = directorySearch,
                        onValueChange = { directorySearch = it; directoryExactAdmissionFilter = null; directoryLearnerIdFilter = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search directory by name or admission number") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (directorySearch.isNotEmpty()) TextButton(onClick = { directorySearch = ""; directoryExactAdmissionFilter = null; directoryLearnerIdFilter = null }) { Text("Clear") }
                        }
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            OutlinedButton(onClick = { directoryClassMenu = true }) {
                                Text(directoryClassFilter?.displayName ?: "All classes")
                            }
                            DropdownMenu(expanded = directoryClassMenu, onDismissRequest = { directoryClassMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("All classes · ${schoolLearners.size}") },
                                    onClick = { directoryClassFilter = null; directoryLearnerIdFilter = null; directoryClassMenu = false }
                                )
                                SchoolClass.values().forEach { cls ->
                                    DropdownMenuItem(
                                        text = { Text("${cls.displayName} · ${schoolLearners.count { it.schoolClass == cls }}") },
                                        onClick = { directoryClassFilter = cls; directoryLearnerIdFilter = null; directoryClassMenu = false }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box {
                            OutlinedButton(onClick = { directorySortMenu = true }) {
                                Text("Sort: ${when (directorySortMode) { 1 -> "class"; 2 -> "admission"; else -> "name" }}")
                            }
                            DropdownMenu(expanded = directorySortMenu, onDismissRequest = { directorySortMenu = false }) {
                                DropdownMenuItem(text = { Text("Name A–Z") }, onClick = { directorySortMode = 0; directorySortMenu = false })
                                DropdownMenuItem(text = { Text("Class, then name") }, onClick = { directorySortMode = 1; directorySortMenu = false })
                                DropdownMenuItem(text = { Text("Admission number") }, onClick = { directorySortMode = 2; directorySortMenu = false })
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (directoryClassFilter != null || directorySearch.isNotBlank() || directoryExactAdmissionFilter != null || directoryLearnerIdFilter != null || directorySortMode != 0) {
                            TextButton(onClick = { directoryClassFilter = null; directorySearch = ""; directoryExactAdmissionFilter = null; directoryLearnerIdFilter = null; directorySortMode = 0 }) {
                                Text("Reset directory")
                            }
                        }
                    }
                    Text("${directoryLearners.size} learners", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (duplicateAdmissionNumberCount > 0) {
                        Text(
                            "$duplicateAdmissionNumberCount admission number${if (duplicateAdmissionNumberCount == 1) "" else "s"} used more than once · $learnersWithDuplicateAdmission learners affected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = { showDuplicateAdmissionDetails = !showDuplicateAdmissionDetails }) {
                            Text(if (showDuplicateAdmissionDetails) "Hide duplicate details" else "Review duplicate details")
                        }
                        if (showDuplicateAdmissionDetails) {
                            duplicateAdmissionGroups.forEach { (admissionNumber, learners) ->
                                Column(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Admission number: ${learners.first().admissionNumber?.trim().orEmpty()}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                                    learners.forEach { learner ->
                                        Text("• ${learner.fullName} · ${learner.schoolClass.displayName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(
                                        onClick = {
                                            showDirectory = true
                                            directoryClassFilter = null
                                            directorySearch = learners.first().admissionNumber?.trim().orEmpty()
                                            directoryExactAdmissionFilter = admissionNumber
                                            directorySortMode = 2
                                        }
                                    ) {
                                        Text("Show matching learners in directory")
                                    }
                                }
                            }
                        }
                    }
                    val learnersWithoutAdmission = schoolLearners.filter { it.admissionNumber.isNullOrBlank() }
                    if (learnersWithoutAdmission.isNotEmpty()) {
                        Text(
                            "${learnersWithoutAdmission.size} learner${if (learnersWithoutAdmission.size == 1) "" else "s"} without an admission number",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showMissingAdmissionDetails = !showMissingAdmissionDetails }) {
                            Text(if (showMissingAdmissionDetails) "Hide learners without admission numbers" else "Review missing admission numbers")
                        }
                        if (showMissingAdmissionDetails) {
                            learnersWithoutAdmission.sortedWith(compareBy({ it.schoolClass.ordinal }, { it.fullName.lowercase() })).forEach { learner ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${learner.fullName} · ${learner.schoolClass.displayName}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = {
                                        showDirectory = true
                                        directoryClassFilter = learner.schoolClass
                                        directorySearch = ""
                                        directoryExactAdmissionFilter = null
                                        directoryLearnerIdFilter = learner.learnerId
                                        directorySortMode = 0
                                    }) { Text("Find") }
                                }
                            }
                        }
                    }
                }
                if (directoryLearners.isEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (directorySearch.isBlank()) "No learners in this class yet." else "No learners match this search.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (directoryClassFilter != null || directorySearch.isNotBlank() || directoryExactAdmissionFilter != null || directoryLearnerIdFilter != null || directorySortMode != 0) {
                                TextButton(onClick = { directoryClassFilter = null; directorySearch = ""; directoryExactAdmissionFilter = null; directoryLearnerIdFilter = null; directorySortMode = 0 }) {
                                    Text("Reset filters and show all learners")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(directoryLearners, key = { _, learner -> "directory-${learner.learnerId}" }) { index, learner ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (directorySortMode == 1 && (index == 0 || directoryLearners[index - 1].schoolClass != learner.schoolClass)) {
                                Text(
                                    "${learner.schoolClass.displayName} · ${directoryLearners.count { it.schoolClass == learner.schoolClass }} learners",
                                    modifier = Modifier.fillMaxWidth().padding(top = if (index == 0) 4.dp else 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Card(
                            modifier = Modifier.fillMaxWidth().clickable { onLearnerSelected(learner.learnerId) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(learner.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(buildString {
                                        append(learner.schoolClass.displayName)
                                        learner.admissionNumber?.takeIf { it.isNotBlank() }?.let { append(" · "); append(it) }
                                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Open ${learner.fullName} profile", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Browse by class", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showAllClasses = !showAllClasses }) {
                            Text(if (showAllClasses) "Show populated" else "Show all")
                        }
                    }
                    Text(
                        if (showAllClasses || populatedClasses.isEmpty()) "Open any class roster. Counts cover this school and academic year."
                        else "Showing classes with learners. Use Show all to include empty classes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(visibleClasses.size) { index ->
                val schoolClass = visibleClasses[index]
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onClassSelected(schoolClass) },
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(schoolClass.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${classCounts[schoolClass] ?: 0} learners", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Open ${schoolClass.displayName}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Quick actions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Common school tasks", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            itemsInRows(actions)
            item {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("RVH EDU", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("In dedication to Hellen", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}


private fun compareAdmissionNumbers(left: String, right: String): Int {
    val tokenPattern = Regex("\\d+|\\D+")
    val leftParts = tokenPattern.findAll(left).map { it.value }.toList()
    val rightParts = tokenPattern.findAll(right).map { it.value }.toList()
    for (index in 0 until minOf(leftParts.size, rightParts.size)) {
        val a = leftParts[index]
        val b = rightParts[index]
        val comparison = if (a.first().isDigit() && b.first().isDigit()) {
            val normalizedA = a.trimStart('0').ifEmpty { "0" }
            val normalizedB = b.trimStart('0').ifEmpty { "0" }
            normalizedA.length.compareTo(normalizedB.length).takeIf { it != 0 }
                ?: normalizedA.compareTo(normalizedB).takeIf { it != 0 }
                ?: a.length.compareTo(b.length)
        } else {
            a.compareTo(b, ignoreCase = true)
        }
        if (comparison != 0) return comparison
    }
    return leftParts.size.compareTo(rightParts.size)
}

private data class HomeAction(val title: String, val description: String, val icon: ImageVector, val onClick: () -> Unit)

private fun androidx.compose.foundation.lazy.LazyListScope.itemsInRows(actions: List<HomeAction>) {
    items(actions.size / 2 + actions.size % 2, key = { rowIndex -> rowIndex }) { rowIndex ->
        val firstIndex = rowIndex * 2
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeActionCard(actions[firstIndex], Modifier.weight(1f))
            if (firstIndex + 1 < actions.size) {
                HomeActionCard(actions[firstIndex + 1], Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricPanel(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f))
        }
    }
}

@Composable
private fun HomeActionCard(action: HomeAction, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.height(154.dp).clickable(onClick = action.onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.size(38.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            Text(action.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            Text(action.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}
