package com.example.lazycal

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.*
import com.google.android.material.textfield.TextInputLayout
import com.example.lazycal.databinding.ActivityCalculatorBinding
import kotlin.math.pow
import kotlin.math.roundToInt

class CalculatorActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCalculatorBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCalculatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // header back button
        binding.btnBack.setOnClickListener { finish() }

        // spinner
        ArrayAdapter.createFromResource(
            this, R.array.activity_levels, android.R.layout.simple_spinner_item
        ).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spActivity.adapter = ad
        }

        binding.btnCalc.setOnClickListener { calculate() }
        binding.btnReset.setOnClickListener { resetForm() }
    }

    private fun parseFloat(til: TextInputLayout): Float? {
        val s = til.editText?.text?.toString()?.trim().orEmpty()
        return s.toFloatOrNull().also {
            til.error = if (it == null || it <= 0f) "Required" else null
        }
    }

    private fun calculate() {
        val kg = parseFloat(binding.tilWeight) ?: return
        val cm = parseFloat(binding.tilHeight) ?: return
        val age = parseFloat(binding.tilAge)?.roundToInt() ?: return

        val isMale = binding.rbMale.isChecked
        val activityIndex = binding.spActivity.selectedItemPosition
        val factor = when (activityIndex) {
            0 -> 1.2f
            1 -> 1.375f
            2 -> 1.55f
            3 -> 1.725f
            else -> 1.9f
        }

        // BMI
        val bmi = kg / (cm / 100f).pow(2)
        val bmiText = when {
            bmi < 18.5f -> "Underweight"
            bmi < 25f   -> "Normal"
            bmi < 30f   -> "Overweight"
            else        -> "Obese"
        }

        // BMR (Mifflin–St Jeor)
        val bmr = (10f * kg + 6.25f * cm - 5f * age + if (isMale) 5f else -161f)

        // TDEE
        val tdee = bmr * factor

        // bind to UI
        binding.tvBmiValue.text = String.format("%.1f", bmi)
        binding.tvBmiStatus.text = bmiText
        binding.tvBmrValue.text = bmr.roundToInt().toString()
        binding.tvTdeeValue.text = tdee.roundToInt().toString()

        // small tip under results
        binding.tvTip.text = when {
            bmi < 18.5f -> "Tip: increase calories with protein & whole grains."
            bmi < 25f   -> "Tip: maintain with balanced macros & activity."
            bmi < 30f   -> "Tip: consider a small calorie deficit and more steps."
            else        -> "Tip: speak with a professional; start with gentle activity."
        }
    }

    private fun resetForm() {
        binding.tilWeight.editText?.setText("")
        binding.tilHeight.editText?.setText("")
        binding.tilAge.editText?.setText("")
        binding.rbMale.isChecked = true
        binding.spActivity.setSelection(1)
        binding.tvBmiValue.text = "--"
        binding.tvBmiStatus.text = ""
        binding.tvBmrValue.text = "--"
        binding.tvTdeeValue.text = "--"
        binding.tvTip.text = ""
        listOf(binding.tilWeight, binding.tilHeight, binding.tilAge).forEach { it.error = null }
    }
}