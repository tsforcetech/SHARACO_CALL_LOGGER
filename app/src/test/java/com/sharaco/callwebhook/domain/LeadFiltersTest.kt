package com.sharaco.callwebhook.domain
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
class LeadFiltersTest {
    private val zone = ZoneId.of("Asia/Dubai")
    private fun at(value: String) = ZonedDateTime.parse(value).toInstant().toEpochMilli()
    @Test fun inclusiveDatesInCompanyZone() {
        val filters = mapOf("from" to "2026-11-27", "to" to "2026-11-27")
        assertTrue(matchesLeadFilters(mapOf("createdAt" to at("2026-11-26T20:00:00Z")), filters, zone))
        assertTrue(matchesLeadFilters(mapOf("createdAt" to at("2026-11-27T19:59:59Z")), filters, zone))
        assertFalse(matchesLeadFilters(mapOf("createdAt" to at("2026-11-27T20:00:00Z")), filters, zone))
        assertFalse(matchesLeadFilters(emptyMap(), filters, zone))
        assertFalse(matchesLeadFilters(mapOf("createdAt" to at("2026-11-27T12:00:00Z")), filters + ("dateField" to "lastContactAt"), zone))
    }
    @Test fun combinedFiltersAndMissingFields() {
        val row = mapOf("status" to "interested", "tags" to listOf("vip"), "companyName" to "Acme")
        assertTrue(matchesLeadFilters(row, mapOf("status" to "interested", "tags" to "vip"), zone))
        assertFalse(matchesLeadFilters(row, mapOf("status" to "busy", "tags" to "vip"), zone))
        assertTrue(matchesLeadFilters(emptyMap(), mapOf("assignedTo" to "__none__", "tags" to "__none__"), zone))
        assertTrue(matchesLeadFilters(row, emptyMap(), zone))
    }
    @Test fun followUpAndAvailability() {
        val now = at("2026-11-27T12:00:00Z")
        assertTrue(matchesLeadFilters(mapOf("nextFollowUpAt" to now - 1), mapOf("followUp" to "overdue"), zone, now))
        assertFalse(matchesLeadFilters(mapOf("nextFollowUpAt" to now), mapOf("followUp" to "overdue"), zone, now))
        assertTrue(matchesLeadFilters(mapOf("nextFollowUpAt" to now), mapOf("followUp" to "upcoming"), zone, now))
        assertFalse(matchesLeadFilters(mapOf("doNotCall" to true), mapOf("availability" to "active"), zone, now))
    }
}
