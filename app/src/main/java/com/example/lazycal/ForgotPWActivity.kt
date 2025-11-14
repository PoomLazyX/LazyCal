package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.example.lazycal.databinding.PageForgotpasswordBinding // <<< 1. Import View Binding

class ForgotPWActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var binding: PageForgotpasswordBinding // <<< 2. ประกาศตัวแปร Binding

    // (ลบ etEmail, btnSubmit)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // <<< 3. ตั้งค่า View Binding
        binding = PageForgotpasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ปุ่มย้อนกลับ (ใช้ binding)
        binding.btnBack.setOnClickListener { finish() }

        // (โค้ด findViewById<AppCompatButton> ที่คุณมีอาจจะไม่จำเป็นแล้ว)
        // ถ้าปุ่ม Submit ใน XML คือ <Button> โค้ดนี้จะทำงาน
        binding.btnSubmit.setOnClickListener { sendReset() }

        // Firebase
        // หมายเหตุ: ปกติ FirebaseApp.initializeApp(this) จะถูกเรียกแค่ครั้งเดียว
        // ในคลาส Application แต่ถ้าคุณทำแบบนี้อยู่แล้วก็ไม่เป็นไรครับ
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()

        // (ลบ findViewById)

        // เอฟเฟกต์โฮเวอร์/กด ให้ทุกปุ่ม
        listOf(binding.btnSubmit).forEach { b -> // <<< 4. ใช้ Binding
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }
    }

    private fun sendReset() {
        val email = binding.etEmail.text.toString().trim() // <<< 4. ใช้ Binding

        // ตรวจความถูกต้องของอีเมล
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = getString(R.string.error_invalid_email) // <<< 5. ใช้ String Resource
            binding.etEmail.requestFocus()
            return
        }

        setLoading(true)
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    // <<< 5. ใช้ String Resource (พร้อมส่งค่าตัวแปร)
                    Toast.makeText(this, getString(R.string.forgot_password_success_toast, email), Toast.LENGTH_LONG).show()
                    startActivity(Intent(this, CheckEmailPWActivity::class.java))
                } else {
                    // <<< 5. ใช้ String Resource (เป็น Fallback)
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: getString(R.string.forgot_password_fail_toast),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSubmit.isEnabled = !loading // <<< 4. ใช้ Binding
        binding.etEmail.isEnabled = !loading // <<< 4. ใช้ Binding
        binding.btnSubmit.alpha = if (loading) 0.6f else 1f // <<< 4. ใช้ Binding
    }

    // (ฟังก์ชัน addHoverGrowEffect และ addPressShrinkEffect ไม่ต้องแก้ไข)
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