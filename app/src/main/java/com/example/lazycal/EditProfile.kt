package com.example.lazycal

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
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
import android.view.View
import com.google.android.material.textfield.TextInputLayout
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.firebase.auth.EmailAuthProvider
import com.example.lazycal.databinding.ActivityEditProfileBinding

class EditProfile : AppCompatActivity() {

    // Firestore
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val userId: String get() = auth.currentUser?.uid ?: "demoUser1" // (ห้ามแก้)

    // View Binding
    private lateinit var binding: ActivityEditProfileBinding

    // ตัวแปร
    private val thai = Locale("th", "TH")
    private var dobCal = Calendar.getInstance()

    // <<< ⭐️ 1. เพิ่มตัวแปรเก็บ "ข้อมูลจริง" (Data Holders) ⭐️ >>>
    // เราจะใช้ตัวแปร 3 ตัวนี้เก็บ "ค่าข้อมูล" (อังกฤษ/Key) ที่ Logic ต้องการ
    // ส่วน TextViews (tvGender, tvPolicy) จะใช้สำหรับ "แสดงผล" (ไทย)
    private var currentGenderData: String = "female"
    private var currentActivityData: String = "Moderately Active (3–5 days/week)"
    private var currentEatingGoalKey: String = "balance"
    // <<< ⭐️ สิ้นสุดส่วนที่เพิ่ม ⭐️ >>>


    private fun formatBirth(cal: Calendar): String =
        SimpleDateFormat("dd/MM/yyyy", thai).format(cal.time)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Toolbar
        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // ดึง Suffix (หน่วย) จาก strings.xml
        val cmSuffix = getString(R.string.unit_cm)
        val kgSuffix = getString(R.string.unit_kg)

