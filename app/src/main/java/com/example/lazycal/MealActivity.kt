package com.example.lazycal

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit

class MealActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_meal)

        if (savedInstanceState == null) {

            val mealType = intent.getStringExtra("mealType") ?: "breakfast"
            val dateKey  = intent.getStringExtra("dateKey") ?: todayKey()

            supportFragmentManager.commit {
                setReorderingAllowed(true)
                replace(
                    R.id.meal_container,
                    MealFragment.newInstance(mealType, dateKey)   // 👈 ส่งวันที่เข้า Fragment
                )
            }
        }
    }

    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        val d = String.format("%02d", cal.get(java.util.Calendar.DAY_OF_MONTH))
        val m = String.format("%02d", cal.get(java.util.Calendar.MONTH) + 1)
        val y = cal.get(java.util.Calendar.YEAR)
        return "$d-$m-$y"
    }
}
