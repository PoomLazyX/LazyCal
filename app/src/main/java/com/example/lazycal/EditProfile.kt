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
    private lateinit var etUsername: com.google.android.material.textfield.TextInputEditText
    private lateinit var tvCurrentUsername: TextView
    private fun formatBirth(cal: Calendar): String =
        SimpleDateFormat("dd/MM/yyyy", thai).format(cal.time)
    private lateinit var tvActivityLevel: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_profile)


        //current name
        tvCurrentUsername = findViewById(R.id.tvCurrentUsernameValue)
        etUsername = findViewById(R.id.etUsername)

        // ✅ Toolbar back button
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


        // click handlers (แก้ค่าด้วย dialog)
        findViewById<LinearLayout>(R.id.rowBirth).setOnClickListener { pickDate() }
        findViewById<LinearLayout>(R.id.rowGender).setOnClickListener { pickGender() }
        findViewById<LinearLayout>(R.id.rowBlood).setOnClickListener { pickList("Bloodtype", arrayOf("A","B","AB","O")) { tvBlood.text = it } }
        //findViewById<LinearLayout>(R.id.rowHeight).setOnClickListener { pickNumber("Height (cm.)", 120, 220, extractInt(tvHeight.text.toString())) { tvHeight.text = "$it cm." } }
        //findViewById<LinearLayout>(R.id.rowWeight).setOnClickListener { pickNumber("Weight (kg.)", 30, 200, extractInt(tvWeight.text.toString())) { tvWeight.text = "$it kg." } }
        //findViewById<LinearLayout>(R.id.rowTargetWeight).setOnClickListener { pickNumber("Weight Goal (kg.)", 30, 200, extractInt(tvTarget.text.toString())) { tvTarget.text = "$it kg." } }
        findViewById<LinearLayout>(R.id.rowPolicy).setOnClickListener { pickList("Eating Goal", arrayOf("High Carb","High Protien","Low Fat","Balance")) { tvPolicy.text = it } }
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

        // save -> upsert (ทับค่าเดิม)
        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave).setOnClickListener {
            saveProfile()
        }
    }

    // ---------- pickers ----------
    private fun pickDate() {
        DatePickerDialog(
            this,
            { _, y, m, d ->
                dobCal.set(y, m, d)
                tvBirth.text = formatBirth(dobCal)   // << แสดง วัน/เดือน/ปี
            },
            dobCal.get(Calendar.YEAR),               // << ใช้ค่าปัจจุบันใน dobCal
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

                // birth as Timestamp -> show year
                doc.getTimestamp("birth")?.let {
                    dobCal.time = it.toDate()
                    tvBirth.text = formatBirth(dobCal)   // แสดงวัน/เดือน/ปี
                }
                //current name
                val username = doc.getString("username") ?: "Unknown"
                tvCurrentUsername.text = username
                etUsername.setText(username)
                //new username
                etUsername.setText(doc.getString("username") ?: "")

                tvGender.text = doc.getString("gender") ?: "not specify"
                when (tvGender.text.toString()) {
                    "male"  -> iconGender.setImageResource(R.drawable.ic_male)
                    "female" -> iconGender.setImageResource(R.drawable.ic_female)
                    else   -> iconGender.setImageResource(R.drawable.ic_person)
                }

                tvBlood.text  = doc.getString("bloodType") ?: "A"
                doc.getLong("heightCm")?.let { tvHeight.text = "$it cm." }
                doc.getDouble("weightKg")?.let { tvWeight.text = "${trim0(it)} kg." }
                doc.getDouble("targetKg")?.let { tvTarget.text = "${trim0(it)} kg." }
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
            "username"   to etUsername.text?.toString()?.trim().orEmpty(),
            "birth"      to Timestamp(dobCal.time),
            "gender"     to gender,
            "bloodType"  to tvBlood.text.toString(),
            "heightCm"   to extractInt(tvHeight.text.toString()),
            "weightKg"   to extractInt(tvWeight.text.toString()).toDouble(),
            "targetKg"   to extractInt(tvTarget.text.toString()).toDouble(),
            "dietPolicy" to tvPolicy.text.toString(),
            "activityLevel" to tvActivityLevel.text.toString(),
            "updatedAt"  to Timestamp.now()
        )


        findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave).isEnabled = false

        db.collection("users").document(userId)
            .set(data, SetOptions.merge()) // อัปเดตทับฟิลด์เดิม / สร้างถ้ายังไม่มี
            .addOnSuccessListener {
                Toast.makeText(this, "บันทึกเรียบร้อย", Toast.LENGTH_SHORT).show()
                // finish() // ถ้าต้องการกลับหน้าก่อนหน้า
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "บันทึกไม่สำเร็จ: ${e.message}", Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener {
                findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave).isEnabled = true
            }
    }

    private fun trim0(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
}
