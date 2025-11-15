package com.example.lazycal

data class ExerciseEntity(
    val firestoreId: String = "",
    val description: String = "",
    val minutes: Int = 0,
    val calories: Int = 0,
    val startTimeMillis: Long = 0,
    val createdAt: Long = 0,
    val dateKey: String = ""     // ⭐️ เพิ่มตรงนี้
)

