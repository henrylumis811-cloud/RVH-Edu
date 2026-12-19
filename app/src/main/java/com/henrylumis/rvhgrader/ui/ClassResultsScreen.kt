package com.henrylumis.rvhgrader.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.henrylumis.rvhgrader.core.model.RankedResult
import com.henrylumis.rvhgrader.model.SchoolClass
import com.henrylumis.rvhgrader.model.Term
import com.henrylumis.rvhgrader.model.TermSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassResultsScreen(
    schoolClass: SchoolClass,
    year: Int,
    term: Term,
    section: TermSection,
    results: List<RankedResult>,
    subjectMarks: Map<String, List<com.henrylumis.rvhgrader.core.model.Mark>>,
    learnerNames: Map<String, String>,
    learnerAdmissionNumbers: Map<String, String>,
    onTermChange: (Term) -> Unit,
    onSectionChange: (TermSection) -> Unit,
    onExport: () -> Unit,
    onReportCard: (String) -> Unit,
    onCertificate: (String) -> Unit,
    onBack: () -> Unit
) {
    var learnerSearch by remember { mutableStateOf("") }
    var incompleteOnly by remember { mutableStateOf(false) }
    var completeOnly by remember { mutableStateOf(false) }
    var sortByName by remember { mutableStateOf(false) }
    val visibleResults = remember(results, learnerNames, learnerAdmissionNumbers, learnerSearch, incompleteOnly, completeOnly, sortByName) {
        val query = learnerSearch.trim().lowercase()
        val filtered = results.filter { ranked ->
            (!incompleteOnly || !ranked.result.complete) &&
                (!completeOnly || ranked.result.complete) &&
                (query.isBlank() || (learnerNames[ranked.result.learnerId] ?: "").lowercase().contains(query) || (learnerAdmissionNumbers[ranked.result.learnerId] ?: "").lowercase().contains(query))
        }
        if (sortByName) filtered.sortedBy { (learnerNames[it.result.learnerId] ?: "").lowercase() }
        else filtered
    }

    // Compute the class summary once per result snapshot, not on every unrelated recomposition.
    // A single pass also avoids allocating a second list just to count incomplete learners.
    val (complete, incompleteCount, average) = remember(results) {
        val completeResults = results.filter { it.result.complete }
        val averageValue = if (completeResults.isEmpty()) 0.0
        else completeResults.sumOf { it.result.average } / completeResults.size
        Triple(completeResults, results.size - completeResults.size, averageValue)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text("Class results", fontWeight = FontWeight.SemiBold); Text("ACADEMIC PERFORMANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") } },
                actions = { IconButton(onClick = onExport) { Icon(Icons.Default.FileUpload, contentDescription = "Export results") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(schoolClass.displayName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Academic year $year · ${term.displayName} · ${section.displayName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("ASSESSMENT PERIOD", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Term.entries.forEach { item ->
                                FilterChip(selected = item == term, onClick = { onTermChange(item) }, label = { Text(item.displayName) })
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TermSection.entries.forEach { item ->
                                FilterChip(selected = item == section, onClick = { onSectionChange(item) }, label = { Text(item.displayName) })
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SummaryMetric("LEARNERS", results.size.toString(), Modifier.weight(1f))
                    SummaryMetric("COMPLETE", complete.size.toString(), Modifier.weight(1f))
                    SummaryMetric("CLASS AVG.", if (complete.isEmpty()) "—" else "${"%.1f".format(average)}%", Modifier.weight(1f))
                }
            }
            if (incompleteCount > 0) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Incomplete assessments", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                "${incompleteCount} learner${if (incompleteCount == 1) " has" else "s have"} missing marks and won't be ranked. Each learner's missing subjects are listed on their result row below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Learner results", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Ranked by saved assessment results", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (results.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = learnerSearch,
                        onValueChange = { learnerSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Find learner by name or admission number") },
                        trailingIcon = { if (learnerSearch.isNotEmpty()) TextButton(onClick = { learnerSearch = "" }) { Text("Clear") } }
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = incompleteOnly,
                            onClick = { incompleteOnly = !incompleteOnly; if (incompleteOnly) completeOnly = false },
                            label = { Text(if (incompleteOnly) "Incomplete only" else "Show incomplete only") }
                        )
                        FilterChip(
                            selected = completeOnly,
                            onClick = { completeOnly = !completeOnly; if (completeOnly) incompleteOnly = false },
                            label = { Text(if (completeOnly) "Complete only" else "Show complete only") }
                        )
                        FilterChip(
                            selected = sortByName,
                            onClick = { sortByName = !sortByName },
                            label = { Text(if (sortByName) "Sort: Name" else "Sort: Rank") }
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${visibleResults.size} shown", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (learnerSearch.isNotBlank() || incompleteOnly || completeOnly || sortByName) {
                            TextButton(onClick = {
                                learnerSearch = ""
                                incompleteOnly = false
                                completeOnly = false
                                sortByName = false
                            }) { Text("Reset filters") }
                        }
                    }
                }
            }
            if (results.isEmpty()) {
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("No results yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Saved results for this class and assessment period will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (visibleResults.isEmpty()) {
                item { Text("No learners match the current search and filter.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(visibleResults, key = { it.result.learnerId }, contentType = { "learner-result" }) { ranked ->
                    val result = ranked.result
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = CircleShape, color = if (result.complete) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer) {
                                    Text(
                                        initials(learnerNames[result.learnerId] ?: "Unknown learner"),
                                        modifier = Modifier.padding(11.dp),
                                        color = if (result.complete) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(learnerNames[result.learnerId] ?: "Unknown learner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    learnerAdmissionNumbers[result.learnerId]?.trim()?.takeIf { it.isNotEmpty() }?.let { admissionNumber ->
                                        Text("Admission: $admissionNumber", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(if (result.complete) "${result.total}/${result.maxTotal} total marks" else "Incomplete · ${result.missingSubjects.size} missing subject(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (result.complete) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (ranked.position <= 3) Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.width(18.dp))
                                            Text("#${ranked.position}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        }
                                        Text("${"%.1f".format(result.average)}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                } else Text("Pending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                            val marks = subjectMarks[result.learnerId].orEmpty().sortedBy { it.subjectCode.lowercase() }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    if (result.complete) "SUBJECT MARKS" else "ENTERED MARKS · DRAFT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!result.complete && marks.isNotEmpty()) {
                                    Text(
                                        "These saved marks are provisional and are not included in the official class ranking until the assessment is complete and finalized.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (marks.isEmpty()) {
                                    Text(
                                        "No marks entered yet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    marks.forEach { mark ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(mark.subjectCode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("${mark.mark}/${mark.maxMark}" + (mark.aggregate?.let { " · Agg $it" } ?: ""), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            if (result.complete) {
                                androidx.compose.material3.LinearProgressIndicator(progress = (result.average / 100.0).toFloat().coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (result.graded) "Aggregate ${result.aggregateSum ?: "—"} · Division ${result.division ?: "—"}" else "Assessment complete", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row {
                                        TextButton(onClick = { onReportCard(result.learnerId) }) { Text("Report") }
                                        if (result.graded) TextButton(onClick = { onCertificate(result.learnerId) }) { Text("Certificate") }
                                    }
                                }
                            } else {
                                Text("Missing: ${result.missingSubjects.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "?" }
