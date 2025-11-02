package com.example.lazycal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ExerciseViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).exerciseDao()
    val history: LiveData<List<ExerciseEntity>> = dao.getAll()

    fun addExercise(desc: String, minutes: Int, calories: Int, startMillis: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insert(
                ExerciseEntity(
                    description = desc.trim(),
                    minutes = minutes,
                    calories = calories,
                    startTimeMillis = startMillis
                )
            )
        }
    }

    fun delete(item: ExerciseEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.delete(item)
        }
    }

    fun reInsert(item: ExerciseEntity) {   // ใช้กับ Undo
        viewModelScope.launch(Dispatchers.IO) {
            dao.insert(item.copy(id = 0))  // ให้ Room สร้าง id ใหม่
        }
    }
}
