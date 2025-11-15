package com.example.lazycal

import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.lazycal.databinding.ActivityExercise2Binding
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class NewExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore
    private lateinit var binding: ActivityExercise2Binding

    private var weightKg: Double? = null
    private val metMap = linkedMapOf<String, Double>()
    private val names = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExercise2Binding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        // ===== ปุ่ม SEED ลับ =====
        binding.btnSeedExercises.visibility = View.GONE
        var tapCount = 0
        binding.root.setOnClickListener {
            tapCount++
            if (tapCount >= 5) {
                binding.btnSeedExercises.visibility = View.VISIBLE
                Toast.makeText(this, getString(R.string.new_exercise_toast_dev_mode), Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnSeedExercises.setOnClickListener { seedExercisesToFirestore() } // <<< ⭐️ นี่คือฟังก์ชันที่เราจะแก้

        // ===== โหลด weight ก่อน =====
        binding.btnSave.isEnabled = false
        loadWeightFromFirestore { ok ->
            binding.btnSave.isEnabled = ok
            if (!ok) {
                Toast.makeText(this, getString(R.string.new_exercise_toast_no_weight), Toast.LENGTH_SHORT).show()
            }
        }

        fun setupDropdown(view: com.google.android.material.textfield.MaterialAutoCompleteTextView) {
            view.threshold = 0
            view.inputType = 0
            view.keyListener = null
            view.isCursorVisible = false
            view.setOnClickListener { if (view.isEnabled) view.showDropDown() }
            view.setOnFocusChangeListener { _, hasFocus -> if (hasFocus && view.isEnabled) view.showDropDown() }
        }

        setupDropdown(binding.actvCategory)
        setupDropdown(binding.actvExercise)

        // (UI) label ที่โชว์ (ภาษาไทย)
        val categoryLabels = listOf(
            getString(R.string.category_walking),
            getString(R.string.category_running),
            getString(R.string.category_cycling),
            getString(R.string.category_cardio_machine),
            getString(R.string.category_strength),
            getString(R.string.category_aerobic),
            getString(R.string.category_dance),
            getString(R.string.category_sports),
            getString(R.string.category_daily_activity)
        )
        // (Data) key ที่เก็บใน Firestore (อังกฤษ)
        val categoryKeys = listOf(
            "walking", "running", "cycling", "cardio_machine", "strength",
            "aerobic", "dance", "sports", "daily_activity"
        )

        binding.actvCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categoryLabels)
        )
        binding.actvExercise.isEnabled = false

        // ===== Start Time =====
        val now = Calendar.getInstance()
        var pickedHour = now.get(Calendar.HOUR_OF_DAY)
        var pickedMinute = now.get(Calendar.MINUTE)
        binding.etStartTime.setText(String.format("%02d:%02d", pickedHour, pickedMinute))
        binding.etStartTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                pickedHour = h
                pickedMinute = m
                binding.etStartTime.setText(String.format("%02d:%02d", h, m))
            }, pickedHour, pickedMinute, true).show()
        }

        // ===== เมื่อเลือก Category → โหลด exercises =====
        binding.actvCategory.setOnItemClickListener { _, _, position, _ ->
            if (position < 0 || position >= categoryKeys.size) return@setOnItemClickListener
            val selectedCategoryKey = categoryKeys[position]

            db.collection("exercises")
                .whereEqualTo("category", selectedCategoryKey)
                .get()
                .addOnSuccessListener { snap ->
                    names.clear()
                    metMap.clear()
                    for (doc in snap) {
                        val name = doc.getString("name") ?: continue
                        val met = doc.getDouble("met") ?: 0.0
                        names += name
                        metMap[name] = met
                    }
                    names.sort()
                    binding.actvExercise.setAdapter(
                        ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
                    )
                    binding.actvExercise.setText("")
                    binding.actvExercise.isEnabled = names.isNotEmpty()
                }
                .addOnFailureListener { e ->
                    Log.e("NewExercise", "Load exercises failed", e)
                    Toast.makeText(this, getString(R.string.new_exercise_toast_load_fail), Toast.LENGTH_SHORT).show()
                }
        }

        // ===== SAVE =====
        binding.btnSave.setOnClickListener {
            val categoryLabel = binding.actvCategory.text.toString().trim()
            val categoryIndex = categoryLabels.indexOf(categoryLabel)
            val name = binding.actvExercise.text.toString().trim()
            val minutes = binding.etMinutes.text.toString().toIntOrNull() ?: 0

            if (categoryIndex == -1 || categoryIndex >= categoryKeys.size) {
                Toast.makeText(this, getString(R.string.new_exercise_toast_select_category), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val categoryKey = categoryKeys[categoryIndex]

            if (name.isEmpty() || !metMap.containsKey(name)) {
                Toast.makeText(this, getString(R.string.new_exercise_toast_select_exercise), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (minutes <= 0) {
                Toast.makeText(this, getString(R.string.new_exercise_toast_select_minutes), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val w = weightKg ?: run {
                Toast.makeText(this, getString(R.string.new_exercise_toast_waiting_weight), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val met = metMap[name]!!
            val calories = (met * 3.5 * w / 200.0) * minutes
            val startMillis = todayMillisFrom(pickedHour, pickedMinute)
            val startTimeStr = String.format("%02d:%02d", pickedHour, pickedMinute)

            saveExerciseToFirestore(
                name = name,
                category = categoryKey,
                minutes = minutes,
                calories = calories.toInt(),
                startMillis = startMillis,
                startTimeStr = startTimeStr
            )
            finish()
        }
    }

    // (ฟังก์ชันที่เหลือเหมือนเดิม: todayMillisFrom, saveExerciseToFirestore, loadWeightFromFirestore, extractWeightAndFinish)
    private fun todayMillisFrom(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun saveExerciseToFirestore(
        name: String,
        category: String,
        minutes: Int,
        calories: Int,
        startMillis: Long,
        startTimeStr: String
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return
        val uid = currentUser.uid

        // 👇 ใช้วันที่ที่ส่งมาจาก Home/ExerciseActivity ถ้ามี
        val passedDateKey = intent.getStringExtra("dateKey")
        val dateKey = passedDateKey
            ?: SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        val data = hashMapOf(
            "exerciseName" to name,
            "category" to category,
            "durationMin" to minutes,
            "caloriesBurned" to calories,
            "startMillis" to startMillis,
            "startTime" to startTimeStr,
            "dateKey" to dateKey,
            "ownerUid" to uid,
            "ts" to FieldValue.serverTimestamp()
        )

        db.collection("users")
            .document(uid)
            .collection("exercises")
            .document(dateKey)
            .collection("history")
            .add(data)
    }


    private fun loadWeightFromFirestore(done: (Boolean) -> Unit = {}) {
        val auth = FirebaseAuth.getInstance()
        val current = auth.currentUser ?: return done(false)
        val uid = current.uid
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val anyVal = when {
                    doc.contains("weightKg") -> doc.get("weightKg")
                    doc.contains("weight") -> doc.get("weight")
                    else -> null
                }
                extractWeightAndFinish(anyVal, done)
            }
            .addOnFailureListener {
                done(false)
            }
    }

    private fun extractWeightAndFinish(anyVal: Any?, done: (Boolean) -> Unit) {
        weightKg = when (anyVal) {
            is Number -> anyVal.toDouble()
            is String -> anyVal.toDoubleOrNull()
            else -> null
        }
        done(weightKg != null && weightKg!! > 0.0)
    }

    // ===================================
    // ⭐️ SEED EXERCISES DATA (ฉบับแก้ไข) ⭐️
    // ===================================
    private fun seedExercisesToFirestore() {
        val col = db.collection("exercises")

        // 1. แสดง Toast เริ่มทำงาน
        Toast.makeText(this, "กำลังล้างข้อมูลเก่า...", Toast.LENGTH_SHORT).show()
        binding.btnSeedExercises.isEnabled = false

        // 2. ดึงข้อมูลเก่าทั้งหมดเพื่อลบ
        col.get()
            .addOnSuccessListener { querySnapshot ->
                // 3. สร้าง Batch Delete
                val batch = db.batch()
                for (document in querySnapshot.documents) {
                    batch.delete(document.reference)
                }

                // 4. สั่งลบข้อมูลทั้งหมด
                batch.commit()
                    .addOnSuccessListener {
                        // 5. เมื่อลบสำเร็จ ค่อยเพิ่มข้อมูลไทยชุดใหม่
                        Log.d("Seed", "ลบข้อมูลเก่าสำเร็จ กำลังเพิ่มข้อมูลภาษาไทย...")
                        addNewThaiExercises(col)
                    }
                    .addOnFailureListener { e ->
                        Log.e("Seed", "ลบข้อมูลเก่าไม่สำเร็จ", e)
                        Toast.makeText(this, "ลบข้อมูลเก่าไม่สำเร็จ: ${e.message}", Toast.LENGTH_SHORT).show()
                        binding.btnSeedExercises.isEnabled = true
                    }
            }
            .addOnFailureListener { e ->
                Log.e("Seed", "ดึงข้อมูลเก่ามาลบไม่สำเร็จ", e)
                Toast.makeText(this, "Seed ล้มเหลว (ขั้นตอนที่ 1): ${e.message}", Toast.LENGTH_SHORT).show()
                binding.btnSeedExercises.isEnabled = true
            }
    }

    // (นี่คือฟังก์ชัน Seed เดิม ที่เราแยกออกมา)
    private fun addNewThaiExercises(col: CollectionReference) {
        val list = listOf(
            Triple("เดิน 2 กม./ชม. (ช้า)", 2.0, "walking"),
            Triple("เดิน 3 กม./ชม. (ทั่วไป)", 2.8, "walking"),
            Triple("เดิน 4 กม./ชม. (กระฉับกระเฉง)", 3.5, "walking"),
            Triple("เดิน 5 กม./ชม. (เร็ว)", 4.3, "walking"),

            Triple("วิ่ง 6 กม./ชม. (จ็อกกิง)", 6.0, "running"),
            Triple("วิ่ง 8 กม./ชม.", 8.3, "running"),
            Triple("วิ่ง 10 กม./ชม.", 10.0, "running"),
            Triple("วิ่ง 12 กม./ชม.", 12.5, "running"),

            Triple("ปั่นจักรยาน 10–12 กม./ชม. (ชิลๆ)", 4.0, "cycling"),
            Triple("ปั่นจักรยาน 16–19 กม./ชม. (ปานกลาง)", 6.8, "cycling"),
            Triple("ปั่นจักรยาน > 20 กม./ชม. (หนัก)", 10.0, "cycling"),

            Triple("จักรยานอยู่กับที่ (เบา)", 3.0, "cardio_machine"),
            Triple("จักรยานอยู่กับที่ (ปานกลาง)", 5.5, "cardio_machine"),
            Triple("จักรยานอยู่กับที่ (หนัก)", 8.8, "cardio_machine"),
            Triple("เครื่องเดินวงรี (ปานกลาง)", 5.0, "cardio_machine"),
            Triple("เครื่องเดินวงรี (หนัก)", 7.0, "cardio_machine"),

            Triple("ยกเวท (เบา)", 3.0, "strength"),
            Triple("ยกเวท (หนัก)", 6.0, "strength"),
            Triple("บอดี้เวท (ปานกลาง)", 4.0, "strength"),
            Triple("บอดี้เวท (HIIT)", 8.0, "strength"),

            Triple("แอโรบิก (Low impact)", 4.5, "aerobic"),
            Triple("แอโรบิก (High impact)", 7.3, "aerobic"),
            Triple("เต้นแอโรบิกแบบ Step (เบา)", 6.5, "aerobic"),
            Triple("เต้นแอโรบิกแบบ Step (หนัก)", 8.5, "aerobic"),

            Triple("ซุมบ้า / แดนซ์ฟิตเนส", 6.0, "dance"),
            Triple("เต้น (ทั่วไป, ปานกลาง)", 4.8, "dance"),

            Triple("แบดมินตัน (ทั่วไป)", 4.5, "sports"),
            Triple("แบดมินตัน (แข่งขัน)", 7.0, "sports"),
            Triple("ปิงปอง", 4.0, "sports"),
            Triple("เทนนิส (คู่)", 5.0, "sports"),
            Triple("เทนนิส (เดี่ยว)", 7.3, "sports"),
            Triple("ฟุตบอล (ทั่วไป)", 7.0, "sports"),
            Triple("ฟุตบอล (แข่งขัน)", 10.0, "sports"),
            Triple("บาสเกตบอล (ทั่วไป)", 6.0, "sports"),
            Triple("บาสเกตบอล (แข่งขัน)", 8.0, "sports"),
            Triple("วอลเลย์บอล (ทั่วไป)", 3.0, "sports"),
            Triple("วอลเลย์บอล (แข่งขัน)", 5.0, "sports"),

            Triple("ทำความสะอาด (เบา)", 2.5, "daily_activity"),
            Triple("ทำความสะอาด (หนัก)", 3.5, "daily_activity"),
            Triple("ทำสวน", 4.0, "daily_activity"),
            Triple("ล้างรถ", 3.0, "daily_activity"),
            Triple("พาสุนัขเดินเล่น", 3.0, "daily_activity")
        )

        // สร้าง Batch Add ใหม่
        val addBatch = db.batch()

        list.forEach { (name, met, category) ->
            val slug = name.lowercase(Locale.getDefault())
                .replace("[^a-z0-9ก-ฮ]+".toRegex(), "_")
                .trim('_')
            val docId = "${category}_$slug"

            val data = mapOf(
                "name" to name,
                "met" to met,
                "category" to category
            )

            val docRef = col.document(docId)
            addBatch.set(docRef, data) // เพิ่มเข้า Batch
        }

        // สั่ง Add ข้อมูลทั้งหมด
        addBatch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.new_exercise_toast_seed_complete), Toast.LENGTH_LONG).show()
                binding.btnSeedExercises.isEnabled = true

                // (เคลียร์ค่าที่เลือกไว้ เพื่อบังคับให้ผู้ใช้โหลดใหม่)
                binding.actvCategory.setText("", false)
                binding.actvExercise.setText("", false)
                binding.actvExercise.isEnabled = false
                names.clear()
                metMap.clear()
            }
            .addOnFailureListener { e ->
                Log.e("Seed", "Add batch failed", e)
                Toast.makeText(this, "Seed ล้มเหลว (ขั้นตอนที่ 2): ${e.message}", Toast.LENGTH_SHORT).show()
                binding.btnSeedExercises.isEnabled = true
            }
    }
}