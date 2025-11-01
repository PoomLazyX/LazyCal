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

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnGoogle: Button
    private lateinit var btnApple: Button
    private lateinit var btnFacebook: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_login)

        auth = FirebaseAuth.getInstance()

        // ---- bind views ----
        etEmail    = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnLogin   = findViewById(R.id.btnLogin)
        btnGoogle  = findViewById(R.id.btnGoogle)
        btnApple   = findViewById(R.id.btnApple)
        btnFacebook= findViewById(R.id.btnFacebook)

        // ปุ่มแอ็กชันอื่นๆ (มี/ไม่มี ก็ได้)
        listOf(btnLogin, btnGoogle, btnApple, btnFacebook).forEach { b ->
            addHoverGrowEffect(b); addPressShrinkEffect(b)
        }

        // ลืมรหัส / สมัครสมาชิก
        findViewById<TextView>(R.id.tvforgotpassword).setOnClickListener {
            startActivity(Intent(this, ForgotPWActivity::class.java))
        }
        findViewById<TextView>(R.id.tvCreateAccount).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // toggle รูปตา
        setupPasswordToggle(etPassword)

        // ✅ ล็อกอินด้วยอีเมล/รหัส → เข้า Home และ "ล้าง back stack"
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass  = etPassword.text.toString()

            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "กรุณากรอกอีเมลและรหัสผ่าน", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnLogin.isEnabled = false

            auth.signInWithEmailAndPassword(email, pass)
                .addOnCompleteListener { task ->
                    btnLogin.isEnabled = true
                    if (task.isSuccessful) {
                        val i = Intent(this, page_foodrecommend::class.java)
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        startActivity(i)
                    } else {
                        Toast.makeText(
                            this,
                            task.exception?.localizedMessage ?: "อีเมลหรือรหัสผ่านไม่ถูกต้อง",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
        }
    }

    // ---- UI helpers (ของเดิมคุณ) ----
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
