package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth

class HomeActivity : AppCompatActivity() {

    private lateinit var btnRow: View
    private lateinit var container: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_home)

        btnRow = findViewById(R.id.btnRow)
        container = findViewById(R.id.homeContainer)

        // ปุ่ม Breakfast
        findViewById<Button>(R.id.btnGoBreakfast).setOnClickListener {
            openMeal(MealFragment.newInstance("breakfast"))
        }

        // ปุ่ม Lunch
        findViewById<Button>(R.id.btnGoLunch).setOnClickListener {
            openMeal(MealFragment.newInstance("lunch"))
        }

        // ปุ่ม Dinner
        findViewById<Button>(R.id.btnGoDinner).setOnClickListener {
            openMeal(MealFragment.newInstance("dinner"))
        }

        // ปุ่ม Snack
        findViewById<Button>(R.id.btnGoSnack).setOnClickListener {
            openMeal(MealFragment.newInstance("snack"))
        }
        findViewById<Button>(R.id.btnGoSummary).setOnClickListener {
            supportFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in, android.R.anim.fade_out,
                    android.R.anim.fade_in, android.R.anim.fade_out
                )
                .replace(R.id.homeContainer, DailySummaryFragment())
                .addToBackStack("summary")
                .commit()

            btnRow.visibility = View.GONE
            container.visibility = View.VISIBLE
        }

        val btnLogout = findViewById<Button>(R.id.btnLogout)

        btnLogout.setOnClickListener {
            // 1) ออกจากระบบ Firebase
            FirebaseAuth.getInstance().signOut()

            // 2) เคลียร์ sharedPreferences ถ้าอยาก reset first_run
            val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
            prefs.edit().clear().apply()

            // 3) ย้ายไปหน้า Login
            val i = Intent(this, LoginActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(i)

            // 4) ปิด HomeActivity
            finish()
        }

        // เวลา back ออก → โชว์ปุ่มเลือกมื้อคืนมา
        supportFragmentManager.addOnBackStackChangedListener {
            val empty = supportFragmentManager.backStackEntryCount == 0
            btnRow.visibility = if (empty) View.VISIBLE else View.GONE
            container.visibility = if (empty) View.GONE else View.VISIBLE
        }
    }

    private fun openMeal(f: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in, android.R.anim.fade_out,
                android.R.anim.fade_in, android.R.anim.fade_out
            )
            .replace(R.id.homeContainer, f)
            .addToBackStack("meal")
            .commit()

        btnRow.visibility = View.GONE
        container.visibility = View.VISIBLE
    }
}
