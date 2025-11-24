package com.example.lazycal

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import java.time.LocalDate
import java.time.Period
import java.util.Calendar
import java.util.Locale
import com.example.lazycal.databinding.PageSpecifyBinding // <<< 1. Import View Binding

class SpecifyActivity : AppCompatActivity() {

    private lateinit var binding: PageSpecifyBinding // <<< 2. ประกาศ Binding

    // (ลบตัวแปร View ทั้งหมด)

    // ★ เก็บ username
    private var usernameFromRegister: String = "User"

    // <<< ⭐️ 3. สร้าง "Data Arrays" (ภาษาอังกฤษ) ที่ Logic ต้องการ ⭐️ >>>
    private val DATA_BLOOD_TYPES = arrayOf("A", "B", "AB", "O")
    private val DATA_ACTIVITY_LABELS = arrayOf(
        "Sedentary (Little or no exercise)",
        "Lightly Active (exercise 1-3 days/week)", // (ปรับแก้เล็กน้อยให้ตรงกับ Logic)
        "Moderately Active (exercise 3-5 days/week)",
        "Very Active (exercise 6-7 days/week)",
        "Extra Active (very hard exercise)"
    )
    private val DATA_EATING_GOAL_KEYS = arrayOf("balance", "high_carb", "high_protein", "low_fat")

    enum class Sex { MALE, FEMALE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // <<< 4. ตั้งค่า View Binding
        binding = PageSpecifyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // (ลบ findViewById ทั้งหมด)

        // ★ 1) รับ username (เหมือนเดิม)
        val fromExtra = intent.getStringExtra("etname")?.trim()
        val fromDisplay = Firebase.auth.currentUser?.displayName?.trim()
        val fromEmail = Firebase.auth.currentUser?.email?.substringBefore('@')?.trim()
        usernameFromRegister = when {
            !fromExtra.isNullOrEmpty()   -> fromExtra
            !fromDisplay.isNullOrEmpty() -> fromDisplay
            !fromEmail.isNullOrEmpty()   -> fromEmail
            else -> getString(R.string.default_username) // (ใช้ string resource)
        }

        // date picker
        binding.etBirthdate.setOnClickListener { showDatePicker() }

        // <<< ⭐️ 5. ตั้งค่า Spinners (UI ภาษาไทย) ด้วยโค้ด ⭐️ >>>

