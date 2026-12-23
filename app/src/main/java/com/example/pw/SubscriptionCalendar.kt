package com.example.pw

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun SubscriptionCalendarView(
    subscriptions: List<Subscription>,
    accountOptions: List<String>,
    selectedAccount: String?,
    onAccountSelected: (String?) -> Unit,
    onViewItem: (SubscriptionCalendarEntry) -> Unit,
    onEditItem: (SubscriptionCalendarEntry) -> Unit,
    onDeleteItem: (SubscriptionCalendarEntry) -> Unit,
    onSelectDate: (Calendar) -> Unit,
    onToggleRecorded: (SubscriptionCalendarEntry) -> Unit = {}
) {
    var calendarState by remember { mutableStateOf(Calendar.getInstance()) }
    var calendarMode by remember { mutableStateOf("month") }
    var accountMenuOpen by remember { mutableStateOf(false) }
    val locale = remember { Locale.getDefault() }

    fun moveCalendar(direction: Int) {
        val next = calendarState.clone() as Calendar
        when (calendarMode) {
            "month" -> next.add(Calendar.MONTH, direction)
            "week" -> next.add(Calendar.WEEK_OF_YEAR, direction)
            else -> next.add(Calendar.DAY_OF_YEAR, direction)
        }
        calendarState = next
    }

    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf("month" to "Month", "week" to "Week", "day" to "Day").forEach { (mode, label) ->
                FilterChip(
                    selected = calendarMode == mode,
                    onClick = { calendarMode = mode },
                    label = { Text(label) },
                    modifier = Modifier.padding(horizontal = 4.dp).testTag("btn_cal_mode_$mode")
                )
            }
        }

        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { moveCalendar(-1) }) { Icon(Icons.Default.ChevronLeft, "Prev") }
                    val title = when (calendarMode) {
                        "month" -> SimpleDateFormat("MMMM yyyy", locale).format(calendarState.time)
                        "week" -> {
                            val start = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
                            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
                            "${SimpleDateFormat("MMM d", locale).format(start.time)} - ${SimpleDateFormat("MMM d, yyyy", locale).format(end.time)}"
                        }
                        else -> SimpleDateFormat("EEEE, MMM d, yyyy", locale).format(calendarState.time)
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).testTag("text_cal_header_title"), textAlign = TextAlign.Center)
                    IconButton(onClick = { moveCalendar(1) }) { Icon(Icons.Default.ChevronRight, "Next") }
                }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { accountMenuOpen = true },
                        modifier = Modifier.fillMaxWidth().testTag("btn_sub_account_filter")
                    ) {
                        Text(selectedAccount?.let { "Account · $it" } ?: "All Accounts (Many-to-One)",
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = accountMenuOpen, onDismissRequest = { accountMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("All Accounts (Many-to-One)") },
                            onClick = { onAccountSelected(null); accountMenuOpen = false },
                            modifier = Modifier.testTag("sub_account_filter_all")
                        )
                        accountOptions.forEach { account ->
                            DropdownMenuItem(
                                text = { Text("🏦 $account") },
                                onClick = { onAccountSelected(account); accountMenuOpen = false },
                                modifier = Modifier.testTag("sub_account_filter_$account")
                            )
                        }
                    }
                }
            }
        }

        when (calendarMode) {
            "month" -> {
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { day ->
                        Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                val first = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
                val days = remember(calendarState) {
                    buildList<Int?> {
                        repeat(first.get(Calendar.DAY_OF_WEEK) - 1) { add(null) }
                        for (day in 1..daysInMonth) add(day)
                        while (size % 7 != 0) add(null)
                    }
                }
                val subscriptionsByDay = remember(calendarState, subscriptions) {
                    (1..daysInMonth).associateWith { day ->
                        val date = (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                        groupSubscriptionCalendarEntriesByAccount(subscriptionCalendarEntriesForDate(subscriptions, date))
                    }
                }
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    days.chunked(7).forEach { week ->
                        val neededHeight = week.filterNotNull().maxOfOrNull { day ->
                            val groups = subscriptionsByDay[day].orEmpty()
                            24 + groups.size * 14 + groups.sumOf { it.entries.size } * 30
                        } ?: 0
                        Row(modifier = Modifier.fillMaxWidth().height(maxOf(120, neededHeight).dp)) {
                            week.forEach { day ->
                                val date = day?.let { (first.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, it) } }
                                Column(
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                        .border(0.2.dp, Color.LightGray)
                                        .background(if (day != null && isToday(day, calendarState)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f) else Color.Transparent)
                                        .then(if (date != null) Modifier.clickable { onSelectDate(date) }.testTag("sub_calendar_day_$day") else Modifier)
                                        .padding(2.dp)
                                ) {
                                    if (date != null) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("$day", style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isToday(day, calendarState)) FontWeight.Bold else FontWeight.Normal)
                                        }
                                        subscriptionsByDay[day].orEmpty().forEach { group ->
                                            CalendarAccountPreview(group, true, onEditItem, onToggleRecorded)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "week" -> {
                val start = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
                Row(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    repeat(7) { offset ->
                        val date = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
                        Column(
                            modifier = Modifier.width(120.dp).fillMaxHeight().border(0.2.dp, Color.LightGray)
                                .verticalScroll(rememberScrollState()).padding(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectDate(date) },
                                color = if (isToday(date.get(Calendar.DAY_OF_MONTH), date)) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(SimpleDateFormat("EEE d", locale).format(date.time), modifier = Modifier.padding(6.dp), textAlign = TextAlign.Center)
                            }
                            groupSubscriptionCalendarEntriesByAccount(subscriptionCalendarEntriesForDate(subscriptions, date)).forEach { group ->
                                CalendarAccountPreview(group, false, onEditItem, onToggleRecorded)
                            }
                        }
                    }
                }
            }
            else -> {
                val dayEntries = subscriptionCalendarEntriesForDate(subscriptions, calendarState)
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    if (dayEntries.isEmpty()) {
                        Text("No subscriptions due on this date.", modifier = Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        groupSubscriptionCalendarEntriesByAccount(dayEntries).forEach { group ->
                            SubscriptionAccountCard(group, onEditItem, onToggleRecorded, onViewItem, onDeleteItem)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarAccountPreview(
    group: SubscriptionCalendarAccountGroup,
    compact: Boolean,
    onEditItem: (SubscriptionCalendarEntry) -> Unit,
    onToggleRecorded: (SubscriptionCalendarEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text("🏦 ${group.account}", fontSize = if (compact) 8.sp else 11.sp,
            lineHeight = if (compact) 10.sp else 14.sp,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        group.entries.forEach { entry ->
            val sub = entry.subscription
            val background = when {
                entry.isRecorded -> RecordedCalendarColor
                !sub.isActive -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val foreground = if (entry.isRecorded) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
            Surface(
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
                    .then(if (compact) Modifier else Modifier.clickable { onEditItem(entry) }),
                color = background, shape = RoundedCornerShape(3.dp)
            ) {
                Column(modifier = Modifier.padding(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sub.name + if (entry.adjustedDueDate) "*" else "", modifier = Modifier.weight(1f), fontSize = if (compact) 8.sp else 11.sp,
                            lineHeight = if (compact) 10.sp else 14.sp,
                            color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Icon(
                            if (entry.isRecorded) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Toggle recorded for ${sub.name}",
                            tint = foreground, modifier = Modifier.size(if (compact) 12.dp else 16.dp)
                                .then(if (compact) Modifier else Modifier.clickable { onToggleRecorded(entry) })
                        )
                    }
                    Text(formatSubscriptionAmount(sub.amount), fontSize = if (compact) 8.sp else 10.sp,
                        lineHeight = if (compact) 10.sp else 13.sp,
                        color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
