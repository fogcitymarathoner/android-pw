package com.example.pw

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun parseMetersNumber(value: String): Double {
    val clean = value.replace(Regex("[^\\d.]"), "")
    return clean.toDoubleOrNull() ?: 0.0
}

fun normalizeSwimDate(raw: String): String {
    val value = raw.trim()
    if (value.isEmpty()) return ""
    if (value.contains("-")) return value

    val now = Calendar.getInstance()
    val currentYear = now.get(Calendar.YEAR)

    val patterns = listOf("M/d/yyyy", "MM/dd/yyyy", "M/d", "MM/d")
    for (pattern in patterns) {
        try {
            val sdf = SimpleDateFormat(pattern, Locale.US)
            sdf.isLenient = false
            val parsed = sdf.parse(value) ?: continue
            val calendar = Calendar.getInstance()
            calendar.time = parsed

            val year = if (pattern.contains("yyyy")) calendar.get(Calendar.YEAR) else currentYear
            val month = calendar.get(Calendar.MONTH) + 1
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        } catch (_: Exception) {
            // Keep trying other date patterns.
        }
    }

    return value
}

fun swimSessionListKey(session: SwimSession, index: Int): String {
    return session.id ?: "${session.date}_${session.meters}_$index"
}

fun swimWorkoutListKey(workout: SwimWorkout, index: Int): String {
    return workout.id ?: "${workout.name}_${workout.note}_$index"
}

fun swimSetListKey(set: SwimWorkoutSet, index: Int): String {
    return set.id ?: "${set.workoutId}_${set.distance}_${set.description}_$index"
}

private fun firebaseSafeKey(value: String): String {
    return value
        .replace(".", "_")
        .replace("#", "_")
        .replace("$", "_")
        .replace("[", "_")
        .replace("]", "_")
}

fun swimUserKeys(userId: String, userEmail: String): List<String> {
    val cleanEmail = userEmail.trim()
    val emailSafe = firebaseSafeKey(cleanEmail)
    val prefix = cleanEmail.substringBefore("@", "")
    val prefixSafe = firebaseSafeKey(prefix)

    return listOfNotNull(userId, emailSafe, prefixSafe)
        .filter { it.isNotBlank() }
        .distinct()
}

fun calculateMilesFromMeters(metersStr: String): String {
    val meters = parseMetersNumber(metersStr)
    if (meters <= 0) return ""
    val miles = (meters / 1000.0) * 0.62137119
    return String.format(Locale.US, "%.2f", miles)
}

fun todayIsoDate(): String {
    val cal = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

fun formatDateForDisplay(isoDate: String): String {
    if (isoDate.isBlank()) return "—"
    val parts = isoDate.split("-")
    if (parts.size == 3) {
        val y = parts[0]
        val m = parts[1].toIntOrNull() ?: 1
        val d = parts[2].toIntOrNull() ?: 1
        return "$m/$d/$y"
    }
    return isoDate
}

fun calculateWorkoutTotalMeters(sets: List<SwimWorkoutSet>): Double {
    return sets.sumOf { parseMetersNumber(it.distance) }
}

fun formatSetSummaryText(set: SwimWorkoutSet): String {
    val parts = mutableListOf<String>()
    if (set.distance.isNotBlank()) parts.add("${set.distance}m")
    if (set.description.isNotBlank()) parts.add(set.description)
    if (set.splitTotal.isNotBlank()) parts.add("Split ${set.splitTotal}")
    if (set.equipment.isNotBlank()) parts.add("Equip: ${set.equipment}")
    if (set.fins.isNotBlank()) parts.add("Fins: ${set.fins}")
    return if (parts.isEmpty()) "Set (Unspecified)" else parts.joinToString(" • ")
}

fun workoutFormHasUnsavedChanges(
    originalName: String,
    originalNote: String,
    originalSets: List<SwimWorkoutSet>,
    name: String,
    note: String,
    sets: List<SwimWorkoutSet>
): Boolean {
    return name != originalName || note != originalNote || sets != originalSets
}

fun formatWorkoutSetsSummary(sets: List<SwimWorkoutSet>): String {
    if (sets.isEmpty()) return "No sets added yet."
    return sets.sortedBy { it.sortOrder }
        .take(3)
        .joinToString(" | ") { set ->
            val dist = if (set.distance.isNotBlank()) "${set.distance}m" else ""
            val desc = set.description.ifBlank { "" }
            listOf(dist, desc).filter { it.isNotBlank() }.joinToString(" ")
        }.let { summary ->
            if (sets.size > 3) "$summary (+${sets.size - 3} more)" else summary
        }
}

fun toIsoDate(calendar: Calendar): String {
    return String.format(Locale.US, "%04d-%02d-%02d", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH))
}

fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}

fun getWeekDateRange(calendar: Calendar): Pair<Calendar, Calendar> {
    val start = calendar.clone() as Calendar
    start.set(Calendar.DAY_OF_WEEK, start.firstDayOfWeek)
    val end = start.clone() as Calendar
    end.add(Calendar.DAY_OF_WEEK, 6)
    return Pair(start, end)
}

fun formatCalendarHeaderTitle(mode: String, calendar: Calendar): String {
    val locale = Locale.getDefault()
    return when (mode.lowercase()) {
        "year" -> SimpleDateFormat("yyyy", locale).format(calendar.time)
        "month" -> SimpleDateFormat("MMMM yyyy", locale).format(calendar.time)
        "week" -> {
            val (start, end) = getWeekDateRange(calendar)
            val sdf = SimpleDateFormat("MMM d", locale)
            val sdfEnd = SimpleDateFormat("MMM d, yyyy", locale)
            "${sdf.format(start.time)} – ${sdfEnd.format(end.time)}"
        }
        else -> SimpleDateFormat("EEEE, MMM d, yyyy", locale).format(calendar.time)
    }
}

