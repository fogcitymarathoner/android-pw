package com.example.pw

data class SwimSession(
    val id: String? = null,
    val date: String = "",
    val meters: String = "",
    val miles: String = "",
    val stroke: String = "",
    val note: String = "",
    val extra: String = "",
    val workoutId: String? = null,
    val workoutName: String? = null
)

data class SwimWorkout(
    val id: String? = null,
    val name: String = "",
    val note: String = "",
    val setCount: Int = 0
)

data class SwimWorkoutSet(
    val id: String? = null,
    val workoutId: String = "",
    val distance: String = "",
    val description: String = "",
    val splitTotal: String = "",
    val equipment: String = "",
    val fins: String = "",
    val sortOrder: Int = 0
)
