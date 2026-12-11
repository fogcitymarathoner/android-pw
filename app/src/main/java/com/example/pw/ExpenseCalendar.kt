package com.example.pw

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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

val RecordedCalendarColor = Color(0xFFD32F2F)

fun expenseMatchesDate(expense: Expense, date: Calendar): Boolean {
    val iso = toIsoDate(date)
    val display = formatDateForDisplay(iso)
    val raw = expense.date
    return raw == iso || raw == display || formatDateForDisplay(raw) == display
}

fun getExpensesForDate(expenses: List<ExpenseWithDetails>, date: Calendar): List<ExpenseWithDetails> {
    return expenses.filter { expenseMatchesDate(it.expense, date) }
}

@Composable
fun DateExpensesModal(
    date: Calendar,
    expenses: List<ExpenseWithDetails>,
    onEditItem: (ExpenseWithDetails) -> Unit,
    onDeleteItem: (Expense) -> Unit,
    onToggleRecorded: (Expense) -> Unit,
    onDismiss: () -> Unit
) {
    val currentLocale = remember { Locale.getDefault() }
    val dateText = SimpleDateFormat("EEEE, MMMM d, yyyy", currentLocale).format(date.time)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("dialog_date_exp_title")
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (expenses.isEmpty()) {
                    Text("No expenses on this date.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    expenses.forEach { item ->
                        ExpenseCard(
                            item = item,
                            onEdit = { onEditItem(item) },
                            onDelete = { onDeleteItem(item.expense) },
                            onToggleRecorded = onToggleRecorded
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_date_exp_modal")) {
                Text("Close")
            }
        }
    )
}

@Composable
fun ExpenseCalendarView(
    expensesWithDetails: List<ExpenseWithDetails>,
    onViewItem: (ExpenseWithDetails) -> Unit,
    onSelectDate: (Calendar) -> Unit,
    onToggleRecorded: (Expense) -> Unit
) {
    var calendarState by remember { mutableStateOf(Calendar.getInstance()) }
    var calendarMode by remember { mutableStateOf("month") }
    val currentLocale = remember { Locale.getDefault() }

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
                    modifier = Modifier.padding(horizontal = 4.dp).testTag("btn_exp_cal_mode_$mode")
                )
            }
        }

        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val newCal = calendarState.clone() as Calendar
                    when (calendarMode) {
                        "month" -> newCal.add(Calendar.MONTH, -1)
                        "week" -> newCal.add(Calendar.WEEK_OF_YEAR, -1)
                        "day" -> newCal.add(Calendar.DAY_OF_YEAR, -1)
                    }
                    calendarState = newCal
                }) { Icon(Icons.Default.ChevronLeft, "Prev") }

                val titleText = when (calendarMode) {
                    "month" -> SimpleDateFormat("MMMM yyyy", currentLocale).format(calendarState.time)
                    "week" -> {
                        val weekStart = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
                        val weekEnd = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY) }
                        "${SimpleDateFormat("MMM d", currentLocale).format(weekStart.time)} - ${SimpleDateFormat("MMM d, yyyy", currentLocale).format(weekEnd.time)}"
                    }
                    else -> SimpleDateFormat("EEEE, MMM d, yyyy", currentLocale).format(calendarState.time)
                }
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("text_exp_cal_header_title")
                )
                IconButton(onClick = {
                    val newCal = calendarState.clone() as Calendar
                    when (calendarMode) {
                        "month" -> newCal.add(Calendar.MONTH, 1)
                        "week" -> newCal.add(Calendar.WEEK_OF_YEAR, 1)
                        "day" -> newCal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                    calendarState = newCal
                }) { Icon(Icons.Default.ChevronRight, "Next") }
            }
        }

        when (calendarMode) {
            "month" -> ExpenseMonthGrid(
                calendarState = calendarState,
                expenses = expensesWithDetails,
                onViewItem = onViewItem,
                onSelectDate = onSelectDate,
                onToggleRecorded = onToggleRecorded
            )
            "week" -> ExpenseWeekGrid(
                calendarState = calendarState,
                expenses = expensesWithDetails,
                onViewItem = onViewItem,
                onSelectDate = onSelectDate,
                onToggleRecorded = onToggleRecorded,
                locale = currentLocale
            )
            else -> ExpenseDayList(
                calendarState = calendarState,
                expenses = expensesWithDetails,
                onViewItem = onViewItem,
                onToggleRecorded = onToggleRecorded
            )
        }
    }
}

