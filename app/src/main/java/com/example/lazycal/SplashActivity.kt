package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val firstRun = prefs.getBoolean("first_run", true)

        if (firstRun) {
            // ✅ ไป Onboarding ครั้งแรก
            prefs.edit().putBoolean("first_run", false).apply()
            startActivity(Intent(this, OnboardingActivity::class.java))
        } else {
            // ✅ เช็ค user
            val user = FirebaseAuth.getInstance().currentUser
            if (user != null) {
                val i = Intent(this, HomeActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                startActivity(i)
            } else {
                startActivity(Intent(this, LoginActivity::class.java))
            }
        }

        finish()
    }
}
