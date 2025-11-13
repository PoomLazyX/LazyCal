package com.example.lazycal

data class ExerciseEntity(
    val firestoreId: String = "",          // id ของ doc ใน users/{uid}/history
    val description: String = "",
    val minutes: Int = 0,
    val calories: Int = 0,
    val startTimeMillis: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val dateKey: String = ""
)
