package com.example.lazycal

import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NewExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore

    private lateinit var btnSave: AppCompatButton
    private var weightKg: Double? = null

    // exercise list from Firestore
    private val metMap = linkedMapOf<String, Double>()
    private val names = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise2)

        val actv = findViewById<AutoCompleteTextView>(R.id.actvExercise)
        val etMin = findViewById<EditText>(R.id.etMinutes)
        val etStart = findViewById<EditText>(R.id.etStartTime)
        btnSave = findViewById(R.id.btnSave)

        // Back
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // ปิดปุ่มไว้ก่อนจนกว่าจะโหลด weight สำเร็จ
        btnSave.isEnabled = false
        loadWeightFromFirestore { ok ->
            btnSave.isEnabled = ok
            if (ok) {
                Log.d("FirebaseWeight", "Loaded weight: $weightKg kg")
            } else {
                Toast.makeText(this, "ไม่พบ weight ใน Firestore ของผู้ใช้นี้", Toast.LENGTH_SHORT).show()
            }
        }

        // ===== ตั้งค่า ACTV ให้เลือกจาก dropdown เท่านั้น =====
        actv.threshold = 0
        actv.inputType = 0
        actv.keyListener = null
        actv.isFocusable = false
        actv.isCursorVisible = false
        actv.setOnClickListener { actv.showDropDown() }
        actv.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) actv.showDropDown() }
        actv.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) actv.showDropDown()
            false
        }

        // ===== Start Time: set เวลาปัจจุบัน และแก้ได้ด้วย TimePicker =====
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

        // ===== โหลด exercises จาก Firestore =====
        db.collection("exercises").orderBy("name").get()
            .addOnSuccessListener { snap ->
                names.clear(); metMap.clear()
                for (doc in snap) {
                    val name = doc.getString("name") ?: continue
                    val met = doc.getDouble("met") ?: 0.0
                    names += name
                    metMap[name] = met
                }
                actv.setAdapter(
                    ArrayAdapter(
                        this,
                        android.R.layout.simple_list_item_1,
                        names
                    )
                )
                if (actv.hasFocus()) actv.showDropDown()
            }
            .addOnFailureListener {
                Toast.makeText(this, "โหลดรายการท่าออกกำลังกายไม่สำเร็จ", Toast.LENGTH_SHORT).show()
            }

        // ===== Save =====
        btnSave.setOnClickListener {
            val name = actv.text.toString().trim()
            val minutes = etMin.text.toString().toIntOrNull() ?: 0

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

            // ✅ ใหม่: เซฟลง Firestore (ทั้งแบบเดิม + สำหรับ History)
            saveExerciseToFirestore(
                name = name,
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
        minutes: Int,
        calories: Int,
        startMillis: Long,
        startTimeStr: String
    ) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: run {
            Log.w("NewExercise", "No current user")
            return
        }
        val uid = currentUser.uid

        // ใช้ format เดิมกับฝั่งอาหาร
        val dateKey = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            .format(Date())

        // --- 1) เซฟแบบเดิม: exercises/{dateKey}/items ---
        val data = hashMapOf(
            "exerciseName" to name,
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
            .collection("items")
            .add(data)
            .addOnSuccessListener {
                Log.d("NewExercise", "Exercise saved for $dateKey")
            }
            .addOnFailureListener { e ->
                Log.e("NewExercise", "Save exercise failed", e)
                Toast.makeText(this, "บันทึกการออกกำลังกายไม่สำเร็จ", Toast.LENGTH_SHORT).show()
            }

        // --- 2) เซฟเพิ่มเข้า history: users/{uid}/history ---
        val historyEntity = ExerciseEntity(
            description = name,
            minutes = minutes,
            calories = calories,
            startTimeMillis = startMillis,
            createdAt = System.currentTimeMillis()
        )

        db.collection("users")
            .document(uid)
            .collection("history")
            .add(historyEntity)
            .addOnSuccessListener {
                Log.d("NewExercise", "History item saved")
            }
            .addOnFailureListener { e ->
                Log.e("NewExercise", "Save history failed", e)
            }
    }

    // ===== Firestore weight loader (เฉพาะคอลเลกชัน "user"/"users") =====
    private fun loadWeightFromFirestore(done: (Boolean) -> Unit = {}) {
        val auth = FirebaseAuth.getInstance()
        val current = auth.currentUser
        if (current == null) {
            Log.w("FirebaseWeight", "no currentUser")
            done(false); return
        }
        val uid = current.uid
        val email = current.email

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val anyVal = when {
                        doc.contains("weightKg") -> doc.get("weightKg")
                        doc.contains("weight") -> doc.get("weight")
                        else -> null
                    }
                    extractWeightAndFinish(anyVal, done)
                } else {
                    db.collection("user").document(uid).get()
                        .addOnSuccessListener { oldDoc ->
                            if (oldDoc.exists()) {
                                val anyVal = when {
                                    oldDoc.contains("weightKg") -> oldDoc.get("weightKg")
                                    oldDoc.contains("weight") -> oldDoc.get("weight")
                                    else -> null
                                }
                                extractWeightAndFinish(anyVal, done)
                            } else if (email != null) {
                                db.collection("users")
                                    .whereEqualTo("email", email)
                                    .limit(1)
                                    .get()
                                    .addOnSuccessListener { q ->
                                        if (!q.isEmpty) {
                                            val d = q.documents[0]
                                            val v = when {
                                                d.contains("weightKg") -> d.get("weightKg")
                                                d.contains("weight") -> d.get("weight")
                                                else -> null
                                            }
                                            extractWeightAndFinish(v, done)
                                        } else {
                                            Log.w(
                                                "FirebaseWeight",
                                                "no doc for uid or email in users/user"
                                            )
                                            done(false)
                                        }
                                    }
                                    .addOnFailureListener { e ->
                                        Log.e("FirebaseWeight", "query by email failed", e)
                                        done(false)
                                    }
                            } else {
                                Log.w("FirebaseWeight", "no doc for uid and email is null")
                                done(false)
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e("FirebaseWeight", "user/$uid get failed", e)
                            done(false)
                        }
                }
            }
            .addOnFailureListener { e ->
                Log.e("FirebaseWeight", "users/$uid get failed", e)
                done(false)
            }
    }

    private fun extractWeightAndFinish(anyVal: Any?, done: (Boolean) -> Unit) {
        weightKg = when (anyVal) {
            is Number -> anyVal.toDouble()
            is String -> anyVal.toDoubleOrNull()
            else -> null
        }
        val ok = (weightKg != null && weightKg!! > 0.0)
        Log.d("FirebaseWeight", "weight: $weightKg (ok=$ok)")
        done(ok)
    }
}
