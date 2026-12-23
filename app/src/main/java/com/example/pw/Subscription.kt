package com.example.pw

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

data class Subscription(
    val id: String? = null,
    val name: String = "",
    val account: String = "",
    val amount: String = "",
    val dueDate: String = "",   // e.g. "August 14th" or "14th"
    val period: String = "",    // "monthly" or "annual"
    val month: String = "",     // Month dropdown selection
    val calendarDate: String = "", // Full date from calendar grid
    val memo: String = "",
    val isActive: Boolean = true,
    val payments: Map<String, SubscriptionPaymentRecord> = emptyMap()
)

const val UNASSIGNED_SUBSCRIPTION_ACCOUNT = "Unassigned"

data class SubscriptionAccountGroup(
    val account: String,
    val subscriptions: List<Subscription>
)

fun subscriptionAccountName(subscription: Subscription): String =
    subscription.account.trim().ifEmpty { UNASSIGNED_SUBSCRIPTION_ACCOUNT }

fun subscriptionAccountNames(subscriptions: List<Subscription>): List<String> =
    subscriptions.map(::subscriptionAccountName).distinct()
        .sortedWith(compareBy<String> { it.lowercase(Locale.ROOT) }.thenBy { it })

fun groupSubscriptionsByAccount(subscriptions: List<Subscription>): List<SubscriptionAccountGroup> {
    val grouped = subscriptions.groupBy(::subscriptionAccountName)
    return subscriptionAccountNames(subscriptions).map { account ->
        SubscriptionAccountGroup(account, grouped[account].orEmpty())
    }
}

fun filterSubscriptionsByAccount(
    subscriptions: List<Subscription>,
    account: String?
): List<Subscription> = if (account == null) subscriptions else subscriptions.filter {
    subscriptionAccountName(it) == account
}

private fun parseSubscriptionAmount(amount: String): BigDecimal? =
    amount.replace(Regex("[^0-9.]"), "").toBigDecimalOrNull()

private fun formatSubscriptionMoney(amount: BigDecimal): String =
    "\$" + amount.setScale(2, RoundingMode.HALF_UP).toPlainString()

fun formatSubscriptionAmount(amount: String): String =
    parseSubscriptionAmount(amount)?.let(::formatSubscriptionMoney) ?: "—"

fun calculateAccountTotal(subscriptions: List<Subscription>): String = formatSubscriptionMoney(
    subscriptions.fold(BigDecimal.ZERO) { total, sub -> total + (parseSubscriptionAmount(sub.amount) ?: BigDecimal.ZERO) }
)

fun getOrdinal(n: String): String {
    val i = n.toIntOrNull() ?: return ""
    return when {
        i in 11..13 -> "th"
        i % 10 == 1 -> "st"
        i % 10 == 2 -> "nd"
        i % 10 == 3 -> "rd"
        else -> "th"
    }
}

fun List<Subscription>.sortByDueDate(): List<Subscription> {
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    
    return this.sortedWith(compareBy({ 
        when (it.period.lowercase().replace("_", " ")) {
            "annual" -> 2
            "every two months" -> 1
            else -> 0 // Monthly and others at the top
        }
    }, {
        val periodLower = it.period.lowercase().replace("_", " ")
        if (periodLower == "annual" || periodLower == "every two months") {
            val monthName = it.dueDate.split(" ").firstOrNull()
            months.indexOfFirst { m -> m.equals(monthName, ignoreCase = true) }.takeIf { idx -> idx != -1 } ?: 99
        } else {
            -1
        }
    }, {
        val digitRegex = Regex("(\\d+)")
        digitRegex.find(it.dueDate)?.value?.toInt() ?: 99
    }, { 
        it.name.lowercase() 
    }))
}
