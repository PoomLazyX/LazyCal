package com.example.lazycal

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.isVisible
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.example.lazycal.databinding.PageHomeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import com.google.firebase.Firebase
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import kotlin.math.roundToInt
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
class HomeActivity : AppCompatActivity() {

    private lateinit var dayCells: List<View>
    private lateinit var tvDows:  List<TextView>
    private lateinit var tvDates: List<TextView>

    private var calMax = 2300
    private var foodCal = 0       // calories consumed today
    private var exerciseCal = 0

    // Macro goals (g)
    private var carbsGoal = 100
    private var fatGoal = 100
    private var proteinGoal = 100

    // Macro progress (g)
    private var carbsG = 0
    private var fatG = 0
    private var proteinG = 0

    private val maxGlasses = 8
    private var waterCount = 0
    private lateinit var glassViews: List<ImageView>

    private lateinit var binding: PageHomeBinding
    private var foodExpanded = false

    // ---- Ratios (ปรับได้) ----
    private val CARB_RATIO    = 0.50
    private val PROTEIN_RATIO = 0.20
    private val FAT_RATIO     = 0.30
    // วันที่ที่กำลังแสดงบนหน้า Home (เริ่มจากวันนี้)
    private var selectedDate: LocalDate = LocalDate.now()

    // แปลง LocalDate -> "dd-MM-yyyy" ให้ตรงกับ key ใน Firestore
    private fun dateKeyFor(date: LocalDate): String =
        String.format("%02d-%02d-%04d", date.dayOfMonth, date.monthValue, date.year)

    // key ของวันที่ที่เลือกอยู่ตอนนี้
    private fun currentDateKey(): String = dateKeyFor(selectedDate)

    // ⭐ ใช้เก็บผลลัพธ์เป้าหมาย macro จาก TDEE + EatingGoal
    data class MacroGoals(
        val calGoal: Int,
        val carbsGoal: Int,
        val fatGoal: Int,
        val proteinGoal: Int
    )

    /**
     * ⭐ คำนณเป้าหมายแคล + macro (กรัม) จาก TDEE + EatingGoal
     * eatingGoal = "balance" | "high_carb" | "high_protein" | "low_fat"
     */
    // (ฟังก์ชันนี้เป็น Logic ภายใน - ไม่ต้องแก้)
    private fun computeMacroGoals(tdee: Double, eatingGoal: String?): MacroGoals {
        val calGoal = tdee.roundToInt()
        val (carbRatio, proteinRatio, fatRatio) = when (eatingGoal) {
            "high_carb" -> Triple(0.60, 0.15, 0.25)
            "high_protein" -> Triple(0.40, 0.30, 0.30)
            "low_fat" -> Triple(0.50, 0.25, 0.25)
            "balance", null -> Triple(CARB_RATIO, PROTEIN_RATIO, FAT_RATIO)
            else -> Triple(CARB_RATIO, PROTEIN_RATIO, FAT_RATIO)
        }
        val carbsG   = (calGoal * carbRatio / 4.0).roundToInt()
        val proteinG = (calGoal * proteinRatio / 4.0).roundToInt()
        val fatG     = (calGoal * fatRatio / 9.0).roundToInt()
        return MacroGoals(
            calGoal    = calGoal,
            carbsGoal  = carbsG,
            fatGoal    = fatG,
            proteinGoal = proteinG
        )
    }

    // ---- Firestore listener ----
    private var intakeListener: ListenerRegistration? = null