        // --- Blood Type (UI เหมือน Data) ---
        ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            DATA_BLOOD_TYPES // (A, B, AB, O ไม่ต้องแปล)
        ).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spinnerBloodType.adapter = ad
        }

        // --- Activity Level (UI ภาษาไทย) ---
        val activityUiOptions = arrayOf(
            getString(R.string.activity_level_sedentary),
            getString(R.string.activity_level_light),
            getString(R.string.activity_level_moderate),
            getString(R.string.activity_level_very),
            getString(R.string.activity_level_extra)
        )
        ArrayAdapter(this, android.R.layout.simple_spinner_item, activityUiOptions).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spinnerActivityLevel.adapter = ad
        }

        // --- Eating Goals (UI ภาษาไทย) ---
        val goalsUiOptions = arrayOf(
            getString(R.string.policy_balance),
            getString(R.string.policy_high_carb),
            getString(R.string.policy_high_protein),
            getString(R.string.policy_low_fat)
        )
        ArrayAdapter(this, android.R.layout.simple_spinner_item, goalsUiOptions).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.spinnerEatingGoals.adapter = ad
        }
        // <<< ⭐️ สิ้นสุดการตั้งค่า Spinners ⭐️ >>>

        binding.btnOk.setOnClickListener { onSubmit() }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, y, m, d ->
                binding.etBirthdate.setText(String.format("%04d/%02d/%02d", y, m + 1, d))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // <<< ⭐️ 6. แก้ไข onSubmit (สำคัญมาก) ⭐️ >>>
    private fun onSubmit() {
        // (ดึงค่าโดยใช้ binding)
        val birthStr = binding.etBirthdate.text?.toString()?.trim().orEmpty()
        val sex = when (binding.rgSex.checkedRadioButtonId) {
            R.id.rbMale -> Sex.MALE
            R.id.rbFemale -> Sex.FEMALE
            else -> null
        }
        val height = binding.etHeight.text?.toString()?.toDoubleOrNull()
        val weight = binding.etWeight.text?.toString()?.toDoubleOrNull()

        // <<< ⭐️ อ่านค่า Data จาก Position ⭐️ >>>
        val bloodPosition = binding.spinnerBloodType.selectedItemPosition
        val activityPosition = binding.spinnerActivityLevel.selectedItemPosition
        val eatingGoalPosition = binding.spinnerEatingGoals.selectedItemPosition

        // (ตรวจสอบว่า Spinner มีค่าที่ถูกต้อง)
        if (bloodPosition < 0 || activityPosition < 0 || eatingGoalPosition < 0) {
            toast(getString(R.string.specify_error_no_activity)) // (ข้อความแจ้งเตือนทั่วไป)
            return
        }

        // <<< ⭐️ ดึง "Data" ที่ Logic ต้องการ จาก "Data Arrays" ⭐️ >>>
        val blood = DATA_BLOOD_TYPES[bloodPosition]
        val actLabel = DATA_ACTIVITY_LABELS[activityPosition]
        val eatingGoalKey = DATA_EATING_GOAL_KEYS[eatingGoalPosition]

        // (Validation - ใช้ String Resources)
        if (birthStr.isEmpty()) { toast(getString(R.string.specify_error_no_birthday)); return }
        if (sex == null) { toast(getString(R.string.specify_error_no_gender)); return }
        if (height == null || height <= 0) { toast(getString(R.string.specify_error_no_height)); return }
        if (weight == null || weight <= 0) { toast(getString(R.string.specify_error_no_weight)); return }
        // (actLabel และ eatingGoalKey ถูกตรวจสอบโดย position แล้ว)

        val age = calcAgeFrom(birthStr) ?: run { toast(getString(R.string.specify_error_invalid_date)); return }

        // (Logic ที่เหลือเหมือนเดิม และจะทำงานถูกต้อง)
        val factor = activityFactorFromLabel(actLabel) // (ได้ค่าภาษาอังกฤษ)
        val bmr = bmrMifflinStJeor(weight, height, age, sex)
        val tdee = bmr * factor

        saveToFirestore(
            username = usernameFromRegister,
            birthdate = birthStr,
            age = age,
            sex = sex.name,
            heightCm = height,
            weightKg = weight,
            bloodType = blood,
            activityLabel = actLabel, // (บันทึกค่าภาษาอังกฤษ)
            activityFactor = factor,
            bmr = bmr,
            tdee = tdee,
            eatingGoal = eatingGoalKey // (บันทึก key)
        )
    }

    private fun saveToFirestore(
        username : String = "",
        birthdate: String,
        age: Int,
        sex: String,
        heightCm: Double,
        weightKg: Double,
        bloodType: String,
        activityLabel: String,
        activityFactor: Double,
        bmr: Double,
        tdee: Double,
        eatingGoal: String
    ) {
        val uid = Firebase.auth.currentUser?.uid
        if (uid == null) {
            toast(getString(R.string.specify_error_not_logged_in)) // <<< แก้ไข Toast
            return
        }

        binding.btnOk.isEnabled = false // (ใช้ binding)

        // (Data Map นี้ถูกต้องแล้ว)
        val data = hashMapOf(
            "username" to username,
            "birthdate" to birthdate,
            "ageYears" to age,
            "sex" to sex,
            "heightCm" to heightCm,
            "weightKg" to weightKg,
            "bloodType" to bloodType,
            "activityLevel" to activityLabel,
            "activityFactor" to activityFactor,
            "bmr" to bmr,
            "tdee" to tdee,
            "eatingGoal" to eatingGoal,
            "updatedAt" to com.google.firebase.Timestamp.now(),
            "profileCompleted" to true
        )

        Firebase.firestore.collection("users")
            .document(uid)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                toast(getString(R.string.specify_success_saved)) // <<< แก้ไข Toast
                goHome()
            }
            .addOnFailureListener { e ->
                binding.btnOk.isEnabled = true
                toast(getString(R.string.specify_error_save_failed, e.message)) // <<< แก้ไข Toast
            }
    }

    private fun goHome() {
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
        finish()
    }

    // (Logic ที่เหลือทั้งหมดเหมือนเดิม และ "ห้ามแก้")
    private fun calcAgeFrom(yyyyMMdd: String): Int? {
        val parts = yyyyMMdd.replace("-", "/").split("/")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val birth = try { LocalDate.of(y, m, d) } catch (_: Exception) { return null }
        val today = LocalDate.now()
        val age = Period.between(birth, today).years
        return if (age in 0..120) age else null
    }

    private fun activityFactorFromLabel(label: String): Double {
        val s = label.lowercase(Locale.getDefault())
        return when {
            "sedentary" in s || "little or no exercise" in s -> 1.2
            "lightly active" in s || "exercise 1-3" in s -> 1.375
            "moderately active" in s || "exercise 3-5" in s -> 1.55
            "very active" in s || "exercise 6-7" in s -> 1.725
            "extra active" in s || "very hard exercise" in s -> 1.9
            else -> 1.2
        }
    }

    private fun bmrMifflinStJeor(weightKg: Double, heightCm: Double, ageYears: Int, sex: Sex): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
        return if (sex == Sex.MALE) base + 5.0 else base - 161.0
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}