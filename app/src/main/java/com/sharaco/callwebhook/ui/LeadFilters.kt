package com.sharaco.callwebhook.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sharaco.callwebhook.domain.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant

@Composable
fun LeadFilterPanel(rows: List<Row>, filters: Map<String, String>, zone: ZoneId, change: (Map<String, String>) -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val count = filters.count { it.key != "dateField" && it.value.isNotBlank() }
    fun set(key: String, value: String) = change(filters + (key to value))
    fun choose(key: String) {
        val initial = runCatching { LocalDate.parse(filters[key]) }.getOrNull() ?: LocalDate.now(zone)
        DatePickerDialog(context, { _, y, m, d -> set(key, LocalDate.of(y, m + 1, d).toString()) }, initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = !expanded }) { Text("Date & advanced filters ($count) ${if (expanded) "▴" else "▾"}") }
            if (expanded) {
                CrmSelect("Date type", filters["dateField"] ?: "createdAt", listOf("createdAt" to "Lead added", "updatedAt" to "Last updated", "lastContactAt" to "Last contacted", "nextFollowUpAt" to "Next follow-up")) { set("dateField", it) }
                OutlinedButton(onClick = { choose("from") }, modifier = Modifier.fillMaxWidth()) { Text("From: ${filters["from"].orEmpty().ifBlank { "Any date" }}") }
                OutlinedButton(onClick = { choose("to") }, modifier = Modifier.fillMaxWidth()) { Text("To: ${filters["to"].orEmpty().ifBlank { "Any date" }}") }
                CrmSelect("Quick dates", "", listOf("" to "Choose range", "all" to "All dates", "today" to "Today", "yesterday" to "Yesterday", "week" to "Last 7 days", "month" to "This month")) { value ->
                    val today = LocalDate.now(zone)
                    val start = when (value) { "yesterday" -> today.minusDays(1); "week" -> today.minusDays(6); "month" -> today.withDayOfMonth(1); else -> today }
                    val end = if (value == "yesterday") start else today
                    change(filters + mapOf("from" to if (value == "all" || value.isBlank()) "" else start.toString(), "to" to if (value == "all" || value.isBlank()) "" else end.toString()))
                }
                if (!filters["from"].isNullOrBlank() && !filters["to"].isNullOrBlank() && filters.getValue("from") > filters.getValue("to")) Text("From date must be on or before To date.", color = MaterialTheme.colorScheme.error)
                Text("Full days in ${zone.id}", style = MaterialTheme.typography.bodySmall)
                listOf("status" to "Call status", "companyName" to "Customer company", "campaignId" to "Campaign", "priority" to "Priority", "source" to "Lead source", "tags" to "Tag", "importBatchId" to "Upload batch").filter { it.first != "source" || rows.any { row -> row.str("source").isNotBlank() } }.forEach { (key, title) ->
                    val values = rows.flatMap { row -> (row[key] as? List<*>)?.map { it.toString() } ?: listOf(row.str(key).ifBlank { if (key == "status") "new" else "" }) }.filter { it.isNotBlank() }.distinct().sorted()
                    val options = listOf("" to "All") + (if (key == "status") emptyList() else listOf("__none__" to "Not set")) + values.map { value -> value to if (key == "importBatchId") {
                        val stamp = rows.firstOrNull { it.str(key) == value }?.num("importStartedAt") ?: 0L
                        "${Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate()} · ${value.takeLast(6)}"
                    } else value.replace('_', ' ') }
                    CrmSelect(title, filters[key].orEmpty(), options) { set(key, it) }
                }
                CrmSelect("Follow-up", filters["followUp"].orEmpty(), listOf("" to "All", "none" to "Not scheduled", "scheduled" to "Scheduled", "overdue" to "Overdue now", "today" to "Due today", "upcoming" to "Upcoming")) { set("followUp", it) }
                CrmSelect("Availability", filters["availability"].orEmpty(), listOf("" to "All", "active" to "Open for calling", "terminal" to "Closed / terminal", "doNotCall" to "Do not call")) { set("availability", it) }
            }
            if (count > 0) TextButton(onClick = { change(emptyMap()) }) { Text("Reset date & advanced filters") }
        }
    }
}
