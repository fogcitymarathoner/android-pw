package com.example.pw

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class SubscriptionCalendarDataTest {
    private fun date(year: Int, month: Int, day: Int): Calendar = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, day)
    }

    @Test
    fun oneSubscriptionProducesSeparateMonthlyEntries() {
        val sub = Subscription(id = "1", name = "Music", dueDate = "15th", period = "monthly")
        val january = subscriptionCalendarEntriesForDate(listOf(sub), date(2026, 1, 15)).single()
        val february = subscriptionCalendarEntriesForDate(listOf(sub), date(2026, 2, 15)).single()
        assertEquals(january.subscription, february.subscription)
        assertEquals("2026-01-15", january.dateKey)
        assertEquals("2026-02", february.periodKey)
        assertTrue(subscriptionCalendarEntriesForDate(listOf(sub), date(2026, 2, 14)).isEmpty())
    }

    @Test
    fun matchesTauriPeriodsAndClampsShortMonths() {
        val annual = Subscription(dueDate = "March 10th", period = "annual")
        val alternate = Subscription(dueDate = "November 1st", period = "every_two_months")
        val monthEnd = Subscription(dueDate = "31st", period = "monthly")
        val exact = Subscription(dueDate = "2026-03-10", period = "monthly")
        assertEquals(Calendar.MARCH, subscriptionDueMonth(exact.dueDate))
        assertEquals(10, subscriptionDueDay("3/10/2026"))
        assertEquals(2, subscriptionCalendarEntriesForDate(listOf(annual, exact), date(2026, 3, 10)).size)
        assertTrue(subscriptionCalendarEntriesForDate(listOf(annual, exact), date(2026, 4, 10)).isEmpty())
        assertEquals(1, subscriptionCalendarEntriesForDate(listOf(alternate), date(2027, 1, 1)).size)
        assertTrue(subscriptionCalendarEntriesForDate(listOf(alternate), date(2026, 12, 1)).isEmpty())
        val adjusted = subscriptionCalendarEntriesForDate(listOf(monthEnd), date(2026, 2, 28)).single()
        assertTrue(adjusted.adjustedDueDate)
        assertFalse(subscriptionCalendarEntriesForDate(listOf(monthEnd), date(2026, 3, 31)).single().adjustedDueDate)
    }

    @Test
    fun paymentHistoryIsPeriodSpecificAndKeepsOtherRecords() {
        val original = Subscription(amount = "12.50")
        assertFalse(isSubscriptionRecordedForPeriod(original, "2026-01"))
        val january = subscriptionPaymentUpdate(original, "2026-01", true, "2026-01-15T00:00:00Z")
        val february = subscriptionPaymentUpdate(january, "2026-02", true, "2026-02-15T00:00:00Z")
        val undone = subscriptionPaymentUpdate(february, "2026-02", false)
        assertTrue(isSubscriptionRecordedForPeriod(undone, "2026-01"))
        assertFalse(isSubscriptionRecordedForPeriod(undone, "2026-02"))
        assertFalse(isSubscriptionRecordedForPeriod(undone, "2026-03"))
        assertEquals("2026-01-15T00:00:00Z", undone.payments["2026-01"]?.paidAt)
        assertNull(undone.payments["2026-02"]?.paidAt)
    }

    @Test
    fun readsTauriPaymentFormatsAndWritesCanonicalFields() {
        val payments = parseSubscriptionPayments(mapOf(
            "2026-01" to true,
            "2026-02" to mapOf("recorded" to false, "amount" to "9.99", "memo" to "note"),
            "invalid" to true
        ))
        assertEquals(2, payments.size)
        assertTrue(payments.getValue("2026-01").recorded)
        assertEquals("9.99", payments.getValue("2026-02").amount)
        val fields = subscriptionFields(Subscription(period = "every two months", isActive = false))
        assertEquals("every_two_months", fields["period"])
        assertEquals("inactive", fields["status"])
        assertFalse(fields.containsKey("recorded"))
        assertFalse(fields.containsKey("isRecorded"))
    }

    @Test
    fun legacyRecordedFlagMovesToOnePeriodWhenTheRecordIsUpdated() {
        val payments = migrateLegacySubscriptionPayment(emptyMap(), true, "2026-01", "12.50")
        val sub = Subscription(amount = "12.50", payments = payments)
        assertTrue(isSubscriptionRecordedForPeriod(sub, "2026-01"))
        assertFalse(isSubscriptionRecordedForPeriod(sub, "2026-02"))
        val cleanup = subscriptionLegacyCleanupFields(sub, "2026-01")
        assertNull(cleanup["recorded"])
        assertNull(cleanup["isRecorded"])
        assertTrue(cleanup.containsKey("payments/2026-01"))
        assertEquals(payments, migrateLegacySubscriptionPayment(payments, true, "2026-02", "12.50"))
    }

    @Test
    fun groupsOccurrencesByAccount() {
        val entries = subscriptionCalendarEntriesForDate(listOf(
            Subscription(id = "1", account = " Chase ", dueDate = "1st"),
            Subscription(id = "2", account = "Chase", dueDate = "1st"),
            Subscription(id = "3", dueDate = "1st")
        ), date(2026, 1, 1))
        val groups = groupSubscriptionCalendarEntriesByAccount(entries)
        assertEquals(listOf("Chase", "Unassigned"), groups.map { it.account })
        assertEquals(listOf("1", "2"), groups.first().entries.map { it.subscription.id })
    }
}
