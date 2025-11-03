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


class EditProfile : AppCompatActivity() {

    // Firestore
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val userId: String get() = auth.currentUser?.uid ?: "demoUser1"

    // Views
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
    private lateinit var etUsername: TextInputEditText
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
        etUsername = findViewById(R.id.etUsername)

        // Toolbar
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            title = HtmlCompat.fromHtml("<b>Edit Profile</b>", HtmlCompat.FROM_HTML_MODE_LEGACY)
            setDisplayHomeAsUpEnabled(true)
        }
        toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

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


        // click handlers
        findViewById<LinearLayout>(R.id.rowBirth).setOnClickListener { pickDate() }
        findViewById<LinearLayout>(R.id.rowGender).setOnClickListener { pickGender() }
        findViewById<LinearLayout>(R.id.rowBlood).setOnClickListener { pickList("Bloodtype", arrayOf("A","B","AB","O")) { tvBlood.text = it } }
        //findViewById<LinearLayout>(R.id.rowHeight).setOnClickListener { pickNumber("Height (cm.)", 120, 220, extractInt(tvHeight.text.toString())) { tvHeight.text = "$it cm." } }
        //findViewById<LinearLayout>(R.id.rowWeight).setOnClickListener { pickNumber("Weight (kg.)", 30, 200, extractInt(tvWeight.text.toString())) { tvWeight.text = "$it kg." } }
        //findViewById<LinearLayout>(R.id.rowTargetWeight).setOnClickListener { pickNumber("Weight Goal (kg.)", 30, 200, extractInt(tvTarget.text.toString())) { tvTarget.text = "$it kg." } }
        findViewById<LinearLayout>(R.id.rowPolicy).setOnClickListener { pickList("Eating Goal", arrayOf("High Carb","High Protien","Low Fat","Balance")) { tvPolicy.text = it } }

        // load + save
        findViewById<LinearLayout>(R.id.rowActivityLevel).setOnClickListener {
            pickList(
                "Activity Level",
                arrayOf(
                    "Sedentary (Little or no exercise)",
                    "Lightly Active (Exercise 1–3 days/week)",
                    "Moderately Active (Exercise 3–5 days/week)",
                    "Very Active (Exercise 6–7 days/week)",
                    "Extra Active (Very hard exercise or physical job)"
                )
            ) { selected ->
                tvActivityLevel.text = selected
            }
        }
        // load current profile from Firestore
        loadProfile()
        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { saveProfile() }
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
        val options = arrayOf("male", "female", "not specify")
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

    private fun pickNumber(title: String, start: Int, end: Int, current: Int, onPicked: (Int) -> Unit) {
        val data = (start..end).map { it.toString() }.toTypedArray()
        val idx = (current - start).coerceIn(0, data.lastIndex)
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(data, idx, null)
            .setPositiveButton("OK") { dialog, _ ->
                val list = (dialog as androidx.appcompat.app.AlertDialog).listView
                onPicked(data[(list.checkedItemPosition.takeIf { it >= 0 } ?: idx)].toInt())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun extractInt(text: String): Int = text.filter { it.isDigit() }.toIntOrNull() ?: 0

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
                etUsername.setText(username)
                //new username
                etUsername.setText(doc.getString("username") ?: "")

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

                tvPolicy.text = doc.getString("dietPolicy") ?: "High Carb"
                tvActivityLevel.text = doc.getString("activityLevel")
                    ?: "Moderately Active"
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "โหลดข้อมูลไม่สำเร็จ: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun saveProfile() {
        val gender = tvGender.text.toString()
        val data = mapOf(
            // ★ บันทึก username ที่แก้ไข
            "username"   to etUsername.text?.toString()?.trim().orEmpty(),
            // ★ คงรูปแบบ birth เป็น Timestamp ที่หน้า Edit ใช้อยู่
            "birth"      to Timestamp(dobCal.time),
            // ★ บันทึกเป็น 'gender' (หน้า Edit ใช้) และปล่อย 'sex' เดิมไว้ถ้ามี (ไม่ทับ)
            "gender"     to gender,
            "bloodType"  to tvBlood.text.toString(),
            // ★ เก็บเป็น Double เพื่อให้สอดคล้องกับ SpecifyActivity ที่ใช้ Double
            "heightCm"   to extractInt(tvHeight.text.toString()).toDouble(),
            "weightKg"   to extractInt(tvWeight.text.toString()).toDouble(),
            "targetKg"   to extractInt(tvTarget.text.toString()).toDouble(),
            "dietPolicy" to tvPolicy.text.toString(),
            "activityLevel" to tvActivityLevel.text.toString(),
            "updatedAt"  to Timestamp.now()
        )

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

    private fun trim0(d: Double): String =
        if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
}
