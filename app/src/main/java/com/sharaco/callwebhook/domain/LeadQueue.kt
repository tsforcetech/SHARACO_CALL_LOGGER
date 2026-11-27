package com.sharaco.callwebhook.domain

fun pendingLead(row: Row) = !row.flag("deleted") && !row.flag("terminal") && !row.flag("doNotCall") && row.str("lastAttemptId").isBlank() && row.num("lastContactAt") == 0L && row.str("status") in listOf("", "new")

/** Input timestamps are normalized to milliseconds by the Firestore adapter. */
fun orderedLeads(rows: List<Row>): List<Row> = rows.sortedWith(
    compareByDescending<Row> { it.num("createdAt").takeIf { n -> n > 0 } ?: it.num("importStartedAt") }
        .thenBy { it.str("importBatchId") }.thenByDescending { it.num("importRow") }.thenBy { it.str("id") }
)
