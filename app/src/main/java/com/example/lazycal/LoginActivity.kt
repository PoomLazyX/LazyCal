package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.example.lazycal.databinding.PageLoginBinding // <<< 1. Import View Binding

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var binding: PageLoginBinding // <<< 2. ประกาศตัวแปร Binding

    // (ลบตัวแปร etEmail, etPassword, btnLogin ฯลฯ)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // <<< 3. ตั้งค่า View Binding
        binding = PageLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        // (ลบ findViewById ทั้งหมด)

        // ปุ่มแอ็กชันอื่นๆ (มี/ไม่มี ก็ได้)
        // <<< 4. เปลี่ยนมาใช้ binding
        listOf(binding.btnLogin, binding.btnGoogle, binding.btnApple, binding.btnFacebook).forEach { b ->
            addHoverGrowEffect(b); addPressShrinkEffect(b)
        }

        // ลืมรหัส / สมัครสมาชิก
        binding.tvforgotpassword.setOnClickListener { // <<< 4. เปลี่ยนมาใช้ binding
            startActivity(Intent(this, ForgotPWActivity::class.java))
        }
        binding.tvCreateAccount.setOnClickListener { // <<< 4. เปลี่ยนมาใช้ binding
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // toggle รูปตา
        setupPasswordToggle(binding.etPassword) // <<< 4. เปลี่ยนมาใช้ binding

        // ✅ ล็อกอินด้วยอีเมล/รหัส → เข้า Home และ "ล้าง back stack"
        binding.btnLogin.setOnClickListener { // <<< 4. เปลี่ยนมาใช้ binding
            val email = binding.etEmail.text.toString().trim()
            val pass  = binding.etPassword.text.toString()

            if (email.isEmpty() || pass.isEmpty()) {
                // <<< 5. แก้ไข Toast
                Toast.makeText(this, getString(R.string.login_error_fill_email_password), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.btnLogin.isEnabled = false

            auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener { task ->
                    binding.btnLogin.isEnabled = true
                    if (task.isSuccessful) {
                        val i = Intent(this, HomeActivity::class.java)
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        startActivity(i)
                    } else {
                        // <<< 5. แก้ไข Toast (Fallback)
                        Toast.makeText(
                            this,
                            task.exception?.localizedMessage ?: getString(R.string.login_error_login_failed),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
        }
    }

    // ---- UI helpers (ของเดิมคุณ) ----
    // (ฟังก์ชันเหล่านี้ไม่จำเป็นต้องแก้ไข)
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
                    editText.transformationMethod =
                        if (visible) HideReturnsTransformationMethod.getInstance()
                        else PasswordTransformationMethod.getInstance()
                    editText.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_visibility_off, 0)
                    editText.typeface = originalTypeface
                    editText.letterSpacing = originalLetterSpacing
                    editText.setSelection(sel)
                    return@setOnTouchListener true
                }
            }
            false
        }
    }

    private fun addHoverGrowEffect(view: View, growTo: Float = 1.06f, duration: Long = 120L) {
        view.setOnHoverListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_HOVER_ENTER -> v.animate().scaleX(growTo).scaleY(growTo).setDuration(duration).start()
                MotionEvent.ACTION_HOVER_EXIT  -> v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }

    private fun addPressShrinkEffect(view: View, shrinkTo: Float = 0.98f, duration: Long = 70L) {
        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(shrinkTo).scaleY(shrinkTo).setDuration(duration).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
            }
            false
        }
    }
}