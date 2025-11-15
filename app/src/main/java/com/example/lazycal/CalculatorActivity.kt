package com.example.lazycal

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.*
import com.google.android.material.textfield.TextInputLayout
import com.example.lazycal.databinding.ActivityCalculatorBinding
import com.google.firebase.Firebase
import kotlin.math.pow
import kotlin.math.roundToInt
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore

class CalculatorActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCalculatorBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCalculatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // header back button
        binding.btnBack.setOnClickListener { finish() }

        // spinner
        val activityUiOptions = arrayOf(
            getString(R.string.activity_level_sedentary),
            getString(R.string.activity_level_light),
            getString(R.string.activity_level_moderate),
            getString(R.string.activity_level_very),
            getString(R.string.activity_level_extra)
        )
        ArrayAdapter(this, android.R.layout.simple_spinner_item, activityUiOptions).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spActivity.adapter = ad
        }

        binding.btnCalc.setOnClickListener { calculate() }
        binding.btnReset.setOnClickListener { resetForm() }
        loadUserProfileDefaults()
    }

    private fun parseFloat(til: TextInputLayout): Float? {
        val s = til.editText?.text?.toString()?.trim().orEmpty()
        return s.toFloatOrNull().also {
            // <<< ⭐️ แก้ไข Error ⭐️ >>>
            til.error = if (it == null || it <= 0f) getString(R.string.calculator_error_required) else null
        }
    }

    private fun calculate() {
        val kg = parseFloat(binding.tilWeight) ?: return
        val cm = parseFloat(binding.tilHeight) ?: return
        val age = parseFloat(binding.tilAge)?.roundToInt() ?: return

        val isMale = binding.rbMale.isChecked

        // (Logic นี้ถูกต้อง 100% เพราะอิงจาก "ลำดับ" ไม่ใช่ "ข้อความ")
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
        // <<< ⭐️ แก้ไข BMI Status ⭐️ >>>
        val bmiText = when {
            bmi < 18.5f -> getString(R.string.bmi_status_underweight)
            bmi < 25f   -> getString(R.string.bmi_status_normal)
            bmi < 30f   -> getString(R.string.bmi_status_overweight)
            else        -> getString(R.string.bmi_status_obese)
        }

        // BMR (Mifflin–St Jeor) - (Logic ไม่ต้องแก้)
        val bmr = (10f * kg + 6.25f * cm - 5f * age + if (isMale) 5f else -161f)

        // TDEE - (Logic ไม่ต้องแก้)
        val tdee = bmr * factor

        // bind to UI
        binding.tvBmiValue.text = String.format("%.1f", bmi)
        binding.tvBmiStatus.text = bmiText
        binding.tvBmrValue.text = bmr.roundToInt().toString()
        binding.tvTdeeValue.text = tdee.roundToInt().toString()

        // <<< ⭐️ แก้ไข Tips ⭐️ >>>
        binding.tvTip.text = when {
            bmi < 18.5f -> getString(R.string.calculator_tip_underweight)
            bmi < 25f   -> getString(R.string.calculator_tip_normal)
            bmi < 30f   -> getString(R.string.calculator_tip_overweight)
            else        -> getString(R.string.calculator_tip_obese)
        }
    }

    private fun resetForm() {
        binding.tilWeight.editText?.setText("")
        binding.tilHeight.editText?.setText("")
        binding.tilAge.editText?.setText("")
        binding.rbMale.isChecked = true
        binding.spActivity.setSelection(1) // (ตั้งค่าเริ่มต้นไปที่ "Light")

        // <<< ⭐️ แก้ไข Reset ⭐️ >>>
        val emptyResult = getString(R.string.calculator_results_empty)
        binding.tvBmiValue.text = emptyResult
        binding.tvBmiStatus.text = ""
        binding.tvBmrValue.text = emptyResult
        binding.tvTdeeValue.text = emptyResult
        binding.tvTip.text = ""

        listOf(binding.tilWeight, binding.tilHeight, binding.tilAge).forEach { it.error = null }
    }
    private fun loadUserProfileDefaults() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = Firebase.firestore

        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                // ดึงค่าจาก profile
                val weight = doc.getDouble("weightKg") ?: 0.0
                val height = doc.getDouble("heightCm") ?: 0.0
                val ageYears = (doc.getLong("ageYears") ?: 0L).toInt()
                val sex = (doc.getString("sex") ?: doc.getString("gender") ?: "").uppercase()
                val activityFactor = doc.getDouble("activityFactor") ?: 1.2
                val activityLevelStr = doc.getString("activityLevel") ?: ""
                val bmr = doc.getDouble("bmr")
                val tdee = doc.getDouble("tdee")

                // เติมค่าในช่อง input ถ้ามี
                if (weight > 0.0) {
                    binding.tilWeight.editText?.setText(
                        if (weight % 1.0 == 0.0) weight.toInt().toString() else weight.toString()
                    )
                }

                if (height > 0.0) {
                    binding.tilHeight.editText?.setText(
                        if (height % 1.0 == 0.0) height.toInt().toString() else height.toString()
                    )
                }

                if (ageYears > 0) {
                    binding.tilAge.editText?.setText(ageYears.toString())
                }

                // เพศ
                if (sex == "MALE" || sex == "ชาย".uppercase()) {
                    binding.rbMale.isChecked = true
                } else if (sex == "FEMALE" || sex == "หญิง".uppercase()) {
                    binding.rbFemale.isChecked = true
                }

                // เลือก Spinner ตาม activityLevel / activityFactor
                val idx = when {
                    activityLevelStr.contains("ไม่ออก", ignoreCase = true) || activityFactor < 1.25 -> 0
                    activityLevelStr.contains("เบา", ignoreCase = true) || activityFactor < 1.45 -> 1
                    activityLevelStr.contains("ปานกลาง", ignoreCase = true) || activityFactor < 1.65 -> 2
                    activityLevelStr.contains("หนัก", ignoreCase = true) || activityFactor < 1.85 -> 3
                    else -> 4
                }
                binding.spActivity.setSelection(idx.coerceIn(0, 4))

                // ถ้ามีค่า bmr/tdee ใน DB แล้วให้โชว์เลย
                if (bmr != null) {
                    binding.tvBmrValue.text = bmr.roundToInt().toString()
                }
                if (tdee != null) {
                    binding.tvTdeeValue.text = tdee.roundToInt().toString()
                }

                // คำนวณ BMI + tip จาก weight/height ที่ดึงมา (ถ้าครบ)
                if (weight > 0.0 && height > 0.0) {
                    val kg = weight.toFloat()
                    val cm = height.toFloat()
                    val bmi = kg / (cm / 100f).pow(2)

                    val bmiText = when {
                        bmi < 18.5f -> getString(R.string.bmi_status_underweight)
                        bmi < 25f   -> getString(R.string.bmi_status_normal)
                        bmi < 30f   -> getString(R.string.bmi_status_overweight)
                        else        -> getString(R.string.bmi_status_obese)
                    }

                    binding.tvBmiValue.text = String.format("%.1f", bmi)
                    binding.tvBmiStatus.text = bmiText

                    binding.tvTip.text = when {
                        bmi < 18.5f -> getString(R.string.calculator_tip_underweight)
                        bmi < 25f   -> getString(R.string.calculator_tip_normal)
                        bmi < 30f   -> getString(R.string.calculator_tip_overweight)
                        else        -> getString(R.string.calculator_tip_obese)
                    }
                }
            }
    }
}