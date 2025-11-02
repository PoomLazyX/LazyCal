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
            supportFragmentManager.commit {
                setReorderingAllowed(true)
                replace(
                    R.id.meal_container,
                    MealFragment.newInstance(mealType)
                )
            }
        }
    }
}
