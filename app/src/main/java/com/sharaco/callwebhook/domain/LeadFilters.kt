package com.sharaco.callwebhook.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun matchesLeadFilters(row: Row, filters: Map<String, String>, zone: ZoneId, now: Long = System.currentTimeMillis()): Boolean {
    val from = filters["from"].orEmpty(); val to = filters["to"].orEmpty()
    if (from.isNotBlank() && to.isNotBlank() && from > to) return false
    if (from.isNotBlank() || to.isNotBlank()) {
        val field = filters["dateField"] ?: "createdAt"
        val stamp = row.num(field).takeIf { it > 0 } ?: if (field == "createdAt") row.num("importStartedAt") else 0L
        if (stamp <= 0) return false
        val day = Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate().toString()
        if (from.isNotBlank() && day < from || to.isNotBlank() && day > to) return false
    }
    for ((key, value) in filters) {
        if (value.isBlank() || key in listOf("from", "to", "dateField", "followUp", "availability")) continue
        val raw = row[key]
        val actual = row.str(key).ifBlank { if (key == "status") "new" else "" }
        if (value == "__none__") {
            if (raw is List<*> && raw.isNotEmpty() || raw !is List<*> && actual.isNotBlank()) return false
        } else if (raw is List<*>) { if (value !in raw) return false }
        else if (actual != value) return false
    }
    val due = row.num("nextFollowUpAt")
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    when (filters["followUp"]) {
        "none" -> if (due > 0) return false
        "scheduled" -> if (due <= 0) return false
        "overdue" -> if (due <= 0 || due >= now) return false
        "today" -> if (due < start || due >= end) return false
        "upcoming" -> if (due < now) return false
    }
    when (filters["availability"]) {
        "active" -> if (row.flag("terminal") || row.flag("doNotCall")) return false
        "terminal" -> if (!row.flag("terminal")) return false
        "doNotCall" -> if (!row.flag("doNotCall")) return false
    }
    return true
}
