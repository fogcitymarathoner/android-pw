package com.example.pw

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class SubscriptionPaymentRecord(
    val recorded: Boolean = false,
    val amount: String? = null,
    val paidAt: String? = null,
    val memo: String? = null
)

data class SubscriptionCalendarEntry(
    val subscription: Subscription,
    val dateKey: String,
    val adjustedDueDate: Boolean = false
) {
    val periodKey: String get() = dateKey.substring(0, 7)
    val isRecorded: Boolean get() = isSubscriptionRecordedForPeriod(subscription, periodKey)
}

data class SubscriptionCalendarAccountGroup(
    val account: String,
    val entries: List<SubscriptionCalendarEntry>
)

private val subscriptionMonths = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)
private val paymentPeriodPattern = Regex("\\d{4}-(0[1-9]|1[0-2])")
private val dueDayPattern = Regex("\\d+")
private val isoDueDatePattern = Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$")
private val usDueDatePattern = Regex("^(\\d{1,2})/(\\d{1,2})/(\\d{4})$")

fun subscriptionPeriodValue(period: String): String = when (period.trim().lowercase(Locale.ROOT).replace('_', ' ').replace('-', ' ')) {
    "annual" -> "annual"
    "every two months" -> "every_two_months"
    else -> "monthly"
}

fun subscriptionPeriodKey(date: Calendar): String = String.format(
    Locale.ROOT, "%04d-%02d", date.get(Calendar.YEAR), date.get(Calendar.MONTH) + 1
)

private fun subscriptionDateKey(date: Calendar): String = String.format(
    Locale.ROOT, "%s-%02d", subscriptionPeriodKey(date), date.get(Calendar.DAY_OF_MONTH)
)

fun subscriptionBoolean(value: Any?, default: Boolean = false): Boolean = when (value) {
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> when (value.trim().lowercase(Locale.ROOT)) {
        "true", "1" -> true
        "false", "0" -> false
        else -> default
    }
    else -> default
}

fun parseSubscriptionPayments(value: Any?): Map<String, SubscriptionPaymentRecord> {
    val records = value as? Map<*, *> ?: return emptyMap()
    return records.mapNotNull { (rawKey, rawPayment) ->
        val key = rawKey as? String ?: return@mapNotNull null
        if (!paymentPeriodPattern.matches(key)) return@mapNotNull null
        val fields = rawPayment as? Map<*, *>
        val recorded = subscriptionBoolean(if (fields != null) fields["recorded"] else rawPayment)
        if (fields == null && rawPayment == null) return@mapNotNull null
        key to SubscriptionPaymentRecord(
            recorded = recorded,
            amount = fields?.get("amount")?.toString(),
            paidAt = fields?.get("paidAt")?.toString(),
            memo = fields?.get("memo")?.toString()
        )
    }.toMap()
}

fun isSubscriptionRecordedForPeriod(subscription: Subscription, periodKey: String): Boolean =
    subscription.payments[periodKey]?.recorded == true

fun migrateLegacySubscriptionPayment(
    payments: Map<String, SubscriptionPaymentRecord>,
    legacyRecorded: Any?,
    periodKey: String,
    amount: String
): Map<String, SubscriptionPaymentRecord> =
    if (payments.isEmpty() && subscriptionBoolean(legacyRecorded)) {
        mapOf(periodKey to SubscriptionPaymentRecord(recorded = true, amount = amount))
    } else payments

fun subscriptionLegacyCleanupFields(
    subscription: Subscription,
    legacyPeriod: String?
): Map<String, Any?> = buildMap {
    put("recorded", null)
    put("isRecorded", null)
    if (legacyPeriod != null) subscription.payments[legacyPeriod]?.let {
        put("payments/$legacyPeriod", subscriptionPaymentFields(it))
    }
}

fun subscriptionPaymentUpdate(
    subscription: Subscription,
    periodKey: String,
    recorded: Boolean,
    paidAt: String? = if (recorded) subscriptionPaymentTimestamp() else null
): Subscription {
    val previous = subscription.payments[periodKey] ?: SubscriptionPaymentRecord()
    val payment = previous.copy(recorded = recorded, amount = previous.amount ?: subscription.amount, paidAt = paidAt)
    return subscription.copy(payments = subscription.payments + (periodKey to payment))
}

