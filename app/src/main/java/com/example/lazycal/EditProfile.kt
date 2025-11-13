package com.example.lazycal

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.text.HtmlCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.button.MaterialButton
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.*
import android.text.InputType
import android.widget.EditText
import android.view.Gravity
import android.view.View
import com.google.android.material.textfield.TextInputLayout
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.firebase.auth.EmailAuthProvider

class EditProfile : AppCompatActivity() {

    // Firestore
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val userId: String get() = auth.currentUser?.uid ?: "demoUser1"

    // Views
    // Username dropdown
    private lateinit var tilUsernameInput: TextInputLayout
    private lateinit var etUsernameInput: TextInputEditText
    // Change password dropdown
    private lateinit var layoutChangePassword: LinearLayout
    private lateinit var etOldPassword: TextInputEditText
    private lateinit var etNewPassword: TextInputEditText
    private lateinit var etConfirmPassword: TextInputEditText

    // Height / Weight / Target dropdown
    private lateinit var tilHeightInput: TextInputLayout
    private lateinit var etHeightInput: TextInputEditText

    private lateinit var tilWeightInput: TextInputLayout
    private lateinit var etWeightInput: TextInputEditText

    private lateinit var tilTargetInput: TextInputLayout
    private lateinit var etTargetInput: TextInputEditText
    private lateinit var tvBirth: TextView
    private lateinit var tvGender: TextView
    private lateinit var tvBlood: TextView
    private lateinit var tvHeight: TextView
    private lateinit var tvWeight: TextView
    private lateinit var tvTarget: TextView
    private lateinit var tvPolicy: TextView
    private lateinit var iconGender: ImageView
    private val thai = Locale("th", "TH")
    private var dobCal = Calendar.getInstance()

    // ★ Username views
    private lateinit var tvCurrentUsername: TextView

