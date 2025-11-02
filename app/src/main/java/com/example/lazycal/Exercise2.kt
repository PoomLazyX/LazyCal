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
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore
import java.util.Calendar

class NewExerciseActivity : AppCompatActivity() {

    private lateinit var vm: ExerciseViewModel
    private val db = Firebase.firestore

    private lateinit var btnSave: AppCompatButton
    private var weightKg: Double? = null

    // exercise list from Firestore
    private val metMap = linkedMapOf<String, Double>()
    private val names = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise2)

        vm = ViewModelProvider(this)[ExerciseViewModel::class.java]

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
                actv.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, names))
                // โชว์ dropdown เมื่อมีโฟกัส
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

            vm.addExercise(name, minutes, calories.toInt(), startMillis)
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

    // ===== Firestore weight loader (ลองทั้ง users และ user) =====
    private fun loadWeightFromFirestore(done: (Boolean) -> Unit = {}) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Log.w("FirebaseWeight", "no currentUser")
            done(false); return
        }
        val uid = user.uid
        val email = user.email

        // 1) users/{uid}
        db.collection("users").document(uid).get()
            .addOnSuccessListener { snap ->
                if (snap.exists()) {
                    extractWeightAndFinish(snap.get("weight"), done); return@addOnSuccessListener
                }
                // 2) users where email == current email
                if (email != null) {
                    db.collection("users").whereEqualTo("email", email).limit(1).get()
                        .addOnSuccessListener { q ->
                            if (!q.isEmpty) {
                                extractWeightAndFinish(q.documents[0].get("weight"), done)
                            } else {
                                tryUserCollection(email, uid, done)
                            }
                        }
                        .addOnFailureListener {
                            tryUserCollection(email, uid, done)
                        }
                } else {
                    tryUserCollection(null, uid, done)
                }
            }
            .addOnFailureListener {
                tryUserCollection(email, uid, done)
            }
    }

    private fun tryUserCollection(email: String?, uid: String, done: (Boolean) -> Unit) {
        // a) user/{uid}
        db.collection("user").document(uid).get()
            .addOnSuccessListener { s2 ->
                if (s2.exists()) {
                    extractWeightAndFinish(s2.get("weight"), done); return@addOnSuccessListener
                }
                // b) user where email == current email
                if (email != null) {
                    db.collection("user").whereEqualTo("email", email).limit(1).get()
                        .addOnSuccessListener { q2 ->
                            if (!q2.isEmpty) {
                                extractWeightAndFinish(q2.documents[0].get("weight"), done)
                            } else {
                                Log.w("FirebaseWeight", "no weight found in user/users")
                                done(false)
                            }
                        }
                        .addOnFailureListener { e2 ->
                            Log.e("FirebaseWeight", "query user by email failed", e2)
                            done(false)
                        }
                } else {
                    done(false)
                }
            }
            .addOnFailureListener { e2 ->
                Log.e("FirebaseWeight", "user/$uid get failed", e2)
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
