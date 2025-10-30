package com.example.lazycal

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val description: String,
    val minutes: Int,
    val calories: Int,
    val startTimeMillis: Long,   // เวลาเริ่ม (ms)
    val createdAt: Long = System.currentTimeMillis()
)
