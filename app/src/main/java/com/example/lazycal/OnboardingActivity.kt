package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.lazycal.R
import com.example.lazycal.databinding.ActivityOnboardingBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.setMargins
import androidx.lifecycle.lifecycleScope

class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    // 1) your images here
    private val images = intArrayOf(
        R.drawable.img_gym_1,
        R.drawable.img_gym_2,
        R.drawable.img_gym_3
    )

    private var currentIndex = 0
    private var autoJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        var btnlogin : com.google.android.material.button.MaterialButton = findViewById(R.id.btnLogin)
        btnlogin.setOnClickListener{
            startActivity(Intent(this, LoginActivity::class.java))
        }

        var btnsignup : com.google.android.material.button.MaterialButton = findViewById(R.id.btnSignUp)
        btnsignup.setOnClickListener{
            startActivity(Intent(this, RegisterActivity::class.java))
        }

//        // Buttons keep working
//        binding.btnSignUp.setOnClickListener {
//            Snackbar.make(binding.root, "Sign Up clicked", Snackbar.LENGTH_SHORT).show()
//        }
//        binding.btnLogin.setOnClickListener {
//            Snackbar.make(binding.root, "Log In clicked", Snackbar.LENGTH_SHORT).show()
//        }

        // 2) prepare dots (dynamic count == images count)
        setupDots(images.size)

        // 3) show first image immediately
        showImage(0)

        // (Optional) tap the image to advance manually
        binding.card.setOnClickListener { nextImage() }
    }

    override fun onStart() {
        super.onStart()
        startAutoSlide()
    }

    override fun onStop() {
        super.onStop()
        stopAutoSlide()
    }

    // ===== auto slide every 3s (lifecycle-aware) =====
    private fun startAutoSlide() {
        if (autoJob?.isActive == true) return
        autoJob = lifecycleScope.launch {
            while (isActive) {
                delay(3000)
                nextImage()
            }
        }
    }

    private fun stopAutoSlide() {
        autoJob?.cancel()
        autoJob = null
    }

    private fun nextImage() {
        currentIndex = (currentIndex + 1) % images.size
        showImage(currentIndex)
    }

    // ===== UI helpers =====
    private fun showImage(index: Int) {
        val resId = images[index]
        // simple crossfade
        binding.heroImage.animate().alpha(0f).setDuration(150).withEndAction {
            binding.heroImage.setImageResource(resId)
            binding.heroImage.animate().alpha(1f).setDuration(150).start()
        }.start()
        setActiveDot(index)
    }

    private fun setupDots(count: Int) {
        val container = binding.dots
        container.removeAllViews()
        repeat(count) { i ->
            val v = View(this).apply {
                layoutParams =
                    (android.widget.LinearLayout.LayoutParams(8.dp, 8.dp)).apply { setMargins(6.dp) }
                setBackgroundResource(R.drawable.dot_inactive)
                contentDescription = "dot $i"
            }
            container.addView(v)
        }
        setActiveDot(0)
    }

    private fun setActiveDot(index: Int) {
        binding.dots.children.forEachIndexed { i, v ->
            v.setBackgroundResource(
                if (i == index) R.drawable.dot_active else R.drawable.dot_inactive
            )
            // make the active one a pill and others round (optional)
            v.layoutParams = (v.layoutParams as android.widget.LinearLayout.LayoutParams).apply {
                width = if (i == index) 16.dp else 8.dp
                height = 8.dp
            }
            v.requestLayout()
        }
    }

    // small dp extension
    private val Int.dp get() = (this * resources.displayMetrics.density).toInt()
}