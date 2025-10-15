package com.example.lazycal

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlin.math.min

class RegisterActivity : AppCompatActivity() {

    // Firebase
    private lateinit var auth: FirebaseAuth

    private lateinit var etname: EditText
    // U
    private lateinit var btnSignUp: Button
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirm: EditText
    private var progress: ProgressBar? = null

    // strength badges
    private lateinit var tvLow: TextView
    private lateinit var tvMedium: TextView
    private lateinit var tvHigh: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.page_register)

        // --------- Firebase ----------
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()

        // --------- bind views ----------
        findViewById<ImageButton>(R.id.btnBack)?.setOnClickListener { finish() }

        etname     = findViewById(R.id.etname)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        etConfirm = findViewById(R.id.etConfirmPassword)
        btnSignUp = findViewById(R.id.btnSignUp)
        progress = findViewById(R.id.progress)   // ถ้าไม่มีใน layout จะเป็น null (ไม่ crash)

        tvLow = findViewById(R.id.tvLow)
        tvMedium = findViewById(R.id.tvMedium)
        tvHigh = findViewById(R.id.tvHigh)

        val ivTogglePassword: ImageView = findViewById(R.id.ivTogglePassword)
        val ivToggleConfirm: ImageView = findViewById(R.id.ivToggleConfirm)




        // --------- toggle แสดง/ซ่อนรหัสผ่าน ----------
        setupPasswordToggle(etPassword, ivTogglePassword)
        setupPasswordToggle(etConfirm, ivToggleConfirm)

        // --------- strength meter ----------
        updateStrengthBadge(Strength.LOW)
        etPassword.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val strength = evaluatePassword(s?.toString().orEmpty())
                updateStrengthBadge(strength)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        // --------- Sign Up ----------
        btnSignUp.setOnClickListener { signUp() }
    }

    // ============== Actions ==============

    private fun signUp() {
        val email = etEmail.text.toString().trim()
        val pw = etPassword.text.toString()
        val confirm = etConfirm.text.toString()
        val name = etname.text.toString().trim()   // << อ่านชื่อจาก etName

        if (name.isEmpty()) { etname.error = "กรอกชื่อ"; etname.requestFocus(); return }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "อีเมลไม่ถูกต้อง"; etEmail.requestFocus(); return
        }
        val validLength = pw.length in 8..16
        val has2Kinds = listOf(
            pw.any { it.isDigit() },
            pw.any { it.isLetter() },
            pw.any { !it.isLetterOrDigit() }
        ).count { it } >= 2
        if (!(validLength && has2Kinds)) {
            etPassword.error = "รหัสผ่าน 8–16 ตัว และต้องมีอย่างน้อย 2 ประเภท"
            etPassword.requestFocus(); return
        }
        if (pw != confirm) { etConfirm.error = "รหัสผ่านไม่ตรงกัน"; etConfirm.requestFocus(); return }

        setLoading(true)
        auth.createUserWithEmailAndPassword(email, pw)
            .addOnCompleteListener { t ->
                setLoading(false)
                if (t.isSuccessful) {
                    Toast.makeText(this, "สมัครสำเร็จ: ${auth.currentUser?.email}", Toast.LENGTH_SHORT).show()

                    // ส่งชื่อไป SpecifyActivity
                    val i = Intent(this, SpecifyActivity::class.java)
                    i.putExtra("username", name)   // key "username" ฝั่ง Specify จะรับด้วย intent.getStringExtra("username")
                    startActivity(i)

                    // ถ้าไม่อยากให้ย้อนกลับ Register:
                    // finish()
                } else {
                    Toast.makeText(this, t.exception?.localizedMessage ?: "สมัครไม่สำเร็จ", Toast.LENGTH_LONG).show()
                }
            }
    }



    private fun setLoading(b: Boolean) {
        progress?.visibility = if (b) View.VISIBLE else View.GONE
        btnSignUp.isEnabled = !b
        etEmail.isEnabled = !b
        etPassword.isEnabled = !b
        etConfirm.isEnabled = !b
        btnSignUp.alpha = if (b) 0.6f else 1f
    }

    // ============== Password Toggle ==============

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
                toggleIcon.setImageResource(R.drawable.ic_visibility_off) // ตาเปิด
            } else {
                editText.inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                toggleIcon.setImageResource(R.drawable.ic_visibility_off) // ตาปิด
            }
            editText.setSelection(editText.text?.length ?: 0)
        }
    }

    // ============== Strength meter ==============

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
            Strength.LOW    -> { tvLow.background = pill(red);   tvLow.setTextColor(white); tvLow.setTypeface(null, Typeface.BOLD) }
            Strength.MEDIUM -> { tvMedium.background = pill(mid); tvMedium.setTextColor(dark); tvMedium.setTypeface(null, Typeface.BOLD) }
            Strength.HIGH   -> { tvHigh.background = pill(green); tvHigh.setTextColor(white); tvHigh.setTypeface(null, Typeface.BOLD) }
        }
    }
}
