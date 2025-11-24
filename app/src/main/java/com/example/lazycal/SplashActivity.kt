package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val firstRun = prefs.getBoolean("first_run", true)

        if (firstRun) {
            // 👉 ไป Onboarding ครั้งแรก
            prefs.edit().putBoolean("first_run", false).apply()
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            // 👉 ยังไม่ล็อกอิน
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // 👉 ล็อกอินแล้ว ต้องเช็คว่า profileCompleted หรือยัง
        checkProfileCompleted(user.uid)
    }

    private fun checkProfileCompleted(uid: String) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->

                val completed = doc.getBoolean("profileCompleted") ?: false

                if (completed) {
                    // ⭐ โปรไฟล์ครบแล้ว → ไปหน้า Home
                    val i = Intent(this, HomeActivity::class.java)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(i)
                } else {
                    // ⭐ ยังไม่กรอก Specify → บังคับไปกรอกก่อน
                    val i = Intent(this, SpecifyActivity::class.java)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    startActivity(i)
                }

                finish()
            }
            .addOnFailureListener {
                // ถ้าอ่านไม่ได้ → ปลอดภัยที่สุดคือส่งไป SpecifyActivity
                val i = Intent(this, SpecifyActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(i)
                finish()
            }
    }
}
