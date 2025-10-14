package com.example.lazycal

import android.view.MotionEvent
import android.view.View
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton

class LoginActivity : AppCompatActivity() {

    private lateinit var etPassword: EditText
    private lateinit var ivTogglePassword: ImageView



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_login)

        val btnLogin: MaterialButton = findViewById(R.id.btnLogin)
        val btnGoogle: MaterialButton = findViewById(R.id.btnGoogle)
        val btnApple: MaterialButton = findViewById(R.id.btnApple)
        val btnFacebook: MaterialButton = findViewById(R.id.btnFacebook)
        addHoverGrowEffect(btnLogin)      // hover: โตขึ้น (บนเมาส์/ทัชแพด)
        addPressShrinkEffect(btnLogin)    // touch: ยุบเล็กน้อย (บนมือถือ)

        // ใส่เอฟเฟ็กต์ให้ทุกปุ่ม
        listOf(btnLogin, btnGoogle, btnApple, btnFacebook).forEach { b ->
            addHoverGrowEffect(b)
            addPressShrinkEffect(b)
        }


        var tvCreate : TextView = findViewById(R.id.tvCreateAccount)
        tvCreate.setOnClickListener{
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        etPassword = findViewById(R.id.etPassword)
        ivTogglePassword = findViewById(R.id.ivTogglePassword) // ให้ id ตรงกับ XML
        setupPasswordToggle(etPassword, ivTogglePassword)

    }

    private fun setupPasswordToggle(editText: EditText, toggleIcon: ImageView) {
        var visible = false
        // เริ่มต้นเป็นซ่อน
        editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        toggleIcon.setImageResource(R.drawable.ic_visibility_off)

        toggleIcon.setOnClickListener {
            visible = !visible
            if (visible) {
                editText.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                toggleIcon.setImageResource(R.drawable.ic_visibility_off) // รูป “ตาเปิด”
            } else {
                editText.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleIcon.setImageResource(R.drawable.ic_visibility_off) // รูป “ตาปิด”
            }
            // ให้เคอร์เซอร์กลับไปท้ายข้อความหลังสลับ inputType
            editText.setSelection(editText.text?.length ?: 0)
        }
    }
    private fun addHoverGrowEffect(view: View, growTo: Float = 1.06f, duration: Long = 120L) {
        // เลือกจุดขยายจากกึ่งกลาง (สวยสุด)
        view.pivotX = view.width / 2f
        view.pivotY = view.height / 2f

        view.setOnHoverListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_HOVER_ENTER -> {
                    v.animate().scaleX(growTo).scaleY(growTo)
                        .setDuration(duration).start()
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(duration).start()
                }
            }
            // คืนค่า false ให้ระบบยังทำ tooltip/hover อื่น ๆ ต่อได้
            false
        }
    }

    private fun addPressShrinkEffect(view: View, shrinkTo: Float = 0.98f, duration: Long = 70L) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(shrinkTo).scaleY(shrinkTo)
                        .setDuration(duration).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(duration).start()
                }
            }
            // คืนค่า false เพื่อให้ click ปกติยังทำงาน
            false
        }
    }

}