@Composable
private fun ExpenseMonthGrid(
    calendarState: Calendar,
    expenses: List<ExpenseWithDetails>,
    onViewItem: (ExpenseWithDetails) -> Unit,
    onSelectDate: (Calendar) -> Unit,
    onToggleRecorded: (Expense) -> Unit
) {
    val daysInMonth = calendarState.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.get(Calendar.DAY_OF_WEEK)
    val days = remember(calendarState) {
        val list = mutableListOf<Int?>()
        repeat(firstDayOfWeek - 1) { list.add(null) }
        for (i in 1..daysInMonth) list.add(i)
        while (list.size % 7 != 0) list.add(null)
        list
    }
    val dayExpenses = remember(expenses, calendarState) {
        (1..daysInMonth).associateWith { day ->
            val testCal = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
            getExpensesForDate(expenses, testCal)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        days.chunked(7).forEach { rowDays ->
            Row(modifier = Modifier.fillMaxWidth().height(75.dp)) {
                rowDays.forEach { day ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(75.dp)
                            .border(0.2.dp, Color.LightGray)
                            .background(if (day != null && isToday(day, calendarState)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f) else Color.Transparent)
                            .then(if (day != null) Modifier.clickable {
                                val targetCal = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                                onSelectDate(targetCal)
                            } else Modifier)
                            .padding(2.dp)
                    ) {
                        if (day != null) {
                            val dayItems = dayExpenses[day].orEmpty()
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isToday(day, calendarState)) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(2.dp)
                            )
                            dayItems.take(2).forEach { item ->
                                ExpenseCalendarChip(
                                    label = item.vendorName ?: "Expense",
                                    recorded = item.expense.isRecorded,
                                    onClick = { onViewItem(item) },
                                    onToggleRecorded = { onToggleRecorded(item.expense) },
                                    compact = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseWeekGrid(
    calendarState: Calendar,
    expenses: List<ExpenseWithDetails>,
    onViewItem: (ExpenseWithDetails) -> Unit,
    onSelectDate: (Calendar) -> Unit,
    onToggleRecorded: (Expense) -> Unit,
    locale: Locale
) {
    val weekStart = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
    val weekDays = remember(calendarState) {
        (0..6).map { i -> (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) } }
    }
    Row(modifier = Modifier.fillMaxSize()) {
        weekDays.forEach { date ->
            val dayItems = getExpensesForDate(expenses, date)
            val isSelectedToday = isToday(date.get(Calendar.DAY_OF_MONTH), date)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(0.2.dp, Color.LightGray)
                    .padding(2.dp)
            ) {
                Surface(
                    color = if (isSelectedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectDate(date) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(2.dp)) {
                        Text(
                            text = SimpleDateFormat("EEE", locale).format(date.time),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = if (isSelectedToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = date.get(Calendar.DAY_OF_MONTH).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectedToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    dayItems.forEach { item ->
                        ExpenseCalendarChip(
                            label = item.vendorName ?: "Expense",
                            detail = formatPrice(item.expense.amount),
                            recorded = item.expense.isRecorded,
                            onClick = { onViewItem(item) },
                            onToggleRecorded = { onToggleRecorded(item.expense) },
                            testTag = "checkbox_exp_cal_${item.vendorName ?: item.expense.remoteId}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseDayList(
    calendarState: Calendar,
    expenses: List<ExpenseWithDetails>,
    onViewItem: (ExpenseWithDetails) -> Unit,
    onToggleRecorded: (Expense) -> Unit
) {
    val dayItems = getExpensesForDate(expenses, calendarState)
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (dayItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No expenses on this date.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            dayItems.forEach { item ->
                val isRed = item.expense.isRecorded
                val label = item.vendorName ?: "Expense"
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onViewItem(item) }
                        .testTag("day_view_exp_$label"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${formatPrice(item.expense.amount)} • ${item.categoryName ?: "No Category"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isRed) Color.White else MaterialTheme.colorScheme.primary
                            )
                            if (item.expense.memo.isNotBlank()) {
                                Text(text = item.expense.memo, style = MaterialTheme.typography.bodySmall, color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Checkbox(
                            checked = isRed,
                            onCheckedChange = { onToggleRecorded(item.expense) },
                            modifier = Modifier.testTag("checkbox_exp_day_$label"),
                            colors = CheckboxDefaults.colors(
                                checkedColor = if (isRed) Color.White else MaterialTheme.colorScheme.primary,
                                checkmarkColor = if (isRed) RecordedCalendarColor else Color.White
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseCalendarChip(
    label: String,
    recorded: Boolean,
    onClick: () -> Unit,
    onToggleRecorded: () -> Unit,
    detail: String? = null,
    compact: Boolean = false,
    testTag: String? = null
) {
    Surface(
        color = if (recorded) RecordedCalendarColor else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(2.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = if (compact) 8.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (recorded) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (!compact && !detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        maxLines = 1,
                        color = if (recorded) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onToggleRecorded,
                modifier = Modifier.size(if (compact) 12.dp else 16.dp).then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            ) {
                Icon(
                    imageVector = if (recorded) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Toggle Recorded",
                    tint = if (recorded) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (compact) 10.dp else 14.dp)
                )
            }
        }
    }
}
