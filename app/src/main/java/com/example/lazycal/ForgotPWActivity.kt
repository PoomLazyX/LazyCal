package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth

class ForgotPWActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var etEmail: EditText
    private lateinit var btnSubmit: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_forgotpassword)


        // ปุ่มย้อนกลับ (มีใน XML)
        findViewById<ImageButton>(R.id.btnBack)?.setOnClickListener { finish() }
        findViewById<androidx.appcompat.widget.AppCompatButton>(R.id.btnSubmit)?.setOnClickListener { finish() }

        // Firebase
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()

        // Bind views ให้ตรงกับ XML ของคุณ
        etEmail = findViewById(R.id.etEmail)
        btnSubmit = findViewById(R.id.btnSubmit)

        // ส่งอีเมลรีเซ็ตรหัสผ่าน
        btnSubmit.setOnClickListener { sendReset() }

        // เอฟเฟกต์โฮเวอร์/กด ให้ทุกปุ่ม
        listOf(btnSubmit).forEach { b ->
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }
    }

    private fun sendReset() {
        val email = etEmail.text.toString().trim()

        // ตรวจความถูกต้องของอีเมล
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "ใส่อีเมลให้ถูกต้อง"
            etEmail.requestFocus()
            return
        }

        setLoading(true)
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    Toast.makeText(this, "ส่งอีเมลรีเซ็ตสำเร็จ ไปที่ $email", Toast.LENGTH_LONG).show()
                    startActivity(Intent(this, CheckEmailPWActivity::class.java))
                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: "ส่งอีเมลไม่สำเร็จ",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun setLoading(loading: Boolean) {

        btnSubmit.isEnabled = !loading
        etEmail.isEnabled = !loading
        btnSubmit.alpha = if (loading) 0.6f else 1f
    }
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