    // ------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = PageHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Overflow menu
        binding.btnOverflow.setOnClickListener { v ->
            val themedCtx = ContextThemeWrapper(this, R.style.ThemeOverlay_LazyCal_PopupMenu)
            val popup = PopupMenu(themedCtx, v)
            popup.menuInflater.inflate(R.menu.home_menu, popup.menu)
            popup.setForceShowIcon(true)

            val tint = ContextCompat.getColor(this, R.color.textPrimary)
            for (i in 0 until popup.menu.size()) {
                popup.menu.getItem(i).icon?.let { d ->
                    DrawableCompat.setTint(DrawableCompat.wrap(d), tint)
                }
            }

            //go to Edit Profile
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_profile -> { val intent = Intent(this, EditProfile::class.java)
                        startActivity(intent)
                        true
                    }
                    R.id.action_sign_out -> {
                        confirmSignOut() // <<< แก้ไข Dialog แล้ว
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }

        // map ids (0..6)
        dayCells = listOf(
            binding.dayCell0, binding.dayCell1, binding.dayCell2,
            binding.dayCell3, binding.dayCell4, binding.dayCell5, binding.dayCell6
        )
        tvDows   = listOf(
            binding.tvDow0, binding.tvDow1, binding.tvDow2,
            binding.tvDow3, binding.tvDow4, binding.tvDow5, binding.tvDow6
        )
        tvDates  = listOf(
            binding.tvDate0, binding.tvDate1, binding.tvDate2,
            binding.tvDate3, binding.tvDate4, binding.tvDate5, binding.tvDate6
        )

        setupWeekRow()   // <<< แก้ไขแล้ว

        // ---- ให้กดเปลี่ยนวันได้ ----
        dayCells.forEachIndexed { index, view ->
            view.setOnClickListener { onDayCellClicked(index) }
        }

        // รูปปฏิทิน -> DatePicker
        binding.imgCalendar.setOnClickListener {
            showDatePicker()
        }

        glassViews = listOf(
            binding.glass0, binding.glass1, binding.glass2, binding.glass3,
            binding.glass4, binding.glass5, binding.glass6, binding.glass7
        )

        calMax = 2300
        foodCal = 0
        exerciseCal = 0
        updateCalUI()
        updateMacrosUI() // <<< แก้ไขแล้ว
        renderWaterRow() // <<< แก้ไขแล้ว

        // Navigation cards
        binding.cardCalculator.setOnClickListener {
            startActivity(Intent(this, CalculatorActivity::class.java))
        }
        binding.cardFoodRec.setOnClickListener {
            startActivity(Intent(this, page_foodrecommend::class.java))
        }
        binding.cardExercise.setOnClickListener {
            val intent = Intent(this, ExerciseActivity::class.java)
                .putExtra("dateKey", currentDateKey())   // 👈 ส่งวันที่ที่เลือกอยู่ เช่น 14-11-2025
            startActivity(intent)
        }


        // Water tracker clicks
        glassViews.forEachIndexed { index, iv ->
            iv.setOnClickListener { onGlassClicked(index) }
        }

        // Header row toggles expand/collapse
        val toggle = View.OnClickListener { toggleFoodCard() }
        binding.foodHeader.setOnClickListener(toggle)
        binding.ivFoodArrow.setOnClickListener(toggle)

        // <<< ⭐️ แก้ไข: ตั้งค่าแถวอาหาร (ใช้ String Resource) ⭐️ >>>
        setFoodRow(binding.rowBreakfast.root, getString(R.string.meal_breakfast), R.drawable.ic_breakfast, "breakfast")
        setFoodRow(binding.rowLunch.root,     getString(R.string.meal_lunch),     R.drawable.ic_lunch,     "lunch")
        setFoodRow(binding.rowDinner.root,    getString(R.string.meal_dinner),    R.drawable.ic_dinner,    "dinner")
        setFoodRow(binding.rowSnacks.root,    getString(R.string.meal_snacks),    R.drawable.ic_snack,     "snack")

        loadUserGoalsFromFirestore() // <<< แก้ไขแล้ว
    }

    // ---- start/stop realtime listener ----
    override fun onStart() {
        super.onStart()
        loadUserGoalsFromFirestore()
        reloadForSelectedDate()
        loadWeeklyExerciseGoalToUI()
        loadStreakToUI()
    }

    /**
     * โหลดเป้าออกกำลังกายต่อสัปดาห์ + รวมแคลที่เบิร์นจริงในสัปดาห์นี้
     * แล้วเอาไปเซ็ตข้อความที่ TextView: home_exercise_goal_placeholder
     */
    private fun loadWeeklyExerciseGoalToUI() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = Firebase.firestore

