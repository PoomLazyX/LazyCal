package com.example.lazycal

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*

class SpecifyActivity : AppCompatActivity() {

    // Firebase
    private lateinit var auth: FirebaseAuth
    private val db = Firebase.firestore

    // Views (ไม่มีช่องกรอกชื่อที่นี่)
    private lateinit var etBirthdate: TextInputEditText
    private lateinit var rgSex: RadioGroup
    private lateinit var etHeight: EditText
    private lateinit var etWeight: EditText
    private lateinit var spinnerBloodType: Spinner
    private lateinit var btnOk: com.google.android.material.button.MaterialButton

    private val dobFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())

    // รับชื่อที่ส่งมาจาก Register
    private var passedName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_specify)

        auth = Firebase.auth

        // ✅ รับค่าชื่อโดยใช้คีย์ "etname" (และ fallback "username" เผื่อโค้ดเดิม)
        passedName = intent.getStringExtra("etname")
            ?: intent.getStringExtra("username")
                    ?: auth.currentUser?.displayName   // เผื่อมีตั้งใน Auth

        // bind views
        etBirthdate = findViewById(R.id.etBirthdate)
        rgSex = findViewById(R.id.rgSex)
        etHeight = findViewById(R.id.etHeight)
        etWeight = findViewById(R.id.etWeight)
        spinnerBloodType = findViewById(R.id.spinnerBloodType)
        btnOk = findViewById(R.id.btnOk)

        setupBirthdatePicker()
        setupBloodTypeSpinner()

        btnOk.setOnClickListener { saveProfileAndGoHome() }

        val btnOk: Button = findViewById(R.id.btnOk)


        // เอฟเฟกต์โฮเวอร์/กด ให้ทุกปุ่ม
        listOf(btnOk).forEach { b ->
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }
    }

    private fun setupBirthdatePicker() {
        val til = etBirthdate.parent.parent as TextInputLayout

        val constraints = CalendarConstraints.Builder()
            .setStart(Calendar.getInstance().apply { set(1900, 0, 1) }.timeInMillis)
            .setEnd(System.currentTimeMillis())
            .setValidator(DateValidatorPointBackward.now())
            .build()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select birthdate")
            .setCalendarConstraints(constraints)
            .build()

        val showPicker = { picker.show(supportFragmentManager, "dob") }
        etBirthdate.setOnClickListener { showPicker() }
        til.setEndIconOnClickListener { showPicker() }

        picker.addOnPositiveButtonClickListener { millis ->
            etBirthdate.setText(dobFormat.format(Date(millis)))
        }
    }

    private fun setupBloodTypeSpinner() {
        val items = resources.getStringArray(R.array.blood_types).toMutableList()
        val adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_item, items
        ) {
            override fun isEnabled(position: Int) = position != 0
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(if (position == 0) Color.GRAY else Color.BLACK)
                return v
            }
        }
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerBloodType.adapter = adapter
        spinnerBloodType.setSelection(0)
    }

    private fun saveProfileAndGoHome() {
        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(this, "ยังไม่ได้ล็อกอิน", Toast.LENGTH_LONG).show()
            return
        }

        val username = passedName?.trim().orEmpty()   // ← ใช้ชื่อที่รับมาด้วยคีย์ etname
        val birthdateStr = etBirthdate.text?.toString()?.trim().orEmpty()
        val heightStr = etHeight.text.toString().trim()
        val weightStr = etWeight.text.toString().trim()
        val selectedSexId = rgSex.checkedRadioButtonId
        val bloodType = spinnerBloodType.selectedItem?.toString().orEmpty()

        // validate
        if (username.isEmpty()) {  // กันกรณี Register ไม่ได้ส่งมา
            Toast.makeText(this, "ไม่พบชื่อจากการสมัคร", Toast.LENGTH_LONG).show()
            return
        }
        if (birthdateStr.isEmpty()) { etBirthdate.error = "เลือกวันเกิด"; etBirthdate.requestFocus(); return }
        if (selectedSexId == -1) { Toast.makeText(this, "โปรดเลือกเพศ", Toast.LENGTH_LONG).show(); return }
        if (spinnerBloodType.selectedItemPosition == 0) { Toast.makeText(this, "โปรดเลือกกรุ๊ปเลือด", Toast.LENGTH_LONG).show(); return }
        if (heightStr.isEmpty()) { etHeight.error = "กรอกส่วนสูง (ซม.)"; etHeight.requestFocus(); return }
        if (weightStr.isEmpty()) { etWeight.error = "กรอกน้ำหนัก (กก.)"; etWeight.requestFocus(); return }

        val height = heightStr.toDoubleOrNull()
        val weight = weightStr.toDoubleOrNull()
        if (height == null || height <= 0) { etHeight.error = "ส่วนสูงไม่ถูกต้อง"; etHeight.requestFocus(); return }
        if (weight == null || weight <= 0) { etWeight.error = "น้ำหนักไม่ถูกต้อง"; etWeight.requestFocus(); return }

        val sex = findViewById<RadioButton>(selectedSexId).text.toString()
        val sexLower = sex.lowercase(Locale.getDefault())

        val age = parseAgeFromDob(birthdateStr)
        if (age == null || age < 0 || age > 120) {
            etBirthdate.error = "รูปแบบวันเกิดไม่ถูกต้อง"; etBirthdate.requestFocus(); return
        }

        val heightM = height / 100.0
        val bmi = weight / (heightM * heightM)
        val bmr = if (sexLower == "ชาย" || sexLower == "male") {
            (10 * weight) + (6.25 * height) - (5 * age) + 5
        } else {
            (10 * weight) + (6.25 * height) - (5 * age) - 161
        }
        val tdee = bmr * 1.2

        val profile = hashMapOf(
            "uid" to user.uid,
            "username" to username,      // ← ใช้ค่าจาก etname ที่รับมา
            "email" to user.email,
            "birthdate" to birthdateStr,
            "age" to age,
            "sex" to sex,
            "height" to height,
            "weight" to weight,
            "bloodtype" to bloodType,
            "bmi" to bmi,
            "bmr" to bmr,
            "tdee" to tdee,
            "timestamp" to FieldValue.serverTimestamp()
        )

        setSaving(true)
        db.collection("user").document(user.uid)
            .set(profile)
            .addOnSuccessListener {
                Toast.makeText(this, "บันทึกข้อมูลสำเร็จ", Toast.LENGTH_SHORT).show()
                startActivity(
                    Intent(this, HomeActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
            .addOnFailureListener { e ->
                setSaving(false)
                Toast.makeText(this, "บันทึกข้อมูลไม่สำเร็จ: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun parseAgeFromDob(dob: String): Int? {
        return try {
            val birth = dobFormat.parse(dob) ?: return null
            val dobCal = Calendar.getInstance().apply { time = birth }
            val today = Calendar.getInstance()
            var age = today.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
            if (today.get(Calendar.DAY_OF_YEAR) < dobCal.get(Calendar.DAY_OF_YEAR)) age--
            age
        } catch (_: ParseException) {
            null
        }
    }

    private fun setSaving(saving: Boolean) {
        btnOk.isEnabled = !saving
        btnOk.alpha = if (saving) 0.6f else 1f
    }

    private fun addHoverGrowEffect(view: View, growTo: Float = 1.06f, duration: Long = 120L) {
        view.setOnHoverListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_HOVER_ENTER ->
                    v.animate().scaleX(growTo).scaleY(growTo).setDuration(duration).start()
                MotionEvent.ACTION_HOVER_EXIT  ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }

    private fun addPressShrinkEffect(view: View, shrinkTo: Float = 0.98f, duration: Long = 70L) {
        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(shrinkTo).scaleY(shrinkTo).setDuration(duration).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }
}
