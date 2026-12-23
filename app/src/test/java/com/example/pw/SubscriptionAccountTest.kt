package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionAccountTest {
    private val subscriptions = listOf(
        Subscription(id = "1", name = "Music", account = " Chase ", amount = "$12.50"),
        Subscription(id = "2", name = "Video", account = "Chase", amount = "1,234.56"),
        Subscription(id = "3", name = "Storage", account = "Apple Card", amount = "2.99"),
        Subscription(id = "4", name = "Other", account = "  ", amount = "unknown")
    )

    @Test
    fun groupsTrimmedAccountsAndIncludesUnassigned() {
        assertEquals(listOf("Apple Card", "Chase", "Unassigned"), subscriptionAccountNames(subscriptions))
        val groups = groupSubscriptionsByAccount(subscriptions)
        assertEquals(listOf("1", "2"), groups.first { it.account == "Chase" }.subscriptions.map { it.id })
        assertEquals(listOf("4"), groups.first { it.account == "Unassigned" }.subscriptions.map { it.id })
    }

    @Test
    fun filtersByAccountIncludingUnassignedAndAll() {
        assertEquals(subscriptions, filterSubscriptionsByAccount(subscriptions, null))
        assertEquals(listOf("1", "2"), filterSubscriptionsByAccount(subscriptions, "Chase").map { it.id })
        assertEquals(listOf("4"), filterSubscriptionsByAccount(subscriptions, "Unassigned").map { it.id })
        assertEquals(emptyList<Subscription>(), filterSubscriptionsByAccount(subscriptions, "Missing"))
    }

    @Test
    fun totalsParseCurrencyAndIgnoreInvalidAmounts() {
        assertEquals("$1247.06", calculateAccountTotal(subscriptions.take(2)))
        assertEquals("$1250.05", calculateAccountTotal(subscriptions))
        assertEquals("$0.00", calculateAccountTotal(emptyList()))
        assertEquals("$1234.56", formatSubscriptionAmount("$1,234.56"))
        assertEquals("—", formatSubscriptionAmount("unknown"))
    }
}
