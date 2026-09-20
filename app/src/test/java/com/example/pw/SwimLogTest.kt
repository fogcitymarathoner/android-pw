package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class SwimLogTest {

    @Test
    fun testParseMetersNumber_Valid() {
        assertEquals(2000.0, parseMetersNumber("2000"), 0.001)
        assertEquals(1500.5, parseMetersNumber("1,500.5 m"), 0.001)
    }

    @Test
    fun testParseMetersNumber_Invalid() {
        assertEquals(0.0, parseMetersNumber(""), 0.001)
        assertEquals(0.0, parseMetersNumber("abc"), 0.001)
    }

    @Test
    fun testCalculateMilesFromMeters() {
        val miles = calculateMilesFromMeters("1609.34")
        assertEquals("1.00", miles)

        val miles2000 = calculateMilesFromMeters("2000")
        assertEquals("1.24", miles2000)

        assertEquals("", calculateMilesFromMeters(""))
    }

    @Test
    fun testFormatDateForDisplay() {
        assertEquals("9/1/2026", formatDateForDisplay("2026-09-01"))
        assertEquals("11/15/2026", formatDateForDisplay("2026-11-15"))
        assertEquals("—", formatDateForDisplay(""))
        assertEquals("custom-date", formatDateForDisplay("custom-date"))
    }

    @Test
    fun testSwimSession_DataClassDefaults() {
        val session = SwimSession(
            id = "s1",
            date = "2026-09-01",
            meters = "2000",
            stroke = "Freestyle"
        )

        assertEquals("s1", session.id)
        assertEquals("2026-09-01", session.date)
        assertEquals("2000", session.meters)
        assertEquals("Freestyle", session.stroke)
        assertEquals("", session.miles)
        assertEquals("", session.note)
    }

    @Test
    fun testSwimSessionListKey_UsesFallbackWhenIdMissing() {
        val sessionA = SwimSession(date = "2026-09-01", meters = "2000")
        val sessionB = SwimSession(date = "2026-09-01", meters = "2000")

        assertEquals("2026-09-01_2000_0", swimSessionListKey(sessionA, 0))
        assertEquals("2026-09-01_2000_1", swimSessionListKey(sessionB, 1))
    }

    @Test
    fun testNormalizeSwimDate_HandlesUserFirebaseFormats() {
        assertEquals("2025-03-23", normalizeSwimDate("3/23/2025"))
        assertEquals("2026-06-01", normalizeSwimDate("6/1"))
        assertEquals("2026-09-01", normalizeSwimDate("2026-09-01"))
    }

    @Test
    fun testSwimUserKeys_UsesFirebaseSafeKeys() {
        val keys = swimUserKeys(
            userId = "abc123",
            userEmail = "fogcitymarathoner@gmail.com"
        )

        assertEquals(listOf("abc123", "fogcitymarathoner@gmail_com", "fogcitymarathoner"), keys)
        assertEquals(false, keys.any { it.contains(".") || it.contains("#") || it.contains("$") || it.contains("[") || it.contains("]") })
        assertEquals(false, keys.any { it == "fogcitymarathoner@gmail.com" })
    }

    @Test
    fun testCalculateWorkoutTotalMeters() {
        val sets = listOf(
            SwimWorkoutSet(distance = "400", description = "Warmup"),
            SwimWorkoutSet(distance = "800", description = "Main Set"),
            SwimWorkoutSet(distance = "200", description = "Cooldown")
        )
        assertEquals(1400.0, calculateWorkoutTotalMeters(sets), 0.001)
    }

    @Test
    fun testFormatSetSummaryText() {
        val set = SwimWorkoutSet(
            distance = "200",
            description = "Free",
            splitTotal = "3:00",
            equipment = "Paddles",
            fins = "Yes"
        )
        assertEquals("200m • Free • Split 3:00 • Equip: Paddles • Fins: Yes", formatSetSummaryText(set))
    }

    @Test
    fun testSwimWorkoutListKey_And_SwimSetListKey() {
        val workoutWithId = SwimWorkout(id = "w123", name = "Endurance")
        val workoutNoId = SwimWorkout(name = "Sprint", note = "Fast")
        assertEquals("w123", swimWorkoutListKey(workoutWithId, 0))
        assertEquals("Sprint_Fast_1", swimWorkoutListKey(workoutNoId, 1))

        val setWithId = SwimWorkoutSet(id = "s456", workoutId = "w123", distance = "200")
        val setNoId = SwimWorkoutSet(workoutId = "w123", distance = "200", description = "Warmup")
        assertEquals("s456", swimSetListKey(setWithId, 0))
        assertEquals("w123_200_Warmup_2", swimSetListKey(setNoId, 2))
    }

    @Test
    fun testFormatSetSummaryText_EmptyAndPartial() {
        val emptySet = SwimWorkoutSet()
        assertEquals("Set (Unspecified)", formatSetSummaryText(emptySet))

        val distOnly = SwimWorkoutSet(distance = "500")
        assertEquals("500m", formatSetSummaryText(distOnly))

        val descOnly = SwimWorkoutSet(description = "Breaststroke")
        assertEquals("Breaststroke", formatSetSummaryText(descOnly))
    }

    @Test
    fun testFormatWorkoutSetsSummary_EdgeCases() {
        assertEquals("No sets added yet.", formatWorkoutSetsSummary(emptyList()))

        val singleSet = listOf(SwimWorkoutSet(distance = "500", description = "Warmup"))
        assertEquals("500m Warmup", formatWorkoutSetsSummary(singleSet))

        val unorderedSets = listOf(
            SwimWorkoutSet(distance = "100", description = "Cool", sortOrder = 2),
            SwimWorkoutSet(distance = "400", description = "Warmup", sortOrder = 0),
            SwimWorkoutSet(distance = "800", description = "Main", sortOrder = 1)
        )
        assertEquals("400m Warmup | 800m Main | 100m Cool", formatWorkoutSetsSummary(unorderedSets))
    }

    @Test
    fun testDateAndCalendarHelpers() {
        val cal1 = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 16)
        }
        val cal2 = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 16)
        }
        val calDiff = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 17)
        }

        assertEquals("2026-03-16", toIsoDate(cal1))
        assertEquals(true, isSameDay(cal1, cal2))
        assertEquals(false, isSameDay(cal1, calDiff))

        val (weekStart, weekEnd) = getWeekDateRange(cal1)
        val diffDays = ((weekEnd.timeInMillis - weekStart.timeInMillis) / (1000 * 60 * 60 * 24)).toInt()
        assertEquals(6, diffDays)

        assertEquals("2026", formatCalendarHeaderTitle("year", cal1))
        assertEquals("March 2026", formatCalendarHeaderTitle("month", cal1))
        assertEquals(true, formatCalendarHeaderTitle("week", cal1).contains("2026"))
        assertEquals("Monday, Mar 16, 2026", formatCalendarHeaderTitle("day", cal1))
    }
    @Test
    fun testTodayIsoDate() {
        val today = todayIsoDate()
        assertEquals(10, today.length)
        assertEquals(true, today.contains("-"))
    }

    @Test
    fun testNormalizeSwimDate_InvalidAndBlank() {
        assertEquals("", normalizeSwimDate(""))
        assertEquals("", normalizeSwimDate("   "))
        assertEquals("invalid-date-string", normalizeSwimDate("invalid-date-string"))
    }

    @Test
    fun testSwimWorkout_DataClassDefaults() {
        val workout = SwimWorkout(name = "Aerobic Base")
        assertEquals("Aerobic Base", workout.name)
        assertEquals("", workout.note)
        assertEquals(0, workout.setCount)
    }

    @Test
    fun testSwimWorkoutSet_DataClassDefaults() {
        val set = SwimWorkoutSet(workoutId = "w1", distance = "200")
        assertEquals("w1", set.workoutId)
        assertEquals("200", set.distance)
        assertEquals("", set.description)
        assertEquals("", set.splitTotal)
        assertEquals("", set.equipment)
        assertEquals("", set.fins)
        assertEquals(0, set.sortOrder)
    }

    @Test
    fun testNormalizeSwimDate_AdditionalPatterns() {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        assertEquals("$currentYear-01-05", normalizeSwimDate("1/5"))
        assertEquals("$currentYear-02-08", normalizeSwimDate("02/8"))
        assertEquals("2024-12-31", normalizeSwimDate("12/31/2024"))
    }

    @Test
    fun testCalculateMilesFromMeters_EdgeCases() {
        assertEquals("6.21", calculateMilesFromMeters("10000"))
        assertEquals("0.93", calculateMilesFromMeters("1500.5"))
        assertEquals("", calculateMilesFromMeters("abc"))
        assertEquals("", calculateMilesFromMeters("0"))
    }

    @Test
    fun testFormatDateForDisplay_EdgeCases() {
        assertEquals("1/5/2026", formatDateForDisplay("2026-1-5"))
        assertEquals("2026/01/05", formatDateForDisplay("2026/01/05"))
        assertEquals("—", formatDateForDisplay(""))
    }

    @Test
    fun testSwimUserKeys_SpecialSymbolsAndSingleWord() {
        val keys = swimUserKeys("uid999", "test.user+tag#1@domain.com")
        assertEquals(true, keys.contains("uid999"))
        assertEquals(true, keys.contains("test_user+tag_1@domain_com"))
        assertEquals(true, keys.contains("test_user+tag_1"))
        assertEquals(false, keys.any { it.contains(".") || it.contains("#") || it.contains("$") })

        val singleKeys = swimUserKeys("uid888", "standalone")
        assertEquals(listOf("uid888", "standalone"), singleKeys)
    }

    @Test
    fun testWorkoutFormHasUnsavedChanges() {
        val originalSets = listOf(SwimWorkoutSet(id = "s1", distance = "200", description = "Warmup"))

        assertEquals(
            false,
            workoutFormHasUnsavedChanges("Endurance", "Aerobic", originalSets, "Endurance", "Aerobic", originalSets)
        )
        assertEquals(
            true,
            workoutFormHasUnsavedChanges("Endurance", "Aerobic", originalSets, "Sprint", "Aerobic", originalSets)
        )
        assertEquals(
            true,
            workoutFormHasUnsavedChanges("Endurance", "Aerobic", originalSets, "Endurance", "Hard", originalSets)
        )
        assertEquals(
            true,
            workoutFormHasUnsavedChanges(
                "Endurance",
                "Aerobic",
                originalSets,
                "Endurance",
                "Aerobic",
                originalSets + SwimWorkoutSet(id = "s2", distance = "400")
            )
        )
    }
}




