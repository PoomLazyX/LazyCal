package com.example.lazycal

import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class NewExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore

    private lateinit var btnSave: AppCompatButton
    private lateinit var btnSeed: AppCompatButton

    private var weightKg: Double? = null

    // exercise list loaded after selecting category
    private val metMap = linkedMapOf<String, Double>()
    private val names = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise2)

        val actvCategory = findViewById<MaterialAutoCompleteTextView>(R.id.actvCategory)
        val actvExercise = findViewById<MaterialAutoCompleteTextView>(R.id.actvExercise)
        val etMin = findViewById<EditText>(R.id.etMinutes)
        val etStart = findViewById<EditText>(R.id.etStartTime)
        btnSave = findViewById(R.id.btnSave)
        btnSeed = findViewById(R.id.btnSeedExercises)

        // Back
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // ===== ปุ่ม SEED ลับ =====
        btnSeed.visibility = View.GONE
        var tapCount = 0
        findViewById<View>(android.R.id.content).setOnClickListener {
            tapCount++
            if (tapCount >= 5) {
                btnSeed.visibility = View.VISIBLE
                Toast.makeText(this, "Developer mode unlocked", Toast.LENGTH_SHORT).show()
            }
        }
        btnSeed.setOnClickListener { seedExercisesToFirestore() }

        // ===== โหลด weight ก่อน =====
        btnSave.isEnabled = false
        loadWeightFromFirestore { ok ->
            btnSave.isEnabled = ok
            if (!ok) {
                Toast.makeText(this, "ไม่พบ weight ใน Firestore ของผู้ใช้นี้", Toast.LENGTH_SHORT).show()
            }
        }

        fun setupDropdown(view: MaterialAutoCompleteTextView) {
            view.threshold = 0
            view.inputType = 0
            view.keyListener = null
            view.isCursorVisible = false
            view.setOnClickListener {
                if (view.isEnabled) view.showDropDown()
            }
            view.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus && view.isEnabled) view.showDropDown()
            }
        }

        setupDropdown(actvCategory)
        setupDropdown(actvExercise)

        // label ที่โชว์ใน UI
        val categoryLabels = listOf(
            "Walking",
            "Running",
            "Cycling",
            "Cardio Machine",
            "Strength",
            "Aerobic",
            "Dance",
            "Sports",
            "Daily Activity"
        )

        // key ที่เก็บใน Firestore
        val categoryKeys = listOf(
            "walking",
            "running",
            "cycling",
            "cardio_machine",
            "strength",
            "aerobic",
            "dance",
            "sports",
            "daily_activity"
        )

        actvCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categoryLabels)
        )

        // ยังไม่ให้เลือกท่าจนกว่าจะเลือกหมวดก่อน
        actvExercise.isEnabled = false

        // ===== Start Time =====
        val now = Calendar.getInstance()
        var pickedHour = now.get(Calendar.HOUR_OF_DAY)
        var pickedMinute = now.get(Calendar.MINUTE)
        etStart.setText(String.format("%02d:%02d", pickedHour, pickedMinute))
        etStart.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                pickedHour = h
                pickedMinute = m
                etStart.setText(String.format("%02d:%02d", h, m))
            }, pickedHour, pickedMinute, true).show()
        }

        // ===== เมื่อเลือก Category → โหลด exercises =====
        actvCategory.setOnItemClickListener { _, _, position, _ ->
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

                    actvExercise.setAdapter(
                        ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
                    )
                    actvExercise.setText("")
                    actvExercise.isEnabled = names.isNotEmpty()
                }
                .addOnFailureListener { e ->
                    Log.e("NewExercise", "Load exercises failed", e)
                    Toast.makeText(this, "โหลดรายการไม่สำเร็จ", Toast.LENGTH_SHORT).show()
                }
        }

        // ===== SAVE =====
        btnSave.setOnClickListener {
            val categoryLabel = actvCategory.text.toString().trim()
            val categoryIndex = categoryLabels.indexOf(categoryLabel)
            val name = actvExercise.text.toString().trim()
            val minutes = etMin.text.toString().toIntOrNull() ?: 0

            if (categoryIndex == -1) {
                Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val categoryKey = categoryKeys[categoryIndex]

            if (name.isEmpty() || !metMap.containsKey(name)) {
                Toast.makeText(this, "Please choose an exercise from the list", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (minutes <= 0) {
                Toast.makeText(this, "Please input minutes", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val w = weightKg ?: run {
                Toast.makeText(this, "Waiting for user weight from Firestore...", Toast.LENGTH_SHORT).show()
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

        val dateKey = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            .format(Date())

        // --- 1) exercises/{dateKey}/items (ของเดิม) ---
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

    // ===== โหลด weight จาก Firestore =====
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

    // =====================
    // SEED EXERCISES DATA (กันซ้ำ)
    // =====================
    private fun seedExercisesToFirestore() {

        val list = listOf(
            Triple("Walking 2 km/h (slow)", 2.0, "walking"),
            Triple("Walking 3 km/h (casual)", 2.8, "walking"),
            Triple("Walking 4 km/h (brisk)", 3.5, "walking"),
            Triple("Walking 5 km/h (fast)", 4.3, "walking"),

            Triple("Running 6 km/h (jogging)", 6.0, "running"),
            Triple("Running 8 km/h", 8.3, "running"),
            Triple("Running 10 km/h", 10.0, "running"),
            Triple("Running 12 km/h", 12.5, "running"),

            Triple("Cycling 10–12 km/h (leisure)", 4.0, "cycling"),
            Triple("Cycling 16–19 km/h (moderate)", 6.8, "cycling"),
            Triple("Cycling > 20 km/h (vigorous)", 10.0, "cycling"),

            Triple("Stationary bike (light)", 3.0, "cardio_machine"),
            Triple("Stationary bike (moderate)", 5.5, "cardio_machine"),
            Triple("Stationary bike (vigorous)", 8.8, "cardio_machine"),
            Triple("Elliptical trainer (moderate)", 5.0, "cardio_machine"),
            Triple("Elliptical trainer (vigorous)", 7.0, "cardio_machine"),

            Triple("Weight lifting (light effort)", 3.0, "strength"),
            Triple("Weight lifting (vigorous)", 6.0, "strength"),
            Triple("Bodyweight exercise (moderate)", 4.0, "strength"),
            Triple("Bodyweight exercise (HIIT style)", 8.0, "strength"),

            Triple("Aerobic (low impact)", 4.5, "aerobic"),
            Triple("Aerobic (high impact)", 7.3, "aerobic"),
            Triple("Step aerobics (low)", 6.5, "aerobic"),
            Triple("Step aerobics (high)", 8.5, "aerobic"),

            Triple("Zumba / Dance fitness", 6.0, "dance"),
            Triple("Dancing (general, moderate)", 4.8, "dance"),

            Triple("Badminton (casual)", 4.5, "sports"),
            Triple("Badminton (competitive)", 7.0, "sports"),
            Triple("Table tennis", 4.0, "sports"),
            Triple("Tennis (doubles)", 5.0, "sports"),
            Triple("Tennis (singles)", 7.3, "sports"),
            Triple("Football (casual)", 7.0, "sports"),
            Triple("Football (competitive)", 10.0, "sports"),
            Triple("Basketball (casual)", 6.0, "sports"),
            Triple("Basketball (game)", 8.0, "sports"),
            Triple("Volleyball (leisure)", 3.0, "sports"),
            Triple("Volleyball (competitive)", 5.0, "sports"),

            Triple("Cleaning (light)", 2.5, "daily_activity"),
            Triple("Cleaning (heavy)", 3.5, "daily_activity"),
            Triple("Gardening", 4.0, "daily_activity"),
            Triple("Washing car", 3.0, "daily_activity"),
            Triple("Walking dog", 3.0, "daily_activity")
        )

        val col = db.collection("exercises")
        var doneCount = 0

        list.forEach { (name, met, category) ->
            val slug = name.lowercase(Locale.getDefault())
                .replace("[^a-z0-9]+".toRegex(), "_")
                .trim('_')
            val docId = "${category}_$slug"

            val data = mapOf(
                "name" to name,
                "met" to met,
                "category" to category
            )

            col.document(docId)
                .set(data)
                .addOnSuccessListener {
                    doneCount++
                    if (doneCount == list.size) {
                        Toast.makeText(this, "Seed Completed!", Toast.LENGTH_LONG).show()
                    }
                }
        }
    }
}
