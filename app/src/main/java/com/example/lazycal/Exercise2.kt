package com.example.lazycal

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.lifecycle.ViewModelProvider
import java.util.Calendar

class NewExerciseActivity : AppCompatActivity() {

    private lateinit var vm: ExerciseViewModel
    private var startTimeMillis: Long = System.currentTimeMillis()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise2)

        vm = ViewModelProvider(this)[ExerciseViewModel::class.java]

        val etDesc = findViewById<EditText>(R.id.description)
        val etMin  = findViewById<EditText>(R.id.etMinutes)
        val etCal  = findViewById<EditText>(R.id.etCalories)
        val etTime = findViewById<EditText>(R.id.etStartTime)

        fun renderTime() {
            val cal = Calendar.getInstance().apply { timeInMillis = startTimeMillis }
            etTime.setText(String.format("%02d:%02d",
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE)))
        }
        renderTime()

        etTime.setOnClickListener {
            val c = Calendar.getInstance().apply { timeInMillis = startTimeMillis }
            TimePickerDialog(
                this,
                { _, h, m ->
                    c.set(Calendar.HOUR_OF_DAY, h)
                    c.set(Calendar.MINUTE, m)
                    startTimeMillis = c.timeInMillis
                    renderTime()
                },
                c.get(Calendar.HOUR_OF_DAY),
                c.get(Calendar.MINUTE),
                true
            ).show()
        }

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<AppCompatButton>(R.id.btnSave).setOnClickListener {
            val desc = etDesc.text.toString().trim()
            val minutes = etMin.text.toString().toIntOrNull()
            val calories = etCal.text.toString().toIntOrNull()

            if (desc.isBlank() || minutes == null || calories == null) {
                Toast.makeText(this, "กรอก Description, Minutes, Calories ให้ครบ", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            vm.addExercise(desc, minutes, calories, startTimeMillis)
            finish() // กลับไปหน้า History
        }
    }
}
