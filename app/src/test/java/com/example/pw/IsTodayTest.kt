package com.example.pw

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class IsTodayTest {

    @Test
    fun testIsToday_CurrentDayMatches() {
        val today = Calendar.getInstance()
        val currentDay = today.get(Calendar.DAY_OF_MONTH)

        assertTrue(isToday(currentDay, today))
    }

    @Test
    fun testIsToday_DifferentDayDoesNotMatch() {
        val today = Calendar.getInstance()
        val currentDay = today.get(Calendar.DAY_OF_MONTH)
        val wrongDay = if (currentDay == 1) 2 else currentDay - 1

        assertFalse(isToday(wrongDay, today))
    }

    @Test
    fun testIsToday_DifferentMonthDoesNotMatch() {
        val today = Calendar.getInstance()
        val currentDay = today.get(Calendar.DAY_OF_MONTH)

        val otherMonthCal = Calendar.getInstance().apply {
            val currentMonth = get(Calendar.MONTH)
            set(Calendar.MONTH, (currentMonth + 1) % 12)
            if (currentMonth == Calendar.DECEMBER) {
                set(Calendar.YEAR, get(Calendar.YEAR) + 1)
            }
        }

        assertFalse(isToday(currentDay, otherMonthCal))
    }

    @Test
    fun testIsToday_DifferentYearDoesNotMatch() {
        val today = Calendar.getInstance()
        val currentDay = today.get(Calendar.DAY_OF_MONTH)

        val pastYearCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, get(Calendar.YEAR) - 1)
        }

        assertFalse(isToday(currentDay, pastYearCal))
    }
}