        // ดึงเป้า weekly จาก users/{uid}/exerciseGoal/weekly
        db.collection("users").document(uid)
            .collection("exerciseGoal").document("weekly")
            .get()
            .addOnSuccessListener { doc ->
                val weeklyGoal = (doc.getLong("weeklyBurnGoal") ?: 0L).toInt()

                // รวมแคลออกกำลังกายของ "สัปดาห์นี้" จาก collection exercises
                fetchWeeklyExerciseBurn(uid, selectedDate) { burnedThisWeek ->

                    val text = if (weeklyGoal > 0) {
                        // strings.xml: "สัปดาห์นี้ออกกำลังกายแล้ว %1$d/%2$d kcal"
                        getString(
                            R.string.home_exercise_weekly_goal_format,
                            burnedThisWeek,
                            weeklyGoal
                        )
                    } else {
                        // strings.xml: "สัปดาห์นี้ออกกำลังกายแล้ว %1$d kcal"
                        getString(
                            R.string.home_exercise_weekly_burn_only_format,
                            burnedThisWeek
                        )
                    }

                    // อัปเดต TextView บนการ์ดออกกำลังกาย
                    binding.ExerciseGoal.text = text
                }
            }
    }

    override fun onStop() {
        super.onStop()
        stopIntakeListener()
    }

    private fun stopIntakeListener() {
        intakeListener?.remove()
        intakeListener = null
    }

    // ------------------------------ UI helpers ------------------------------

    // <<< ⭐️ แก้ไข: ใช้ Array วันภาษาไทย ⭐️ >>>
    // แถวสัปดาห์ด้านบน – ใช้ selectedDate เป็นตัวกลาง
    private fun setupWeekRow() {
        val startOfWeek = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val today = LocalDate.now()

        val dowLabels = arrayOf(
            getString(R.string.dow_sun), getString(R.string.dow_mon), getString(R.string.dow_tue),
            getString(R.string.dow_wed), getString(R.string.dow_thu), getString(R.string.dow_fri),
            getString(R.string.dow_sat)
        )

        for (i in 0..6) {
            val date = startOfWeek.plusDays(i.toLong())
            val isFuture = date.isAfter(today)

            tvDows[i].text = dowLabels[i]
            tvDates[i].text = date.dayOfMonth.toString()

            // reset style
            tvDows[i].setTextColor(getColor(R.color.textSecondary))
            tvDates[i].setTextColor(getColor(R.color.textSecondary))
            dayCells[i].background = null

            // ถ้าเป็นวันอนาคต -> กดไม่ได้ + จางลง
            dayCells[i].isEnabled = !isFuture
            val alpha = if (isFuture) 0.3f else 1f
            tvDows[i].alpha = alpha
            tvDates[i].alpha = alpha
        }

        // highlight วันที่ที่เลือก
        val idxSelected = ChronoUnit.DAYS.between(startOfWeek, selectedDate).toInt()
        if (idxSelected in 0..6) {
            dayCells[idxSelected].background = getDrawable(R.drawable.bg_today_chip)
            tvDows[idxSelected].setTextColor(getColor(android.R.color.white))
            tvDates[idxSelected].setTextColor(getColor(android.R.color.white))
        }
    }

    // กดที่ช่องวัน (อา–ส) ด้านบน
    private fun onDayCellClicked(index: Int) {
        val startOfWeek = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val candidate = startOfWeek.plusDays(index.toLong())
        val today = LocalDate.now()

        if (candidate.isAfter(today)) return

        selectedDate = candidate
        setupWeekRow()
        reloadForSelectedDate()
    }

    // กดไอคอนปฏิทิน -> เปิด DatePicker แล้วไปวันนั้น
    private fun showDatePicker() {
        val d = selectedDate
        val dialog = android.app.DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                // month จาก DatePicker เริ่ม 0 ต้อง +1 กลับ
                selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                setupWeekRow()
                reloadForSelectedDate()
            },
            d.year,
            d.monthValue - 1,
            d.dayOfMonth
        )

        dialog.datePicker.maxDate = System.currentTimeMillis()

        dialog.show()
    }
    // โหลดข้อมูลทุกอย่างของวันที่เลือก (อาหาร, macro, น้ำ, แคลออกกำลัง)
    private fun reloadForSelectedDate() {
        loadTodayWaterFromSummary()   // ตอนนี้จะใช้ currentDateKey()
        loadTodayExerciseBurn()       // ใช้ currentDateKey()
        startIntakeListener()         // ใช้ currentDateKey()
        loadWeeklyExerciseGoalToUI()
    }

    private fun remainingCalories(): Int {
        val remaining = calMax - foodCal + exerciseCal
        return remaining.coerceAtLeast(0)
    }

    // <<< ⭐️ แก้ไข: อัปเดต tvFoodKcal ให้ใช้ Format string ⭐️ >>>
    private fun updateCalUI() {
        binding.calGauge.setMax(calMax)
        binding.calGauge.setValue(remainingCalories())
        binding.tvFoodCal.text = foodCal.toString()
        binding.tvExerciseCal.text = exerciseCal.toString()
        binding.tvFoodKcal.text = getString(R.string.home_kcal_format, foodCal)
    }

    // (addFood, addExercise, setCalorieGoal - เหมือนเดิม)
    fun addFood(kcal: Int) { foodCal = (foodCal + kcal).coerceAtLeast(0); updateCalUI() }
    fun addExercise(kcal: Int) { exerciseCal = (exerciseCal + kcal).coerceAtLeast(0); updateCalUI() }
    fun setCalorieGoal(newMax: Int) { calMax = newMax.coerceAtLeast(1); updateCalUI() }


    // <<< ⭐️ แก้ไข: ใช้ Format string (%1$d/%2$dg) ⭐️ >>>
    private fun updateMacrosUI() {
        // คิดเปอร์เซ็นต์ (เก็บ raw ไว้ดูว่าเกิน 100% รึยัง)
        val carbsPctRaw   = if (carbsGoal > 0) (carbsG * 100 / carbsGoal) else 0
        val fatPctRaw     = if (fatGoal > 0)   (fatG   * 100 / fatGoal)   else 0
        val proteinPctRaw = if (proteinGoal > 0) (proteinG * 100 / proteinGoal) else 0

        val carbsPct   = carbsPctRaw.coerceIn(0, 100)
        val fatPct     = fatPctRaw.coerceIn(0, 100)
        val proteinPct = proteinPctRaw.coerceIn(0, 100)

        binding.progCarbs.setProgressCompat(carbsPct, true)
        binding.progFat.setProgressCompat(fatPct, true)
        binding.progProtein.setProgressCompat(proteinPct, true)

        // ตั้งค่า label ด้านล่าง
        binding.tvCarbGrams.text = getString(R.string.home_macro_grams, carbsG, carbsGoal)
        binding.tvFatGrams.text = getString(R.string.home_macro_grams, fatG, fatGoal)
        binding.tvProteinGrams.text = getString(R.string.home_macro_grams, proteinG, proteinGoal)

        // เปลี่ยนสีเขียว/แดง ตามว่า "ถึงหรือเกินเป้า" หรือยัง
        val green = ContextCompat.getColor(this, R.color.brandGreen)
        val red   = ContextCompat.getColor(this, R.color.macroOver)

        val carbOver    = carbsG   >= carbsGoal
        val fatOver     = fatG     >= fatGoal
        val proteinOver = proteinG >= proteinGoal

        binding.progCarbs.setIndicatorColor(if (carbOver) red else green)
        binding.progFat.setIndicatorColor(if (fatOver) red else green)
        binding.progProtein.setIndicatorColor(if (proteinOver) red else green)
    }

    // (addCarbs, addFat, addProtein, setMacroGoals - เหมือนเดิม)
    fun addCarbs(g: Int)   { carbsG   = (carbsG + g).coerceAtLeast(0);   updateMacrosUI() }
    fun addFat(g: Int)     { fatG     = (fatG + g).coerceAtLeast(0);     updateMacrosUI() }
    fun addProtein(g: Int) { proteinG = (proteinG + g).coerceAtLeast(0); updateMacrosUI() }
    fun setMacroGoals(carbs: Int, fat: Int, protein: Int) {
        carbsGoal = carbs.coerceAtLeast(1)
        fatGoal = fat.coerceAtLeast(1)
        proteinGoal = protein.coerceAtLeast(1)
        updateMacrosUI()
    }
    // Map meal types (English/Thai) -> canonical keys
    private fun normalizeMealType(raw: String?): String = when (raw?.trim()?.lowercase()) {
        "breakfast", "มื้อเช้า" -> "breakfast"
        "lunch", "มื้อเที่ยง"   -> "lunch"
        "dinner", "มื้อเย็น"    -> "dinner"
        "snack", "ของว่าง"      -> "snack"
        else -> "snack"
    }

    // Set "xx kcal" on row's subtitle TextView
    private fun setRowKcal(root: View, kcal: Int) {
        root.findViewById<TextView>(R.id.tvSubtitle)?.text = "${kcal} kcal"
    }

    // Push totals to UI (Breakfast/Lunch/Dinner/Snacks)
    private fun updateMealKcalSummaries(byMeal: Map<String, Int>) {
        setRowKcal(binding.rowBreakfast.root, byMeal["breakfast"] ?: 0)
        setRowKcal(binding.rowLunch.root,     byMeal["lunch"] ?: 0)
        setRowKcal(binding.rowDinner.root,    byMeal["dinner"] ?: 0)
        setRowKcal(binding.rowSnacks.root,    byMeal["snack"] ?: 0)
    }
    // ดึง kcal ที่ออกกำลังกายทั้งหมดของ "วันนี้" มาใส่ใน tvExerciseCal
    private fun loadTodayExerciseBurn() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val dateKey = currentDateKey()
        val db = Firebase.firestore

        db.collection("users").document(uid)
            .collection("exercises").document(dateKey)
            .collection("history")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener

                var totalBurn = 0.0
                snap?.documents?.forEach { d ->
                    val burned = (d.get("caloriesBurned") as? Number)?.toDouble() ?: 0.0
                    totalBurn += burned
                }

                // อัปเดตตัวแปรกลาง แล้วให้ updateCalUI() เป็นคนเซ็ต TextView
                exerciseCal = totalBurn.roundToInt()
                updateCalUI()
            }
    }

    private fun loadTodayWaterFromSummary() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val dateKey = currentDateKey()
        val db = Firebase.firestore

        db.collection("users").document(uid)
            .collection("dailySummary")
            .document(dateKey)
            .get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val glasses = (doc.getLong("waterGlasses") ?: 0L).toInt()
                    waterCount = glasses.coerceIn(0, maxGlasses)
                    renderWaterRow()   // รีเฟรชรูปแก้ว + label
                }
            }
    }

    private fun renderWaterRow() {
        // Set each glass to full / plus / empty
        for (i in 0 until maxGlasses) {
            val res = when {
                i < waterCount -> R.drawable.glass_full
                i == waterCount && waterCount < maxGlasses -> R.drawable.glass_plus
                else -> R.drawable.glass_empty
            }
            glassViews[i].setImageResource(res)
        }
        // (ย้าย updateWaterLabel() ออกมานอกลูป)
        updateWaterLabel()
    }

    // (onGlassClicked - เหมือนเดิม)
    private fun onGlassClicked(index: Int) {
        when {
            index == waterCount && waterCount < maxGlasses -> {
                waterCount++
                renderWaterRow()
                saveWaterToDailySummary()   // <--- เพิ่มบรรทัดนี้
            }
            index == waterCount - 1 && waterCount > 0 -> {
                waterCount--
                renderWaterRow()
                saveWaterToDailySummary()   // <--- และตรงนี้
            }
            else -> {}
        }
    }


    // <<< ⭐️ แก้ไข: ใช้ Format string ⭐️ >>>
    private fun updateWaterLabel() {
        val liters = waterCount * 0.25
        binding.watertrack.text = getString(R.string.home_water_label_format, liters)
    }

    // (toggleFoodCard - เหมือนเดิม)
    private fun toggleFoodCard() {
        TransitionManager.beginDelayedTransition(binding.cardFood, AutoTransition())
        foodExpanded = !foodExpanded
        binding.foodContent.isVisible = foodExpanded
        binding.ivFoodArrow.animate()
            .rotation(if (foodExpanded) 180f else 0f)
            .setDuration(150)
            .start()
    }

    private fun setFoodRow(root: View, title: String, iconRes: Int, mealType: String) {
        root.findViewById<TextView>(R.id.tvTitle).text = title
        root.findViewById<ImageView>(R.id.ivIcon).setImageResource(iconRes)
        root.findViewById<View>(R.id.btnAdd).setOnClickListener {
            val formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")
            val dateKey = selectedDate.format(formatter)   // 👈 แปลง LocalDate → key

            val i = Intent(this, MealActivity::class.java)
                .putExtra("mealType", mealType)
                .putExtra("dateKey", dateKey)              // ✅ ส่งไปด้วย
            startActivity(i)
        }
    }


    // <<< ⭐️ แก้ไข: Dialog เป็นภาษาไทย ⭐️ >>>
    private fun confirmSignOut() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.home_sign_out_confirm_title))
            .setMessage(getString(R.string.home_sign_out_confirm_message))
            .setNegativeButton(getString(R.string.common_cancel), null)
            .setPositiveButton(getString(R.string.common_sign_out)) { _, _ ->
                FirebaseAuth.getInstance().signOut()
                Toast.makeText(this, getString(R.string.home_toast_signed_out), Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .show()
    }

    // =========================
    // Goals from Firestore
    // =========================

    // <<< ⭐️ แก้ไข: โหลด Username มาแสดง ⭐️ >>>
    private fun loadUserGoalsFromFirestore() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        Firebase.firestore
            .collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                // 1. โหลด TDEE และ EatingGoal (เหมือนเดิม)
                val tdee = doc.getDouble("tdee")
                val eatingGoal = doc.getString("eatingGoal")
                // หลังโหลดค่า user profile แล้วให้สร้าง exercise goal
                val bmi = doc.getDouble("bmi") ?: 22.0
                val tdeeUser = doc.getDouble("tdee") ?: 1600.0
                val weightKg = doc.getDouble("weightKg") ?: 60.0
                val targetKg = doc.getDouble("targetKg") ?: weightKg
                val activityLevel = doc.getString("activityLevel")

                val exerciseGoal = generateWeeklyExerciseGoal(
                    bmi, tdeeUser, weightKg, targetKg, activityLevel
                )

                // บันทึกลง Firestore
                Firebase.firestore.collection("users")
                    .document(uid)
                    .collection("exerciseGoal")
                    .document("weekly")
                    .set(exerciseGoal, SetOptions.merge())

                if (tdee != null && tdee > 0) {
                    applyGoalsFromProfile(tdee, eatingGoal)
                }

                // 2. โหลด Username
                val username = doc.getString("username")
                if (!username.isNullOrEmpty()) {
                    binding.tvGreeting.text = getString(R.string.home_greeting, username)
                } else {
                    binding.tvGreeting.text = getString(R.string.home_greeting_default)
                }
            }

            .addOnFailureListener {
                // (ถ้าโหลดไม่สำเร็จ ก็ใช้ค่า default ใน XML)
            }

    }
    // สร้างเป้าหมายออกกำลังกายจาก BMI / TDEE / น้ำหนัก / ActivityLevel
    private fun generateWeeklyExerciseGoal(
        bmi: Double,
        tdee: Double,
        weightKg: Double,
        targetKg: Double,
        activityLevel: String?
    ): Map<String, Any> {

        // 1) กำหนดจำนวนวันที่ควรออกกำลังตาม Lifestyle
        val sessionDays = when (activityLevel?.lowercase()) {
            "sedentary" -> 3
            "lightly active", "light" -> 4
            "moderately active", "moderate" -> 5
            "very active" -> 6
            else -> 4
        }

        // 2) คำนวณการเผาผลาญ/วัน
        val minBurn = (tdee * 0.10).toInt()
        val recBurn = (tdee * 0.20).toInt()

        // 3) สร้างแผนรายสัปดาห์
        val weeklyBurn = recBurn * sessionDays

        return mapOf(
            "sessionDays" to sessionDays,
            "dailyBurnMin" to minBurn,
            "dailyBurnRecommended" to recBurn,
            "weeklyBurnGoal" to weeklyBurn,
            "bmi" to bmi,
            "weightKg" to weightKg,
            "targetKg" to targetKg
        )
    }


    // (applyGoalsFromProfile - ไม่ต้องแก้)
    private fun applyGoalsFromProfile(tdee: Double, eatingGoal: String?) {
        val macros = computeMacroGoals(tdee, eatingGoal)
        setCalorieGoal(macros.calGoal)
        setMacroGoals(
            carbs  = macros.carbsGoal,
            fat    = macros.fatGoal,
            protein = macros.proteinGoal
        )
    }

    // ==================================
    // Realtime intake (วันนี้เท่านั้น)
    // ==================================
    private fun startIntakeListener() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val dateKey = currentDateKey()

        stopIntakeListener()

        intakeListener = Firebase.firestore
            .collection("users").document(uid)
            .collection("intake").document(dateKey)
            .collection("items")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener

                var sumKcal = 0.0
                var sumCarb = 0.0
                var sumProtein = 0.0
                var sumFat = 0.0

                // THAI ONLY meal keys
                val kcalByMeal = mutableMapOf(
                    "breakfast" to 0.0,
                    "lunch" to 0.0,
                    "dinner" to 0.0,
                    "snack" to 0.0
                )

                snap?.documents?.forEach { d ->
                    val n = d.get("nutrients") as? Map<*, *>
                    val kcal    = (n?.get("kcal") as? Number)?.toDouble() ?: 0.0
                    val carbs   = (n?.get("carbs") as? Number)?.toDouble() ?: 0.0
                    val fat     = (n?.get("fat") as? Number)?.toDouble() ?: 0.0
                    val protein = (n?.get("protein") as? Number)?.toDouble() ?: 0.0

                    sumKcal    += kcal
                    sumCarb    += carbs
                    sumProtein += protein
                    sumFat     += fat

                    val mealKey = normalizeMealType(d.getString("mealType"))
                    kcalByMeal[mealKey] = (kcalByMeal[mealKey] ?: 0.0) + kcal
                }

                foodCal  = sumKcal.roundToInt()
                carbsG   = sumCarb.roundToInt()
                proteinG = sumProtein.roundToInt()
                fatG     = sumFat.roundToInt()
                updateCalUI()
                updateMacrosUI()

                // convert Double → Int
                val intKcal = kcalByMeal.mapValues { it.value.roundToInt() }
                updateMealKcalSummaries(intKcal)

                saveDailySummaryToday(
                    dateKey = dateKey,
                    totalKcal = sumKcal,
                    totalCarb = sumCarb,
                    totalProtein = sumProtein,
                    totalFat = sumFat
                )
            }
    }



    // (saveDailySummaryToday - ไม่ต้องแก้)
    private fun saveDailySummaryToday(
        dateKey: String,
        totalKcal: Double,
        totalCarb: Double,
        totalProtein: Double,
        totalFat: Double
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = Firebase.firestore

        // 1) ดึงแคลเผาจาก exercises ของวันเดียวกัน
        db.collection("users").document(uid)
            .collection("exercises").document(dateKey)
            .collection("history")
            .get()
            .addOnSuccessListener { exSnap ->
                var totalBurn = 0.0
                exSnap.documents.forEach { d ->
                    val burn = (d.get("caloriesBurned") as? Number)?.toDouble() ?: 0.0
                    totalBurn += burn
                }

                // 2) ดึง goalKcal จากโปรไฟล์ (ใช้ tdee ที่คุณเก็บไว้)
                db.collection("users").document(uid)
                    .get()
                    .addOnSuccessListener { profile ->
                        val goalKcal = (profile.getDouble("tdee") ?: calMax.toDouble())

                        val summary = hashMapOf(
                            "dateKey" to dateKey,
                            "goalKcal" to goalKcal,
                            "totalIntakeKcal" to totalKcal,
                            "totalBurnKcal" to totalBurn,
                            "totalCarbs" to totalCarb,
                            "totalProtein" to totalProtein,
                            "totalFat" to totalFat,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )

                        db.collection("users").document(uid)
                            .collection("dailySummary")
                            .document(dateKey)
                            .set(summary, SetOptions.merge())
                            .addOnSuccessListener {
                                // ✅ สรุปของวันนั้นบันทึกสำเร็จแล้ว → คำนวณ streak ใหม่ทันที
                                loadStreakToUI()
                            }
                            .addOnFailureListener {
                                // ถ้าอยาก log ดู error ก็ใส่เพิ่มได้
                                Log.w("HomeActivity", "saveDailySummary failed", it)
                            }
                    }
            }
    }


    private fun saveWaterToDailySummary() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val dateKey = currentDateKey()
        val db = Firebase.firestore

        val liters = waterCount * 0.25   // แก้วละ 0.25 L

        val data = hashMapOf(
            "waterGlasses" to waterCount,
            "waterLiters" to liters
        )

        db.collection("users").document(uid)
            .collection("dailySummary")
            .document(dateKey)
            .set(data, SetOptions.merge())   // merge เพื่อไม่ทับ field อื่น
    }

    // รวมแคลออกกำลังกายของทั้งสัปดาห์ (อาทิตย์–เสาร์) จาก collection exercises
    // รวมแคลออกกำลังกายของทั้งสัปดาห์ (อาทิตย์–เสาร์) จาก collection exercises
    private fun fetchWeeklyExerciseBurn(
        uid: String,
        baseDate: LocalDate,          // <- เพิ่มพารามิเตอร์วันที่ฐาน
        onResult: (Int) -> Unit
    ) {
        val db = Firebase.firestore

        // ใช้ baseDate แทน today
        val startOfWeek = baseDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

        // list dateKey ของ 7 วันใน "อาทิตย์ของ baseDate"
        val dateKeys = (0..6).map { offset ->
            val d = startOfWeek.plusDays(offset.toLong())
            String.format("%02d-%02d-%04d", d.dayOfMonth, d.monthValue, d.year)
        }

        var totalBurn = 0.0
        var remaining = dateKeys.size

        if (remaining == 0) {
            onResult(0)
            return
        }

        dateKeys.forEach { dateKey ->
            db.collection("users").document(uid)
                .collection("exercises").document(dateKey)
                .collection("history")
                .get()
                .addOnSuccessListener { snap ->
                    snap?.documents?.forEach { d ->
                        val burn = (d.get("caloriesBurned") as? Number)?.toDouble() ?: 0.0
                        totalBurn += burn
                    }
                }
                .addOnCompleteListener {
                    remaining--
                    if (remaining == 0) {
                        onResult(totalBurn.roundToInt())
                    }
                }
        }
    }

    // ===============================
    // STREAK (🔥) จาก dailySummary
    // ===============================

    // เช็คว่าวันนั้นทำเกจเต็มไหม จาก document dailySummary
    private fun isDaySuccess(doc: com.google.firebase.firestore.DocumentSnapshot): Boolean {
        val goal = doc.getDouble("goalKcal") ?: return false
        val intake = doc.getDouble("totalIntakeKcal") ?: 0.0
        val burn = doc.getDouble("totalBurnKcal") ?: 0.0

        val remaining = goal - intake + burn
        // ถ้า remaining <= 0 แปลว่า "เกจเต็มแล้ว"
        return remaining <= 0.0
    }

    // คำนวณ streak นับจาก today ลงไปเรื่อย ๆ (consecutive success days)
    private fun calculateStreak(
        uid: String,
        startDate: LocalDate,
        onResult: (Int) -> Unit
    ) {
        val db = Firebase.firestore
        var streak = 0

        fun checkDay(date: LocalDate) {
            // กัน loop ยาวเกินไป สมมติไม่เกิน 365 วันพอ
            if (ChronoUnit.DAYS.between(date, startDate) > 365) {
                onResult(streak)
                return
            }

            val dateKey = dateKeyFor(date)

            db.collection("users").document(uid)
                .collection("dailySummary")
                .document(dateKey)
                .get()
                .addOnSuccessListener { doc ->
                    if (!doc.exists()) {
                        // ไม่มีข้อมูลวันนั้น = สาย = หยุดนับ
                        onResult(streak)
                        return@addOnSuccessListener
                    }

                    val success = isDaySuccess(doc)
                    if (success) {
                        streak++
                        // ไปเช็ควันก่อนหน้า
                        val prev = date.minusDays(1)
                        checkDay(prev)
                    } else {
                        // มีข้อมูลแต่ไม่สำเร็จ = จบ streak
                        onResult(streak)
                    }
                }
                .addOnFailureListener {
                    // error อะไรก็แล้วแต่ คืนค่าที่นับได้ตอนนี้ไปก่อน
                    onResult(streak)
                }
        }

        checkDay(startDate)
    }

    // โหลด streak แล้วอัปเดตที่ tvStreak
    private fun loadStreakToUI() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        // ใช้ LocalDate.now() เสมอ จะไม่ผูกกับ selectedDate
        val today = LocalDate.now()

        calculateStreak(uid, today) { streakCount ->
            binding.tvStreak.text = streakCount.toString()
        }
    }

    // (todayKey - ไม่ต้องแก้)
    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        val d = String.format("%02d", cal.get(java.util.Calendar.DAY_OF_MONTH))
        val m = String.format("%02d", cal.get(java.util.Calendar.MONTH) + 1)
        val y = cal.get(java.util.Calendar.YEAR)
        return "$d-$m-$y"
    }
}