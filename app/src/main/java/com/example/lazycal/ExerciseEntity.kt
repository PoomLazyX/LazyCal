package com.example.lazycal

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,                     // ไว้ใช้กับ Room ถ้าจะใช้ต่อก็ได้

    var firestoreId: String = "",         // ✅ id ของ document ใน Firestore

    val description: String = "",         // ✅ ใส่ default value
    val minutes: Int = 0,                 // ✅
    val calories: Int = 0,                // ✅
    val startTimeMillis: Long = 0L,       // ✅
    val createdAt: Long = System.currentTimeMillis()
)

