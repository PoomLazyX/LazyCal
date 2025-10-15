package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class LoginActivity : AppCompatActivity() {

    private lateinit var etPassword: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_login)

        val btnLogin: MaterialButton = findViewById(R.id.btnLogin)
        val btnGoogle: MaterialButton = findViewById(R.id.btnGoogle)
        val btnApple: MaterialButton = findViewById(R.id.btnApple)
        val btnFacebook: MaterialButton = findViewById(R.id.btnFacebook)

        // เอฟเฟกต์โฮเวอร์/กด ให้ทุกปุ่ม
        listOf(btnLogin, btnGoogle, btnApple, btnFacebook).forEach { b ->
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }

        // นำทาง
        findViewById<TextView>(R.id.tvforgotpassword).setOnClickListener {
            startActivity(Intent(this, ForgotPWActivity::class.java))
        }
        findViewById<TextView>(R.id.tvCreateAccount).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // Toggle password แบบ drawableEnd + transformationMethod (ไม่ทำตัวหนังสือห่าง)
        etPassword = findViewById(R.id.etPassword)
        setupPasswordToggle(etPassword)
    }

    /** Toggle แบบใช้ drawableEnd + transformationMethod (แนะนำ) */
    private fun setupPasswordToggle(editText: EditText) {
        var visible = false

        // บันทึกค่าฟอนต์/ระยะเดิมไว้
        val originalTypeface = editText.typeface
        val originalLetterSpacing = editText.letterSpacing

        // ตั้งค่าเริ่มต้น: ซ่อนรหัส + ไอคอนตาปิด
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
                        editText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                            0, 0, R.drawable.ic_visibility_off, 0
                        )
                    } else {
                        editText.transformationMethod = PasswordTransformationMethod.getInstance()
                        editText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                            0, 0, R.drawable.ic_visibility_off, 0
                        )
                    }

                    // 🔧 สำคัญ: คืนฟอนต์/ระยะเดิมทุกครั้งหลังสลับ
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
