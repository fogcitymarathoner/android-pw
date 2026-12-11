package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GetExpensesForDateTest {

    private fun createCalendar(year: Int, monthIndex: Int, dayOfMonth: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
    }

    @Test
    fun recordedExpenseStaysOnItsCalendarDate() {
        val recorded = ExpenseWithDetails(
            expense = Expense(remoteId = "1", date = "2026-03-15", amount = "12.00", isRecorded = true),
            categoryName = "Dining",
            vendorName = "Cafe"
        )
        val otherDay = ExpenseWithDetails(
            expense = Expense(remoteId = "2", date = "2026-03-16", amount = "4.00", isRecorded = false),
            categoryName = "Dining",
            vendorName = "Other"
        )

        val march15 = createCalendar(2026, Calendar.MARCH, 15)
        val results = getExpensesForDate(listOf(recorded, otherDay), march15)

        assertEquals(1, results.size)
        assertEquals("Cafe", results[0].vendorName)
        assertEquals(true, results[0].expense.isRecorded)
    }

    @Test
    fun matchesDisplayDateAsWellAsIso() {
        val expense = ExpenseWithDetails(
            expense = Expense(remoteId = "3", date = "3/15/2026", amount = "8.00", isRecorded = true),
            categoryName = null,
            vendorName = "Store"
        )
        val march15 = createCalendar(2026, Calendar.MARCH, 15)
        val results = getExpensesForDate(listOf(expense), march15)
        assertEquals(1, results.size)
        assertTrue(results[0].expense.isRecorded)
    }

    @Test
    fun emptyWhenNothingFallsOnThatDate() {
        val march10 = createCalendar(2026, Calendar.MARCH, 10)
        assertTrue(getExpensesForDate(emptyList(), march10).isEmpty())
    }
}