private fun subscriptionPaymentTimestamp(): String = SimpleDateFormat(
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT
).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(java.util.Date())

fun subscriptionFields(subscription: Subscription): Map<String, Any> = mapOf(
    "name" to subscription.name,
    "account" to subscription.account,
    "amount" to subscription.amount,
    "dueDate" to subscription.dueDate,
    "period" to subscriptionPeriodValue(subscription.period),
    "status" to if (subscription.isActive) "active" else "inactive",
    "memo" to subscription.memo,
    "month" to subscription.month,
    "calendarDate" to subscription.calendarDate
)

fun subscriptionPaymentFields(payment: SubscriptionPaymentRecord): Map<String, Any?> = mapOf(
    "recorded" to payment.recorded,
    "amount" to payment.amount,
    "paidAt" to payment.paidAt,
    "memo" to payment.memo
)

fun subscriptionDueMonth(dueDate: String, fallback: String = ""): Int =
    subscriptionExactDueDate(dueDate)?.second?.minus(1)?.takeIf { it in 0..11 }
        ?: subscriptionMonths.indexOfFirst { dueDate.contains(it, ignoreCase = true) }.takeIf { it >= 0 }
        ?: subscriptionMonths.indexOfFirst { fallback.equals(it, ignoreCase = true) }

fun subscriptionExactDueDate(dueDate: String): Triple<Int, Int, Int>? {
    val iso = isoDueDatePattern.matchEntire(dueDate.trim())
    val us = usDueDatePattern.matchEntire(dueDate.trim())
    return if (iso != null) {
        Triple(iso.groupValues[1].toInt(), iso.groupValues[2].toInt(), iso.groupValues[3].toInt())
    } else if (us != null) {
        Triple(us.groupValues[3].toInt(), us.groupValues[1].toInt(), us.groupValues[2].toInt())
    } else null
}

fun subscriptionDueDay(dueDate: String): Int? = subscriptionExactDueDate(dueDate)?.third
    ?: dueDayPattern.find(dueDate)?.value?.toIntOrNull()

fun subscriptionCalendarEntriesForDate(
    subscriptions: List<Subscription>,
    date: Calendar
): List<SubscriptionCalendarEntry> {
    val year = date.get(Calendar.YEAR)
    val month = date.get(Calendar.MONTH)
    val day = date.get(Calendar.DAY_OF_MONTH)
    val lastDay = date.getActualMaximum(Calendar.DAY_OF_MONTH)
    val dateKey = subscriptionDateKey(date)
    return subscriptions.mapNotNull { sub ->
        val due = sub.dueDate.trim()
        val exactDate = subscriptionExactDueDate(due)
        if (exactDate != null) {
            val (dueYear, dueMonth, dueDay) = exactDate
            return@mapNotNull if (dueYear == year && dueMonth == month + 1 && dueDay == day)
                SubscriptionCalendarEntry(sub, dateKey) else null
        }
        val dueDay = subscriptionDueDay(due) ?: return@mapNotNull null
        if (dueDay !in 1..31) return@mapNotNull null
        val anchor = subscriptionDueMonth(due, sub.month)
        val matchesMonth = when (subscriptionPeriodValue(sub.period)) {
            "annual" -> anchor == month
            "every_two_months" -> (month - (anchor.takeIf { it >= 0 } ?: 0) + 12) % 2 == 0
            else -> true
        }
        if (!matchesMonth || day != minOf(dueDay, lastDay)) return@mapNotNull null
        SubscriptionCalendarEntry(sub, dateKey, adjustedDueDate = dueDay > lastDay)
    }
}

fun groupSubscriptionCalendarEntriesByAccount(
    entries: List<SubscriptionCalendarEntry>
): List<SubscriptionCalendarAccountGroup> {
    val grouped = entries.groupBy { subscriptionAccountName(it.subscription) }
    return subscriptionAccountNames(entries.map { it.subscription }).map { account ->
        SubscriptionCalendarAccountGroup(account, grouped[account].orEmpty())
    }
}
