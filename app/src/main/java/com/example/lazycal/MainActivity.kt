package com.example.lazycal

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.example.lazycal.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvStatus: TextView
    private lateinit var progress: ProgressBar
    private lateinit var btnSignUp: Button
    private lateinit var btnLogin: Button
    private lateinit var btnForgot: Button
    private lateinit var btnSignOut: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // init UI
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        tvStatus = findViewById(R.id.tvStatus)
        progress = findViewById(R.id.progress)
        btnSignUp = findViewById(R.id.btnSignUp)
        btnLogin = findViewById(R.id.btnLogin)
        btnForgot = findViewById(R.id.btnForgot)
        btnSignOut = findViewById(R.id.btnSignOut)

        // init Firebase
        FirebaseApp.initializeApp(this) // เผื่อบางเครื่องต้องการ
        auth = FirebaseAuth.getInstance()
        updateStatus()

        btnSignUp.setOnClickListener { signUp() }
        btnLogin.setOnClickListener { login() }
        btnForgot.setOnClickListener { sendReset() }
        btnSignOut.setOnClickListener { signOut() }



    }

    private fun signUp() {
        val email = etEmail.text.toString().trim()
        val pw = etPassword.text.toString()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "อีเมลไม่ถูกต้อง"; return
        }
        if (pw.length < 6) {
            etPassword.error = "รหัสผ่านอย่างน้อย 6 ตัว"; return
        }
        setLoading(true)
        auth.createUserWithEmailAndPassword(email, pw)
            .addOnCompleteListener { t ->
                setLoading(false)
                if (t.isSuccessful) {
                    Toast.makeText(this, "สมัครสำเร็จ: ${auth.currentUser?.email}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, t.exception?.localizedMessage ?: "สมัครไม่สำเร็จ", Toast.LENGTH_LONG).show()
                }
                updateStatus()
            }
    }

    private fun login() {
        val email = etEmail.text.toString().trim()
        val pw = etPassword.text.toString()
        if (email.isEmpty() || pw.isEmpty()) {
            Toast.makeText(this, "กรอกอีเมลและรหัสผ่าน", Toast.LENGTH_SHORT).show(); return
        }
        setLoading(true)
        auth.signInWithEmailAndPassword(email, pw)
            .addOnCompleteListener { t ->
                setLoading(false)
                if (t.isSuccessful) {
                    Toast.makeText(this, "เข้าสู่ระบบสำเร็จ", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, t.exception?.localizedMessage ?: "เข้าสู่ระบบไม่สำเร็จ", Toast.LENGTH_LONG).show()
                }
                updateStatus()
            }
    }

    private fun sendReset() {
        val email = etEmail.text.toString().trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "ใส่อีเมลให้ถูกก่อนส่งรีเซ็ต"; return
        }
        setLoading(true)
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { t ->
                setLoading(false)
                if (t.isSuccessful) {
                    Toast.makeText(this, "ส่งอีเมลรีเซ็ตรหัสผ่านแล้ว", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, t.exception?.localizedMessage ?: "ส่งอีเมลไม่สำเร็จ", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun signOut() {
        auth.signOut()
        Toast.makeText(this, "ออกจากระบบแล้ว", Toast.LENGTH_SHORT).show()
        updateStatus()
    }

    private fun updateStatus() {
        val user = auth.currentUser
        tvStatus.text = if (user == null) {
            "Status: Signed out"
        } else {
            "Status: Signed in as ${user.email} (uid=${user.uid.take(8)}...)"
        }
    }

    private fun setLoading(b: Boolean) {
        progress.visibility = if (b) View.VISIBLE else View.GONE
        btnSignUp.isEnabled = !b
        btnLogin.isEnabled = !b
        btnForgot.isEnabled = !b
        btnSignOut.isEnabled = !b
    }
}
