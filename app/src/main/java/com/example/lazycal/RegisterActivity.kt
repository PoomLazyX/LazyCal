package com.example.lazycal

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.example.lazycal.databinding.PageRegisterBinding // <<< 1. Import View Binding
import kotlin.math.min

class RegisterActivity : AppCompatActivity() {

    // Firebase
    private lateinit var auth: FirebaseAuth

    // <<< 2. ประกาศ Binding
    private lateinit var binding: PageRegisterBinding

    // (ลบตัวแปร View ทั้งหมด: etname, btnSignUp, etEmail ฯลฯ)
    // (ลบ tvLow, tvMedium, tvHigh)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // <<< 3. ตั้งค่า View Binding
        binding = PageRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // --------- Firebase ----------
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()

        // --------- bind views ----------
        // (ลบ findViewById ทั้งหมด)
        binding.btnBack.setOnClickListener { finish() }

        // เรียกใช้ password toggle ให้ทั้งสองช่อง
        setupPasswordToggle(binding.etPassword)
        setupPasswordToggle(binding.etConfirmPassword)

        // เอฟเฟกต์โฮเวอร์/กด ให้ทุกปุ่ม
        listOf(binding.btnSignUp).forEach { b -> // <<< 4. ใช้ binding
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }

        // --------- strength meter ----------
        updateStrengthBadge(Strength.LOW)
        binding.etPassword.addTextChangedListener(object : TextWatcher { // <<< 4. ใช้ binding
            override fun afterTextChanged(s: Editable?) {
                val strength = evaluatePassword(s?.toString().orEmpty())
                updateStrengthBadge(strength)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // --------- Sign Up ----------
        binding.btnSignUp.setOnClickListener { signUp() } // <<< 4. ใช้ binding
    }

    // ============== Actions ==============

    private fun signUp() {
        // <<< 4. ใช้ binding
        val email = binding.etEmail.text.toString().trim()
        val pw = binding.etPassword.text.toString()
        val confirm = binding.etConfirmPassword.text.toString()
        val name = binding.etname.text.toString().trim()

        // <<< 5. ใช้ String Resource สำหรับ Error
        if (name.isEmpty()) {
            binding.etname.error = getString(R.string.error_name_required)
            binding.etname.requestFocus()
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = getString(R.string.error_invalid_email)
            binding.etEmail.requestFocus()
            return
        }
        val validLength = pw.length in 8..16
        val has2Kinds = listOf(
            pw.any { it.isDigit() },
            pw.any { it.isLetter() },
            pw.any { !it.isLetterOrDigit() }
        ).count { it } >= 2
        if (!(validLength && has2Kinds)) {
            binding.etPassword.error = getString(R.string.error_password_rules_toast)
            binding.etPassword.requestFocus()
            return
        }
        if (pw != confirm) {
            binding.etConfirmPassword.error = getString(R.string.error_password_mismatch)
            binding.etConfirmPassword.requestFocus()
            return
        }

        setLoading(true)
        auth.createUserWithEmailAndPassword(email, pw)
            .addOnCompleteListener { t ->
                setLoading(false)
                if (t.isSuccessful) {
                    // <<< 5. ใช้ String Resource สำหรับ Toast
                    val userEmail = auth.currentUser?.email ?: ""
                    Toast.makeText(this, getString(R.string.register_success_toast, userEmail), Toast.LENGTH_SHORT).show()

                    val i = Intent(this, SpecifyActivity::class.java).apply {
                        putExtra("etname", name) // ส่งชื่อไปให้หน้า Specify
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    startActivity(i)
                } else {
                    // <<< 5. ใช้ String Resource สำหรับ Toast
                    Toast.makeText(this, t.exception?.localizedMessage ?: getString(R.string.register_fail_toast), Toast.LENGTH_LONG).show()
                }
            }
    }


    // ============== Password Toggle ==============
    // (ฟังก์ชันนี้เหมือนเดิม ไม่ต้องแก้)
    private fun setupPasswordToggle(editText: EditText) {
        var visible = false
        val originalTypeface = editText.typeface
        val originalLetterSpacing = editText.letterSpacing
        editText.transformationMethod = PasswordTransformationMethod.getInstance()
        editText.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_visibility_off, 0)

        editText.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                val tappedRight = event.x >= (editText.width - editText.compoundPaddingRight)
                if (tappedRight) {
                    visible = !visible
                    val sel = editText.selectionEnd
                    if (visible) {
                        editText.transformationMethod = HideReturnsTransformationMethod.getInstance()
                        editText.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_visibility_off, 0)
                    } else {
                        editText.transformationMethod = PasswordTransformationMethod.getInstance()
                        editText.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_visibility_off, 0)
                    }
                    editText.typeface = originalTypeface
                    editText.letterSpacing = originalLetterSpacing
                    editText.setSelection(sel)
                    return@setOnTouchListener true
                }
            }
            false
        }
    }

    private fun setLoading(b: Boolean) {
        // <<< 4. ใช้ binding
        binding.progress.visibility = if (b) View.VISIBLE else View.GONE
        binding.btnSignUp.isEnabled = !b
        binding.etEmail.isEnabled = !b
        binding.etPassword.isEnabled = !b
        binding.etConfirmPassword.isEnabled = !b
        binding.etname.isEnabled = !b // <<< ⭐️ เพิ่ม: ปิดการใช้งานช่องชื่อด้วย
        binding.btnSignUp.alpha = if (b) 0.6f else 1f
    }

    // ============== Strength meter ==============
    // (ฟังก์ชันนี้เหมือนเดิม ไม่ต้องแก้)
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

        // <<< 4. ใช้ binding
        neutral(binding.tvLow); neutral(binding.tvMedium); neutral(binding.tvHigh)

        when (level) {
            Strength.LOW    -> { binding.tvLow.background = pill(red);   binding.tvLow.setTextColor(white); binding.tvLow.setTypeface(null, Typeface.BOLD) }
            Strength.MEDIUM -> { binding.tvMedium.background = pill(mid); binding.tvMedium.setTextColor(dark); binding.tvMedium.setTypeface(null, Typeface.BOLD) }
            Strength.HIGH   -> { binding.tvHigh.background = pill(green); binding.tvHigh.setTextColor(white); binding.tvHigh.setTypeface(null, Typeface.BOLD) }
        }
    }

    // <<< ⭐️ 6. ย้ายฟังก์ชัน Helper เข้ามาในคลาส ⭐️ >>>
    private fun addHoverGrowEffect(view: View, growTo: Float = 1.06f, duration: Long = 120L) {
        view.setOnHoverListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_HOVER_ENTER ->
                    v.animate().scaleX(growTo).scaleY(growTo).setDuration(duration).start()
                MotionEvent.ACTION_HOVER_EXIT  ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }

    private fun addPressShrinkEffect(view: View, shrinkTo: Float = 0.98f, duration: Long = 70L) {
        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(shrinkTo).scaleY(shrinkTo).setDuration(duration).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }
}