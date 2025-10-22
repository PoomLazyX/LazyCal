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

class SpecifyActivity : AppCompatActivity() {

    private lateinit var etBirthdate: EditText
    private lateinit var rgSex: RadioGroup
    private lateinit var rbMale: RadioButton
    private lateinit var rbFemale: RadioButton
    private lateinit var etHeight: EditText
    private lateinit var etWeight: EditText
    private lateinit var spinnerBloodType: Spinner
    private lateinit var spinnerActivityLevel: Spinner
    private lateinit var btnOk: Button

    enum class Sex { MALE, FEMALE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_specify) // ← ใช้ชื่อ XML ของคุณ

        etBirthdate = findViewById(R.id.etBirthdate)
        rgSex = findViewById(R.id.rgSex)
        rbMale = findViewById(R.id.rbMale)
        rbFemale = findViewById(R.id.rbFemale)
        etHeight = findViewById(R.id.etHeight)
        etWeight = findViewById(R.id.etWeight)
        spinnerBloodType = findViewById(R.id.spinnerBloodType)
        spinnerActivityLevel = findViewById(R.id.spinnerActivityLevel)
        btnOk = findViewById(R.id.btnOk)

        // date picker
        etBirthdate.setOnClickListener { showDatePicker() }

        // adapters (ต้องมี arrays.xml: blood_types, activity_levels)
        ArrayAdapter.createFromResource(
            this, R.array.blood_types, android.R.layout.simple_spinner_item
        ).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerBloodType.adapter = ad
        }
        ArrayAdapter.createFromResource(
            this, R.array.activity_levels, android.R.layout.simple_spinner_item
        ).also { ad ->
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerActivityLevel.adapter = ad
        }

        btnOk.setOnClickListener { onSubmit() }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, y, m, d ->
                etBirthdate.setText(String.format("%04d/%02d/%02d", y, m + 1, d))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun onSubmit() {
        val birthStr = etBirthdate.text?.toString()?.trim().orEmpty()
        val sex = when (rgSex.checkedRadioButtonId) {
            R.id.rbMale -> Sex.MALE
            R.id.rbFemale -> Sex.FEMALE
            else -> null
        }
        val height = etHeight.text?.toString()?.toDoubleOrNull()
        val weight = etWeight.text?.toString()?.toDoubleOrNull()
        val blood = spinnerBloodType.selectedItem?.toString()?.trim().orEmpty()
        val actLabel = spinnerActivityLevel.selectedItem?.toString()?.trim().orEmpty()

        if (birthStr.isEmpty()) { toast("Please select birthday"); return }
        if (sex == null) { toast("Please select sex"); return }
        if (height == null || height <= 0) { toast("Height must be > 0"); return }
        if (weight == null || weight <= 0) { toast("Weight must be > 0"); return }
        if (actLabel.isEmpty()) { toast("Please select activity"); return }

        val age = calcAgeFrom(birthStr) ?: run { toast("Invalid date format: use YYYY/MM/DD"); return }
        // --- เปลี่ยนมาใช้ฟังก์ชันใหม่ ---
        val factor = activityFactorFromLabel(actLabel)
        val bmr = bmrMifflinStJeor(weight, height, age, sex)
        val tdee = bmr * factor

        // บันทึก Firestore แล้วค่อยเด้งไปหน้า Home
        saveToFirestore(
            birthdate = birthStr,
            age = age,
            sex = sex.name,
            heightCm = height,
            weightKg = weight,
            bloodType = blood,
            activityLabel = actLabel,
            activityFactor = factor,
            bmr = bmr,
            tdee = tdee
        )
    }

    private fun saveToFirestore(
        birthdate: String,
        age: Int,
        sex: String,
        heightCm: Double,
        weightKg: Double,
        bloodType: String,
        activityLabel: String,
        activityFactor: Double,
        bmr: Double,
        tdee: Double
    ) {
        val uid = Firebase.auth.currentUser?.uid
        if (uid == null) {
            toast("Not logged in")
            return
        }

        // กันกดซ้ำตอนเซฟ
        btnOk.isEnabled = false

        val data = hashMapOf(
            "birthdate" to birthdate,
            "ageYears" to age,
            "sex" to sex, // "MALE"/"FEMALE"
            "heightCm" to heightCm,
            "weightKg" to weightKg,
            "bloodType" to bloodType,
            "activityLabel" to activityLabel, // เก็บข้อความทั้งบรรทัดไว้ด้วย
            "activityFactor" to activityFactor, // และเก็บค่าที่ใช้คำนวณ
            "bmr" to bmr,
            "tdee" to tdee,
            "updatedAt" to com.google.firebase.Timestamp.now()
        )

        // โครงสร้าง: users/{uid}  (merge เผื่อมีฟิลด์อื่นในอนาคต)
        Firebase.firestore.collection("users")
            .document(uid)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                toast("Saved ✅")
                goHome()
            }
            .addOnFailureListener { e ->
                btnOk.isEnabled = true
                toast("Save failed: ${e.message}")
            }
    }

    private fun goHome() {
        // เคลียร์ stack เล็กน้อย ป้องกันกดย้อนกลับแล้วกลับมาหน้านี้
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
        finish() // ปิดหน้านี้
    }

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

    // +++ โค้ดใหม่ที่เพิ่มเข้ามา +++
    private fun activityFactorFromLabel(label: String): Double {
        val s = label.lowercase(Locale.getDefault())
        return when {
            // นั่งๆ นอนๆ
            "sedentary" in s || "little or no exercise" in s -> 1.2
            // เบา 1–3 วัน/สัปดาห์
            "lightly active" in s || "exercise 1-3" in s -> 1.375
            // กลาง 3–5 วัน/สัปดาห์
            "moderately active" in s || "exercise 3-5" in s -> 1.55
            // หนัก 6–7 วัน/สัปดาห์
            "very active" in s || "exercise 6-7" in s -> 1.725
            // หนักมาก และทำงานใช้แรง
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
