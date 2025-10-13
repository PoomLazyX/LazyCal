package com.example.lazycal

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.min

class RegisterActivity : AppCompatActivity() {

    // สำหรับวัดความแข็งแรง
    private lateinit var etPassword: EditText
    private lateinit var tvLow: TextView
    private lateinit var tvMedium: TextView
    private lateinit var tvHigh: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_register)   // ให้ตรงกับชื่อไฟล์ XML ของคุณ

        // -------- bind views --------
        etPassword = findViewById(R.id.etPassword)
        val etConfirm: EditText = findViewById(R.id.etConfirmPassword)

        tvLow = findViewById(R.id.tvLow)
        tvMedium = findViewById(R.id.tvMedium)
        tvHigh = findViewById(R.id.tvHigh)

        val ivTogglePassword: ImageView = findViewById(R.id.ivTogglePassword)
        val ivToggleConfirm: ImageView = findViewById(R.id.ivToggleConfirm)

        // -------- toggle แสดง/ซ่อนรหัสผ่าน (ใช้ฟังก์ชันเดียว) --------
        setupPasswordToggle(etPassword, ivTogglePassword)
        setupPasswordToggle(etConfirm, ivToggleConfirm)

        // -------- password strength --------
        updateStrengthBadge(Strength.LOW) // ค่าเริ่มต้น
        etPassword.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val strength = evaluatePassword(s?.toString().orEmpty())
                updateStrengthBadge(strength)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    // === toggle helper ===
    private fun setupPasswordToggle(editText: EditText, toggleIcon: ImageView) {
        var visible = false
        toggleIcon.setOnClickListener {
            visible = !visible
            if (visible) {
                editText.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                toggleIcon.setImageResource(R.drawable.ic_visibility_off)       // ไอคอนตาเปิด
            } else {
                editText.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleIcon.setImageResource(R.drawable.ic_visibility_off)   // ไอคอนตาปิด
            }
            editText.setSelection(editText.text.length) // ให้ cursor อยู่ท้ายข้อความ
        }
    }

    // === strength ===
    enum class Strength { LOW, MEDIUM, HIGH }

    private fun evaluatePassword(pw: String): Strength {
        if (pw.isEmpty()) return Strength.LOW
        val hasDigit = pw.any { it.isDigit() }
        val hasLetter = pw.any { it.isLetter() }
        val hasSymbol = pw.any { !it.isLetterOrDigit() }
        val variety = listOf(hasDigit, hasLetter, hasSymbol).count { it }
        val lengthScore = when {
            pw.length >= 12 -> 2
            pw.length >= 8  -> 1
            else            -> 0
        }
        val score = min(3, variety) + lengthScore // 0..5
        return when {
            score >= 4 -> Strength.HIGH
            score >= 2 -> Strength.MEDIUM
            else       -> Strength.LOW
        }
    }

    private fun updateStrengthBadge(level: Strength) {
        val red = 0xFFE74C3C.toInt()
        val gray = 0xFFE0E0E0.toInt()
        val dark = 0xFF212121.toInt()
        val white = 0xFFFFFFFF.toInt()
        val mid = 0xFFBDBDBD.toInt()
        val green = 0xFF2EAF62.toInt()

        fun pill(color: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f
            setColor(color)
        }
        fun neutral(tv: TextView) {
            tv.background = pill(gray)
            tv.setTextColor(dark)
            tv.setTypeface(null, Typeface.NORMAL)
        }
        neutral(tvLow); neutral(tvMedium); neutral(tvHigh)

        when (level) {
            Strength.LOW -> { tvLow.background = pill(red);   tvLow.setTextColor(white); tvLow.setTypeface(null, Typeface.BOLD) }
            Strength.MEDIUM -> { tvMedium.background = pill(mid); tvMedium.setTextColor(dark); tvMedium.setTypeface(null, Typeface.BOLD) }
            Strength.HIGH -> { tvHigh.background = pill(green); tvHigh.setTextColor(white); tvHigh.setTypeface(null, Typeface.BOLD) }
        }
    }
}