        // (Event Listeners สำหรับ tilUsernameInput, tilHeightInput ฯลฯ เหมือนเดิม)
        binding.tilUsernameInput.setEndIconOnClickListener {
            confirmTextDropdown(
                container = binding.tilUsernameInput,
                editText = binding.etUsernameInput,
                label = binding.tvCurrentUsernameValue
            )
        }
        binding.tilHeightInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = binding.tilHeightInput,
                editText = binding.etHeightInput,
                label = binding.tvHeightValue,
                suffix = cmSuffix,
                min = 120.0,
                max = 220.0
            )
        }
        binding.tilWeightInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = binding.tilWeightInput,
                editText = binding.etWeightInput,
                label = binding.tvWeightValue,
                suffix = kgSuffix,
                min = 30.0,
                max = 200.0
            )
        }
        binding.tilTargetInput.setEndIconOnClickListener {
            confirmNumberDropdown(
                container = binding.tilTargetInput,
                editText = binding.etTargetInput,
                label = binding.tvTargetWeightValue,
                suffix = kgSuffix,
                min = 30.0,
                max = 200.0
            )
        }

        // (Event Listeners สำหรับ rowUsername, rowChangePassword ฯลฯ เหมือนเดิม)
        binding.rowUsername.setOnClickListener {
            toggleTextDropdown(
                container = binding.tilUsernameInput,
                editText = binding.etUsernameInput,
                labelTextView = binding.tvCurrentUsernameValue
            )
        }
        binding.rowChangePassword.setOnClickListener {
            toggleChangePasswordDropdown()
        }
        binding.tilConfirmPassword.setEndIconOnClickListener {
            changePassword()
        }
        binding.rowBirth.setOnClickListener { pickDate() }

        // <<< ⭐️ 2. แก้ไข Click Handlers (Pickers) ⭐️ >>>
        binding.rowGender.setOnClickListener { pickGender() } // (ดูฟังก์ชัน pickGender ที่แก้ไข)

        // (rowBlood, rowHeight, rowWeight, rowTargetWeight เหมือนเดิม)
        binding.rowBlood.setOnClickListener {
            pickList(getString(R.string.bloodtype), arrayOf("A","B","AB","O")) {
                binding.tvBloodValue.text = it
            }
        }
        binding.rowHeight.setOnClickListener {
            toggleNumberDropdown(
                container = binding.tilHeightInput,
                editText = binding.etHeightInput,
                labelTextView = binding.tvHeightValue,
                suffix = cmSuffix,
                min = 120,
                max = 220
            )
        }
        binding.rowWeight.setOnClickListener {
            toggleNumberDropdown(
                container = binding.tilWeightInput,
                editText = binding.etWeightInput,
                labelTextView = binding.tvWeightValue,
                suffix = kgSuffix,
                min = 30,
                max = 200
            )
        }
        binding.rowTargetWeight.setOnClickListener {
            toggleNumberDropdown(
                container = binding.tilTargetInput,
                editText = binding.etTargetInput,
                labelTextView = binding.tvTargetWeightValue,
                suffix = kgSuffix,
                min = 30,
                max = 200
            )
        }

        // <<< ⭐️ 2.1 แก้ไข rowPolicy (Eating Goal) ⭐️ >>>
        binding.rowPolicy.setOnClickListener {
            // (UI) ข้อความไทย
            val displayOptions = arrayOf(
                getString(R.string.policy_high_carb),
                getString(R.string.policy_high_protein),
                getString(R.string.policy_low_fat),
                getString(R.string.policy_balance)
            )
            // (Data) Keys ที่ Logic ต้องการ
            val dataOptionsKeys = arrayOf("high_carb", "high_protein", "low_fat", "balance")

            pickList(getString(R.string.eating_goals), displayOptions) { selectedUI ->
                val index = displayOptions.indexOf(selectedUI)
                if (index != -1) {
                    currentEatingGoalKey = dataOptionsKeys[index] // 1. เก็บ "ข้อมูล" (Key)
                    binding.tvPolicyValue.text = selectedUI        // 2. แสดงผล "UI" (ไทย)
                }
            }
        }

        // <<< ⭐️ 2.2 แก้ไข rowActivityLevel ⭐️ >>>
        binding.rowActivityLevel.setOnClickListener {
            // (UI) ข้อความไทย
            val displayOptions = arrayOf(
                getString(R.string.activity_level_sedentary),
                getString(R.string.activity_level_light),
                getString(R.string.activity_level_moderate),
                getString(R.string.activity_level_very),
                getString(R.string.activity_level_extra)
            )
            // (Data) ข้อความอังกฤษ ที่ Logic (activityFactorFromLabel) ต้องการ
            val dataOptions = arrayOf(
                "Sedentary (Little or no exercise)",
                "Lightly Active (1–3 days/week)",
                "Moderately Active (3–5 days/week)",
                "Very Active (6–7 days/week)",
                "Extra Active (Very hard exercise)"
            )

            pickList(getString(R.string.activity_level), displayOptions) { selectedUI ->
                val index = displayOptions.indexOf(selectedUI)
                if (index != -1) {
                    currentActivityData = dataOptions[index] // 1. เก็บ "ข้อมูล" (อังกฤษ)
                    binding.tvActivityLevelValue.text = selectedUI // 2. แสดงผล "UI" (ไทย)
                }
            }
        }

        loadProfile()
        binding.btnSave.setOnClickListener { saveProfile() }
    }

    // (toggleTextDropdown, toggleNumberDropdown เหมือนเดิม)
    private fun toggleTextDropdown(
        container: View,
        editText: TextInputEditText,
        labelTextView: TextView
    ) {
        TransitionManager.beginDelayedTransition(binding.main, AutoTransition())
        if (container.visibility == View.GONE) {
            editText.setText(labelTextView.text?.toString().orEmpty())
            editText.setSelection(editText.text?.length ?: 0)
            container.visibility = View.VISIBLE
            editText.requestFocus()
        } else {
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
        TransitionManager.beginDelayedTransition(binding.main, AutoTransition())
        if (container.visibility == View.GONE) {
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
            editText.requestFocus()
        }
    }


    // ---------- pickers ----------
    private fun pickDate() {
        DatePickerDialog(
            this,
            { _, y, m, d ->
                dobCal.set(y, m, d)
                binding.tvBirthValue.text = formatBirth(dobCal)
            },
            dobCal.get(Calendar.YEAR),
            dobCal.get(Calendar.MONTH),
            dobCal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // <<< ⭐️ 2.3 แก้ไข pickGender ⭐️ >>>
    private fun pickGender() {
        val dataOptions = arrayOf("male", "female") // (Data)
        val displayOptions = arrayOf( // (UI)
            getString(R.string.gender_male),
            getString(R.string.gender_female)
        )

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.profile_gender_title)) // (UI)
            .setItems(displayOptions) { _, i ->

                currentGenderData = dataOptions[i] // 1. เก็บ "ข้อมูล" (อังกฤษ)
                binding.tvGenderValue.text = displayOptions[i]  // 2. แสดงผล "UI" (ไทย)

                when (currentGenderData) { // (Logic ใช้ตัวแปรข้อมูล)
                    "male"  -> binding.iconGender.setImageResource(R.drawable.ic_male)
                    "female" -> binding.iconGender.setImageResource(R.drawable.ic_female)
                    else   -> binding.iconGender.setImageResource(R.drawable.ic_person)
                }
            }.show()
    }

    private fun pickList(title: String, items: Array<String>, onPicked: (String) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setItems(items) { _, i -> onPicked(items[i]) }
            .show()
    }


    // (extractInt, extractNumber, trim0 เหมือนเดิม)
    private fun extractInt(text: String): Int = text.filter { it.isDigit() }.toIntOrNull() ?: 0
    private fun extractNumber(text: String): Double {
        val match = Regex("""-?\d+(\.\d+)?""").find(text) // (ห้ามแก้)
        return match?.value?.toDoubleOrNull() ?: 0.0
    }
    private fun trim0(d: Double): String =
        if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()


    private fun toggleChangePasswordDropdown() {
        TransitionManager.beginDelayedTransition(binding.main, AutoTransition())
        binding.layoutChangePassword.visibility =
            if (binding.layoutChangePassword.visibility == View.GONE) View.VISIBLE
            else View.GONE
    }

    // (changePassword เหมือนเดิม - Toast เป็นไทยอยู่แล้ว)
    private fun changePassword() {
        val oldPw = binding.etOldPassword.text?.toString()?.trim().orEmpty()
        val newPw = binding.etNewPassword.text?.toString()?.trim().orEmpty()
        val confirmPw = binding.etConfirmPassword.text?.toString()?.trim().orEmpty()

        if (oldPw.isEmpty() || newPw.isEmpty() || confirmPw.isEmpty()) {
            Toast.makeText(this, getString(R.string.error_please_fill_all_fields), Toast.LENGTH_SHORT).show()
            return
        }
        if (newPw.length < 6) {
            Toast.makeText(this, getString(R.string.error_password_too_short), Toast.LENGTH_SHORT).show()
            return
        }
        if (newPw != confirmPw) {
            Toast.makeText(this, getString(R.string.error_password_mismatch), Toast.LENGTH_SHORT).show()
            return
        }
        val user = auth.currentUser
        val email = user?.email
        if (user == null || email == null) {
            Toast.makeText(this, getString(R.string.error_user_not_logged_in), Toast.LENGTH_SHORT).show()
            return
        }
        val credential = EmailAuthProvider.getCredential(email, oldPw)
        user.reauthenticate(credential)
            .addOnSuccessListener {
                user.updatePassword(newPw)
                    .addOnSuccessListener {
                        Toast.makeText(this, getString(R.string.success_password_updated), Toast.LENGTH_SHORT).show()
                        binding.etOldPassword.text?.clear()
                        binding.etNewPassword.text?.clear()
                        binding.etConfirmPassword.text?.clear()
                        binding.layoutChangePassword.visibility = View.GONE
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, getString(R.string.error_update_failed, e.message), Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, getString(R.string.error_old_password_incorrect), Toast.LENGTH_SHORT).show()
            }
    }

    // <<< ⭐️ 3. เพิ่ม Helper แปลภาษา (Data -> UI) ⭐️ >>>
    /**
     * Helper: แปล Key (เช่น "high_protein") เป็นข้อความ UI (เช่น "โปรตีนสูง")
     */
    private fun eatingGoalKeyToThai(key: String): String {
        return when (key) {
            "high_carb" -> getString(R.string.policy_high_carb)
            "high_protein" -> getString(R.string.policy_high_protein)
            "low_fat" -> getString(R.string.policy_low_fat)
            else -> getString(R.string.policy_balance)
        }
    }

    /**
     * Helper: แปล Data Label (เช่น "Sedentary...") เป็นข้อความ UI (เช่น "ไม่ออกกำลังกาย")
     */
    private fun activityLabelToThai(label: String): String {
        val s = label.lowercase(Locale.getDefault())
        return when {
            "sedentary" in s -> getString(R.string.activity_level_sedentary)
            "lightly active" in s -> getString(R.string.activity_level_light)
            "moderately active" in s -> getString(R.string.activity_level_moderate)
            "very active" in s -> getString(R.string.activity_level_very)
            "extra active" in s -> getString(R.string.activity_level_extra)
            else -> getString(R.string.activity_level_moderate) // ค่าเริ่มต้นถ้าไม่ตรง
        }
    }

    // ---------- Firestore ----------

    // <<< ⭐️ 4. แก้ไข loadProfile (สำคัญมาก) ⭐️ >>>
    private fun loadProfile() {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                // (Username)
                val username = doc.getString("username")
                    ?: auth.currentUser?.displayName
                    ?: auth.currentUser?.email?.substringBefore('@')
                    ?: getString(R.string.default_username)
                binding.tvCurrentUsernameValue.text = username


                // <<< ⭐️⭐️⭐️ 1. แก้ไขส่วน WHEN ของวันเกิดตรงนี้ ⭐️⭐️⭐️ >>>
                when {
                    // (แบบที่ 1) ตรวจสอบ "birth" (Timestamp) - (เผื่อข้อมูลเก่า)
                    doc.contains("birth") && doc.getTimestamp("birth") != null -> {
                        val ts = doc.getTimestamp("birth")!!
                        dobCal.time = ts.toDate()
                        binding.tvBirthValue.text = formatBirth(dobCal)
                    }

                    // (แบบที่ 2) ตรวจสอบ "birthdate" (String) - (จากหน้า SpecifyActivity)
                    // (นี่คือส่วนที่ผมเผลอทำหล่นไปครับ)
                    doc.contains("birthdate") && (doc.getString("birthdate") != null) -> {
                        val s = doc.getString("birthdate")!! // เช่น "2000/11/14"
                        val parts = s.replace("-", "/").split("/")
                        if (parts.size == 3) {
                            val y = parts[0].toIntOrNull()
                            val m = parts[1].toIntOrNull()
                            val d = parts[2].toIntOrNull()
                            if (y != null && m != null && d != null) {
                                // ตั้งค่า dobCal (สำหรับ Picker)
                                dobCal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
                                // ตั้งค่า Text (ให้แสดงผล)
                                binding.tvBirthValue.text = formatBirth(dobCal)
                            }
                        }
                    }
                }
                // <<< ⭐️⭐️⭐️ สิ้นสุดส่วนที่แก้ไข ⭐️⭐️⭐️ >>>


                // (Gender - เหมือนเดิม)
                val genderRaw = doc.getString("gender")
                    ?: doc.getString("sex")?.lowercase(Locale.getDefault())
                currentGenderData = when (genderRaw?.lowercase(Locale.getDefault())) {
                    "male", "m", "ชาย", "male " -> "male"
                    "female", "f", "หญิง", "female " -> "female"
                    else -> getString(R.string.gender_not_specified)
                }
                binding.tvGenderValue.text = when(currentGenderData) {
                    "male" -> getString(R.string.gender_male)
                    "female" -> getString(R.string.gender_female)
                    else -> getString(R.string.gender_not_specified)
                }
                when (currentGenderData) {
                    "male"  -> binding.iconGender.setImageResource(R.drawable.ic_male)
                    "female" -> binding.iconGender.setImageResource(R.drawable.ic_female)
                    else   -> binding.iconGender.setImageResource(R.drawable.ic_person)
                }

                // (Bloodtype - เหมือนเดิม)
                binding.tvBloodValue.text  = doc.getString("bloodType") ?: getString(R.string.default_bloodtype)

                // (Height, Weight, TargetKg - เหมือนเดิม)
                val cmSuffix = getString(R.string.unit_cm)
                val kgSuffix = getString(R.string.unit_kg)
                (doc.getDouble("heightCm")
                    ?: doc.getLong("heightCm")?.toDouble())
                    ?.let { binding.tvHeightValue.text = "${trim0(it)}$cmSuffix" }
                (doc.getDouble("weightKg")
                    ?: doc.getLong("weightKg")?.toDouble())
                    ?.let { binding.tvWeightValue.text = "${trim0(it)}$kgSuffix" }
                (doc.getDouble("targetKg")
                    ?: doc.getLong("targetKg")?.toDouble())
                    ?.let { binding.tvTargetWeightValue.text = "${trim0(it)}$kgSuffix" }

                // (Eating Goal - เหมือนเดิม)
                currentEatingGoalKey = doc.getString("eatingGoal") ?: "balance"
                binding.tvPolicyValue.text = eatingGoalKeyToThai(currentEatingGoalKey)

                // (Activity Level - เหมือนเดิม)
                currentActivityData = doc.getString("activityLevel")
                    ?: "Moderately Active (3–5 days/week)"
                binding.tvActivityLevelValue.text = activityLabelToThai(currentActivityData)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, getString(R.string.error_loading_failed, e.message), Toast.LENGTH_LONG).show()
            }
    }

    // <<< ⭐️ 5. แก้ไข saveProfile (สำคัญมาก) ⭐️ >>>
    private fun saveProfile() {

        val cmSuffix = getString(R.string.unit_cm)
        val kgSuffix = getString(R.string.unit_kg)

        // 1) (Sync dropdown ที่ยังเปิดอยู่ - เหมือนเดิม)
        if (binding.tilUsernameInput.visibility == View.VISIBLE) {
            val name = binding.etUsernameInput.text?.toString()?.trim().orEmpty()
            if (name.isNotEmpty()) {
                binding.tvCurrentUsernameValue.text = name
            }
        }
        syncNumberFromDropdown(binding.tilHeightInput, binding.etHeightInput, binding.tvHeightValue, cmSuffix)
        syncNumberFromDropdown(binding.tilWeightInput, binding.etWeightInput, binding.tvWeightValue, kgSuffix)
        syncNumberFromDropdown(binding.tilTargetInput, binding.etTargetInput, binding.tvTargetWeightValue, kgSuffix)

        // ---------- ดึงค่าจาก "ตัวแปรข้อมูล" (ไม่ใช่ TextView) ----------
        // <<< ⭐️ 5.1 แก้ไขการดึงค่า ⭐️ >>>
        val gender = currentGenderData                   // <<< ⭐️ แก้แล้ว
        val activityLabel = currentActivityData          // <<< ⭐️ แก้แล้ว
        val eatingGoalKey = currentEatingGoalKey         // <<< ⭐️ แก้แล้ว
        // <<< ⭐️ ⭐️ ⭐️ >>>

        // (ค่าอื่นๆ ดึงจาก TextView เหมือนเดิม)
        val heightCm = extractNumber(binding.tvHeightValue.text.toString())
        val weightKg = extractNumber(binding.tvWeightValue.text.toString())
        val targetKg = extractNumber(binding.tvTargetWeightValue.text.toString())

        // (Logic ที่เหลือทั้งหมดจะทำงานได้เหมือนเดิมเป๊ะ
        // เพราะมันได้ค่าภาษาอังกฤษจากตัวแปรใหม่ของเราแล้ว)
        val ageYears = calcAgeFromDobCal()
        val sexEnum = when (gender.lowercase(Locale.getDefault())) {
            "male" -> Sex.MALE
            "female" -> Sex.FEMALE
            else -> Sex.FEMALE
        }
        val activityFactor = activityFactorFromLabel(activityLabel) // (Logic ยังใช้ได้)
        val bmr = if (heightCm > 0 && weightKg > 0 && ageYears > 0) {
            bmrMifflinStJeor(weightKg, heightCm, ageYears, sexEnum)
        } else 0.0
        val tdee = if (bmr > 0) bmr * activityFactor else 0.0

        // (บรรทัด 'when (dietPolicyLabel)' ไม่จำเป็นต้องใช้แล้ว
        // เพราะเรามี eatingGoalKey ที่ถูกต้องแล้ว)

        // ---------- เตรียม data สำหรับ Firestore ----------
        // (Key name ทั้งหมด "ห้ามแก้")
        val data = mutableMapOf<String, Any>(
            "username"      to binding.tvCurrentUsernameValue.text.toString().trim(),
            "birth"         to Timestamp(dobCal.time),
            "gender"        to gender,        // (บันทึก "male"/"female")
            "bloodType"     to binding.tvBloodValue.text.toString(),
            "heightCm"      to heightCm,
            "weightKg"      to weightKg,
            "targetKg"      to targetKg,
            "activityLevel" to activityLabel, // (บันทึก "Sedentary...")
            "updatedAt"     to Timestamp.now(),

            // ของใหม่ที่ Home/Specify ใช้จริง
            "activityFactor" to activityFactor,
            "eatingGoal"     to eatingGoalKey, // (บันทึก "high_carb")
            "sex"            to sexEnum.name
        )

        // (Logic เพิ่ม bmr, tdee, ageYears เหมือนเดิม)
        if (ageYears > 0) data["ageYears"] = ageYears
        if (bmr > 0)      data["bmr"]      = bmr
        if (tdee > 0)     data["tdee"]     = tdee

        binding.btnSave.isEnabled = false

        db.collection("users").document(userId) // ("users" ห้ามแก้)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.success_profile_saved), Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, getString(R.string.error_saving_failed, e.message), Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener {
                binding.btnSave.isEnabled = true
            }
    }


    // (syncNumberFromDropdown, confirmTextDropdown เหมือนเดิม)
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

    // (confirmNumberDropdown เหมือนเดิม - Toast เป็นไทยอยู่แล้ว)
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
            val errorMsg = getString(R.string.error_number_out_of_range, min, max)
            Toast.makeText(this, errorMsg, Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Helper สำหรับคำนวณ ----------
    // (ฟังก์ชันทั้งหมดนี้ "ห้ามแก้ไข" เพราะเป็น Logic ภายใน)

    private enum class Sex { MALE, FEMALE }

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