    private fun formatBirth(cal: Calendar): String =
        SimpleDateFormat("dd/MM/yyyy", thai).format(cal.time)
    private lateinit var tvActivityLevel: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_profile)

        // ★ current name

        //current name
        tvCurrentUsername = findViewById(R.id.tvCurrentUsernameValue)

        // Toolbar
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        //  password
        layoutChangePassword = findViewById(R.id.layoutChangePassword)
        etOldPassword = findViewById(R.id.etOldPassword)
        etNewPassword = findViewById(R.id.etNewPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)

        // bind views
        tvBirth  = findViewById(R.id.tvBirthValue)
        tvGender = findViewById(R.id.tvGenderValue)
        tvBlood  = findViewById(R.id.tvBloodValue)
        tvHeight = findViewById(R.id.tvHeightValue)
        tvWeight = findViewById(R.id.tvWeightValue)
        tvTarget = findViewById(R.id.tvTargetWeightValue)
        tvPolicy = findViewById(R.id.tvPolicyValue)
        iconGender = findViewById(R.id.iconGender)
        tvActivityLevel = findViewById(R.id.tvActivityLevelValue)
        tilUsernameInput = findViewById(R.id.tilUsernameInput)
        etUsernameInput  = findViewById(R.id.etUsernameInput)
        tilHeightInput = findViewById(R.id.tilHeightInput)
        etHeightInput  = findViewById(R.id.etHeightInput)
        tilWeightInput = findViewById(R.id.tilWeightInput)
        etWeightInput  = findViewById(R.id.etWeightInput)
        tilTargetInput = findViewById(R.id.tilTargetInput)
        etTargetInput  = findViewById(R.id.etTargetInput)
        // end icon ของ Username → confirm แล้วปิด dropdown
        tilUsernameInput.setEndIconOnClickListener {
            confirmTextDropdown(
                container = tilUsernameInput,
                editText = etUsernameInput,
                label = tvCurrentUsername
            )
        }
        // Height
        tilHeightInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = tilHeightInput,
                editText = etHeightInput,
                label = tvHeight,
                suffix = " cm.",
                min = 120.0,
                max = 220.0
            )
        }
        // Weight
        tilWeightInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = tilWeightInput,
                editText = etWeightInput,
                label = tvWeight,
                suffix = " kg.",
                min = 30.0,
                max = 200.0
            )
        }
        // Weight goal
        tilTargetInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = tilTargetInput,
                editText = etTargetInput,
                label = tvTarget,
                suffix = " kg.",
                min = 30.0,
                max = 200.0
            )
        }

        // click handlers
        // Username → dropdown
        findViewById<LinearLayout>(R.id.rowUsername).setOnClickListener {
            toggleTextDropdown(
                container = tilUsernameInput,
                editText = etUsernameInput,
                labelTextView = tvCurrentUsername
            )
        }
        // กด row → เปิด/ปิด dropdown เปลี่ยน password
        findViewById<LinearLayout>(R.id.rowChangePassword).setOnClickListener {
            toggleChangePasswordDropdown()
        }

        // กด icon ✔ ที่ช่อง confirm → เปลี่ยนรหัสผ่าน
        findViewById<TextInputLayout>(R.id.tilConfirmPassword).setEndIconOnClickListener {
            changePassword()
        }

        findViewById<LinearLayout>(R.id.rowBirth).setOnClickListener { pickDate() }
        findViewById<LinearLayout>(R.id.rowGender).setOnClickListener { pickGender() }
        findViewById<LinearLayout>(R.id.rowBlood).setOnClickListener { pickList("Bloodtype", arrayOf("A","B","AB","O")) { tvBlood.text = it } }
        // Height
        findViewById<LinearLayout>(R.id.rowHeight).setOnClickListener {
            toggleNumberDropdown(
                container = tilHeightInput,
                editText = etHeightInput,
                labelTextView = tvHeight,
                suffix = " cm.",
                min = 120,
                max = 220
            )
        }
        // Weight
        findViewById<LinearLayout>(R.id.rowWeight).setOnClickListener {
            toggleNumberDropdown(
                container = tilWeightInput,
                editText = etWeightInput,
                labelTextView = tvWeight,
                suffix = " kg.",
                min = 30,
                max = 200
            )
        }
        // Weight goal
        findViewById<LinearLayout>(R.id.rowTargetWeight).setOnClickListener {
            toggleNumberDropdown(
                container = tilTargetInput,
                editText = etTargetInput,
                labelTextView = tvTarget,
                suffix = " kg.",
                min = 30,
                max = 200
            )
        }
        findViewById<LinearLayout>(R.id.rowPolicy).setOnClickListener { pickList("Eating Goal", arrayOf("High Carb","High Protien","Low Fat","Balance")) { tvPolicy.text = it } }

        // load + save
        findViewById<LinearLayout>(R.id.rowActivityLevel).setOnClickListener {
            pickList(
                "Activity Level",
                arrayOf(
                    "Sedentary (Little or no exercise)",
                    "Lightly Active (1–3 days/week)",
                    "Moderately Active (3–5 days/week)",
                    "Very Active (6–7 days/week)",
                    "Extra Active (Very hard exercise)"
                )
            ) { selected ->
                tvActivityLevel.text = selected
            }
        }
        // load current profile from Firestore
        loadProfile()
        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { saveProfile() }
    }
    private fun toggleTextDropdown(
        container: View,
        editText: TextInputEditText,
        labelTextView: TextView
    ) {
        val parent = findViewById<androidx.coordinatorlayout.widget.CoordinatorLayout>(R.id.main)
        TransitionManager.beginDelayedTransition(parent, AutoTransition())

        if (container.visibility == View.GONE) {
            // เปิด dropdown → ดึงค่าจาก label มาใส่ช่อง
            editText.setText(labelTextView.text?.toString().orEmpty())
            editText.setSelection(editText.text?.length ?: 0)
            container.visibility = View.VISIBLE
            editText.requestFocus()
        } else {
            // ถ้าเปิดอยู่แล้ว กด row ซ้ำก็แค่โฟกัสช่อง ไม่ต้องปิด
            editText.requestFocus()
        }
    }

    private fun toggleNumberDropdown(
        container: View,
        editText: TextInputEditText,
        labelTextView: TextView,
        suffix: String,
        min: Int,
        max: Int
    ) {
        val parent = findViewById<androidx.coordinatorlayout.widget.CoordinatorLayout>(R.id.main)
        TransitionManager.beginDelayedTransition(parent, AutoTransition())

        if (container.visibility == View.GONE) {
            // เปิด: ดึงเลขปัจจุบันจาก label (รองรับทศนิยม)
            val current = extractNumber(labelTextView.text.toString())
            val startValue = if (current in min.toDouble()..max.toDouble())
                current
            else
                min.toDouble()

            editText.setText(trim0(startValue))
            editText.setSelection(editText.text?.length ?: 0)
            container.visibility = View.VISIBLE
            editText.requestFocus()
        } else {
            // เปิดอยู่แล้ว → ขอแค่โฟกัสช่อง
            editText.requestFocus()
        }
    }



    // ---------- pickers ----------
    private fun pickDate() {
        DatePickerDialog(
            this,
            { _, y, m, d ->
                dobCal.set(y, m, d)
                tvBirth.text = formatBirth(dobCal)
            },
            dobCal.get(Calendar.YEAR),
            dobCal.get(Calendar.MONTH),
            dobCal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun pickGender() {
        val options = arrayOf("male", "female")
        MaterialAlertDialogBuilder(this)
            .setTitle("gender")
            .setItems(options) { _, i ->
                tvGender.text = options[i]
                when (options[i]) {
                    "male"  -> iconGender.setImageResource(R.drawable.ic_male)
                    "female" -> iconGender.setImageResource(R.drawable.ic_female)
                    else   -> iconGender.setImageResource(R.drawable.ic_person)
                }
            }.show()
    }

    private fun pickList(title: String, items: Array<String>, onPicked: (String) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(items) { _, i -> onPicked(items[i]) }
            .show()
    }


    private fun extractInt(text: String): Int = text.filter { it.isDigit() }.toIntOrNull() ?: 0
    // ดึงเลขตัวแรกจาก string รองรับทศนิยม เช่น 170, 170.5
    private fun extractNumber(text: String): Double {
        val match = Regex("""-?\d+(\.\d+)?""").find(text)
        return match?.value?.toDoubleOrNull() ?: 0.0
    }

    private fun trim0(d: Double): String =
        if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    // เปลี่ยนรหัสผ่าน
    private fun toggleChangePasswordDropdown() {
        val parent = findViewById<androidx.coordinatorlayout.widget.CoordinatorLayout>(R.id.main)
        TransitionManager.beginDelayedTransition(parent, AutoTransition())

        layoutChangePassword.visibility =
            if (layoutChangePassword.visibility == View.GONE) View.VISIBLE
            else View.GONE
    }

    private fun changePassword() {
        val oldPw = etOldPassword.text?.toString()?.trim().orEmpty()
        val newPw = etNewPassword.text?.toString()?.trim().orEmpty()
        val confirmPw = etConfirmPassword.text?.toString()?.trim().orEmpty()

        if (oldPw.isEmpty() || newPw.isEmpty() || confirmPw.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPw.length < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPw != confirmPw) {
            Toast.makeText(this, "New password and confirm do not match", Toast.LENGTH_SHORT).show()
            return
        }

        val user = auth.currentUser
        val email = user?.email
        if (user == null || email == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show()
            return
        }

        // ใช้ old password re-auth ก่อน (ตาม requirement ของ Firebase)
        val credential = EmailAuthProvider.getCredential(email, oldPw)

        user.reauthenticate(credential)
            .addOnSuccessListener {
                user.updatePassword(newPw)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Password updated", Toast.LENGTH_SHORT).show()

                        // เคลียร์ช่อง & ปิด dropdown
                        etOldPassword.text?.clear()
                        etNewPassword.text?.clear()
                        etConfirmPassword.text?.clear()
                        layoutChangePassword.visibility = View.GONE
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Update failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Old password is incorrect", Toast.LENGTH_SHORT).show()
            }
    }


    // ---------- Firestore ----------
    private fun loadProfile() {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                // ★ Username (รองรับกรณีไม่มี -> fallback จาก displayName/email)
                val username = doc.getString("username")
                    ?: auth.currentUser?.displayName
                    ?: auth.currentUser?.email?.substringBefore('@')
                    ?: "User"

                tvCurrentUsername.text = username


                // ★ Birth: รองรับทั้ง "birth" (Timestamp) และ "birthdate" (String: YYYY/MM/DD หรือ YYYY-MM-DD)
                when {
                    doc.contains("birth") && doc.getTimestamp("birth") != null -> {
                        val ts = doc.getTimestamp("birth")!!
                        dobCal.time = ts.toDate()
                        tvBirth.text = formatBirth(dobCal)
                    }
                    doc.contains("birthdate") && (doc.getString("birthdate") != null) -> {
                        val s = doc.getString("birthdate")!!
                        val parts = s.replace("-", "/").split("/")
                        if (parts.size == 3) {
                            val y = parts[0].toIntOrNull()
                            val m = parts[1].toIntOrNull()
                            val d = parts[2].toIntOrNull()
                            if (y != null && m != null && d != null) {
                                dobCal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
                                tvBirth.text = formatBirth(dobCal)
                            }
                        }
                    }
                }

                // ★ Gender/Sex: รองรับทั้ง "gender"(male/female) และ "sex"(MALE/FEMALE)
                val genderRaw = doc.getString("gender")
                    ?: doc.getString("sex")?.lowercase(Locale.getDefault())
                tvGender.text = when (genderRaw?.lowercase(Locale.getDefault())) {
                    "male", "m", "ชาย", "male " -> "male"
                    "female", "f", "หญิง", "female " -> "female"
                    else -> "not specify"
                }
                when (tvGender.text.toString()) {
                    "male"  -> iconGender.setImageResource(R.drawable.ic_male)
                    "female" -> iconGender.setImageResource(R.drawable.ic_female)
                    else   -> iconGender.setImageResource(R.drawable.ic_person)
                }

                tvBlood.text  = doc.getString("bloodType") ?: "A"

                // ★ Height: อาจถูกเก็บเป็น Long/Double ต่างเวอร์ชัน
                (doc.getDouble("heightCm")
                    ?: doc.getLong("heightCm")?.toDouble())
                    ?.let { tvHeight.text = "${trim0(it)} cm." }

                // ★ Weight: รองรับ Double/Long
                (doc.getDouble("weightKg")
                    ?: doc.getLong("weightKg")?.toDouble())
                    ?.let { tvWeight.text = "${trim0(it)} kg." }

                (doc.getDouble("targetKg")
                    ?: doc.getLong("targetKg")?.toDouble())
                    ?.let { tvTarget.text = "${trim0(it)} kg." }

                val goalKey = doc.getString("eatingGoal") ?: "balance"

                val label = when (goalKey) {
                    "high_carb" -> "High Carb"
                    "high_protein" -> "High Protein"
                    "low_fat" -> "Low Fat"
                    else -> "Balance"
                }

                tvPolicy.text = label
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "โหลดข้อมูลไม่สำเร็จ: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveProfile() {

        // 1) ถ้า dropdown username ยังเปิดอยู่ให้ดึงค่ามาใส่ label
        if (tilUsernameInput.visibility == View.VISIBLE) {
            val name = etUsernameInput.text?.toString()?.trim().orEmpty()
            if (name.isNotEmpty()) {
                tvCurrentUsername.text = name
            }
        }

        // 2) ดึงเลขจากช่อง height/weight/target ถ้ายังเปิดอยู่
        syncNumberFromDropdown(tilHeightInput, etHeightInput, tvHeight, " cm.")
        syncNumberFromDropdown(tilWeightInput, etWeightInput, tvWeight, " kg.")
        syncNumberFromDropdown(tilTargetInput, etTargetInput, tvTarget, " kg.")

        // ---------- ดึงค่าจาก UI ----------
        val gender = tvGender.text.toString()
        val heightCm = extractNumber(tvHeight.text.toString())
        val weightKg = extractNumber(tvWeight.text.toString())
        val targetKg = extractNumber(tvTarget.text.toString())
        val activityLabel = tvActivityLevel.text.toString()
        val dietPolicyLabel = tvPolicy.text.toString()

        // อายุจาก dobCal (ปี)
        val ageYears = calcAgeFromDobCal()

        // sex สำหรับสูตร BMR
        val sexEnum = when (gender.lowercase(Locale.getDefault())) {
            "male" -> Sex.MALE
            "female" -> Sex.FEMALE
            else -> Sex.FEMALE
        }

        // factor ตาม Activity Level
        val activityFactor = activityFactorFromLabel(activityLabel)

        // คำนวณ BMR / TDEE (ถ้าข้อมูลพอ)
        val bmr = if (heightCm > 0 && weightKg > 0 && ageYears > 0) {
            bmrMifflinStJeor(weightKg, heightCm, ageYears, sexEnum)
        } else 0.0

        val tdee = if (bmr > 0) bmr * activityFactor else 0.0

        // แปลง Eating Goal เป็น key ใช้ใน HomeActivity
        val eatingGoalKey = when (tvPolicy.text.toString()) {
            "High Carb" -> "high_carb"
            "High Protien", "High Protein" -> "high_protein"
            "Low Fat" -> "low_fat"
            else -> "balance"
        }

        // ---------- เตรียม data สำหรับ Firestore ----------
        val data = mutableMapOf<String, Any>(
            // ข้อมูลทั่วไป
            "username"      to tvCurrentUsername.text.toString().trim(),
            "birth"         to Timestamp(dobCal.time),
            "gender"        to gender,
            "bloodType"     to tvBlood.text.toString(),
            "heightCm"      to heightCm,
            "weightKg"      to weightKg,
            "targetKg"      to targetKg,
//            "dietPolicy"    to dietPolicyLabel,   // label สวยๆ เอาไว้โชว์
            "activityLevel" to activityLabel,     // ใช้โชว์ในหน้า Edit
            "updatedAt"     to Timestamp.now(),

            // ของใหม่ที่ Home/Specify ใช้จริง
            "activityFactor" to activityFactor,
            "eatingGoal"     to eatingGoalKey,    // key สำหรับคำนวณ macro
            "sex"            to sexEnum.name      // "MALE"/"FEMALE"
        )

        if (ageYears > 0) data["ageYears"] = ageYears
        if (bmr > 0)      data["bmr"]      = bmr
        if (tdee > 0)     data["tdee"]     = tdee

        val btn = findViewById<MaterialButton>(R.id.btnSave)
        btn.isEnabled = false

        db.collection("users").document(userId)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(this, "บันทึกเรียบร้อย", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "บันทึกไม่สำเร็จ: ${e.message}", Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener {
                btn.isEnabled = true
            }
    }


    private fun syncNumberFromDropdown(
        container: View,
        editText: TextInputEditText,
        label: TextView,
        suffix: String
    ) {
        if (container.visibility == View.VISIBLE) {
            val value = editText.text?.toString()?.toDoubleOrNull()
            if (value != null) {
                label.text = "${trim0(value)}$suffix"
            }
        }
    }
    private fun confirmTextDropdown(
        container: View,
        editText: TextInputEditText,
        label: TextView
    ) {
        val text = editText.text?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) {
            label.text = text
        }
        container.visibility = View.GONE
    }

    private fun confirmNumberDropdown(
        container: View,
        editText: TextInputEditText,
        label: TextView,
        suffix: String,
        min: Double,
        max: Double
    ) {
        val value = editText.text?.toString()?.toDoubleOrNull()
        if (value != null && value in min..max) {
            label.text = "${trim0(value)}$suffix"
            container.visibility = View.GONE
        } else {
            Toast.makeText(
                this,
                "Please enter a number between $min and $max",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    // ---------- Helper สำหรับคำนวณ ----------

    private enum class Sex { MALE, FEMALE }

    // คำนวณอายุจาก dobCal (ปี)
    private fun calcAgeFromDobCal(): Int {
        val today = Calendar.getInstance()
        val birth = dobCal

        var age = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) {
            age--
        }
        if (age < 0) age = 0
        if (age > 120) age = 120
        return age
    }

    private fun activityFactorFromLabel(label: String): Double {
        val s = label.lowercase(Locale.getDefault())
        return when {
            "sedentary" in s || "little or no exercise" in s -> 1.2
            "lightly active" in s || "1–3" in s || "1-3" in s -> 1.375
            "moderately active" in s || "3–5" in s || "3-5" in s -> 1.55
            "very active" in s || "6–7" in s || "6-7" in s -> 1.725
            "extra active" in s || "very hard exercise" in s -> 1.9
            else -> 1.2
        }
    }

    private fun bmrMifflinStJeor(
        weightKg: Double,
        heightCm: Double,
        ageYears: Int,
        sex: Sex
    ): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
        return if (sex == Sex.MALE) base + 5.0 else base - 161.0
    }

} //class


