package com.example.pw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwimEntitiesTest {

    @Test
    fun testSwimSession_DefaultsAndCopy() {
        val defaultSession = SwimSession()
        assertNull(defaultSession.id)
        assertEquals("", defaultSession.date)
        assertEquals("", defaultSession.meters)
        assertEquals("", defaultSession.miles)
        assertEquals("", defaultSession.stroke)
        assertEquals("", defaultSession.note)
        assertEquals("", defaultSession.extra)
        assertNull(defaultSession.workoutId)
        assertNull(defaultSession.workoutName)

        val session = SwimSession(
            id = "sess_1",
            date = "2026-03-16",
            meters = "2000",
            miles = "1.24",
            stroke = "Free",
            note = "Morning swim",
            extra = "50m pool",
            workoutId = "w_1",
            workoutName = "Base 2000"
        )

        assertEquals("sess_1", session.id)
        assertEquals("2026-03-16", session.date)
        assertEquals("2000", session.meters)
        assertEquals("1.24", session.miles)
        assertEquals("Free", session.stroke)
        assertEquals("Morning swim", session.note)
        assertEquals("50m pool", session.extra)
        assertEquals("w_1", session.workoutId)
        assertEquals("Base 2000", session.workoutName)

        val updated = session.copy(meters = "2500", miles = "1.55")
        assertEquals("2500", updated.meters)
        assertEquals("1.55", updated.miles)
        assertEquals(session.id, updated.id)

        assertEquals(session, session.copy())
        assertNotEquals(session, updated)
    }

    @Test
    fun testSwimWorkout_DefaultsAndCopy() {
        val defaultWorkout = SwimWorkout()
        assertNull(defaultWorkout.id)
        assertEquals("", defaultWorkout.name)
        assertEquals("", defaultWorkout.note)
        assertEquals(0, defaultWorkout.setCount)

        val workout = SwimWorkout(
            id = "w_10",
            name = "Endurance Threshold",
            note = "High intensity",
            setCount = 4
        )

        assertEquals("w_10", workout.id)
        assertEquals("Endurance Threshold", workout.name)
        assertEquals("High intensity", workout.note)
        assertEquals(4, workout.setCount)

        val updated = workout.copy(setCount = 5)
        assertEquals(5, updated.setCount)
        assertEquals(workout, workout.copy())
        assertNotEquals(workout, updated)
    }

    @Test
    fun testSwimWorkoutSet_DefaultsAndCopy() {
        val defaultSet = SwimWorkoutSet()
        assertNull(defaultSet.id)
        assertEquals("", defaultSet.workoutId)
        assertEquals("", defaultSet.distance)
        assertEquals("", defaultSet.description)
        assertEquals("", defaultSet.splitTotal)
        assertEquals("", defaultSet.equipment)
        assertEquals("", defaultSet.fins)
        assertEquals(0, defaultSet.sortOrder)

        val set = SwimWorkoutSet(
            id = "set_100",
            workoutId = "w_10",
            distance = "400",
            description = "Warmup easy",
            splitTotal = "6:00",
            equipment = "Kickboard",
            fins = "Short fins",
            sortOrder = 1
        )

        assertEquals("set_100", set.id)
        assertEquals("w_10", set.workoutId)
        assertEquals("400", set.distance)
        assertEquals("Warmup easy", set.description)
        assertEquals("6:00", set.splitTotal)
        assertEquals("Kickboard", set.equipment)
        assertEquals("Short fins", set.fins)
        assertEquals(1, set.sortOrder)

        val updated = set.copy(sortOrder = 2)
        assertEquals(2, updated.sortOrder)
        assertEquals(set, set.copy())
        assertNotEquals(set, updated)
    }
}
