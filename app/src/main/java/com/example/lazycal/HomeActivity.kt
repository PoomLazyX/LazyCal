package com.example.lazycal

import android.content.Intent
import android.os.Bundle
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
            startActivity(Intent(this, ExerciseActivity::class.java))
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
        startIntakeListener()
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
    private fun setupWeekRow() {
        val today = LocalDate.now()
        val startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        // (ดึง Array วันภาษาไทยจาก strings.xml)
        val dowLabels = arrayOf(
            getString(R.string.dow_sun), getString(R.string.dow_mon), getString(R.string.dow_tue),
            getString(R.string.dow_wed), getString(R.string.dow_thu), getString(R.string.dow_fri),
            getString(R.string.dow_sat)
        )

        for (i in 0..6) {
            val date = startOfWeek.plusDays(i.toLong())
            tvDows[i].text  = dowLabels[i] // (ใช้ภาษาไทย)
            tvDates[i].text = date.dayOfMonth.toString()

            // default style
            tvDows[i].setTextColor(getColor(R.color.textSecondary))
            tvDates[i].setTextColor(getColor(R.color.textSecondary))
            dayCells[i].background = null
        }

        // highlight TODAY
        val idxToday = ChronoUnit.DAYS.between(startOfWeek, today).toInt()
        if (idxToday in 0..6) {
            dayCells[idxToday].background = getDrawable(R.drawable.bg_today_chip)
            tvDows[idxToday].setTextColor(getColor(android.R.color.white))
            tvDates[idxToday].setTextColor(getColor(android.R.color.white))
        }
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

        // (อัปเดตการ์ด Food Today ด้วย)
        binding.tvFoodKcal.text = getString(R.string.home_kcal_format, foodCal)
    }

    // (addFood, addExercise, setCalorieGoal - เหมือนเดิม)
    fun addFood(kcal: Int) { foodCal = (foodCal + kcal).coerceAtLeast(0); updateCalUI() }
    fun addExercise(kcal: Int) { exerciseCal = (exerciseCal + kcal).coerceAtLeast(0); updateCalUI() }
    fun setCalorieGoal(newMax: Int) { calMax = newMax.coerceAtLeast(1); updateCalUI() }


    // <<< ⭐️ แก้ไข: ใช้ Format string (%1$d/%2$dg) ⭐️ >>>
    private fun updateMacrosUI() {
        val carbsPct   = if (carbsGoal > 0) (carbsG * 100 / carbsGoal).coerceIn(0, 100) else 0
        val fatPct     = if (fatGoal > 0)   (fatG   * 100 / fatGoal).coerceIn(0, 100) else 0
        val proteinPct = if (proteinGoal > 0) (proteinG * 100 / proteinGoal).coerceIn(0, 100) else 0

        binding.progCarbs.setProgressCompat(carbsPct, true)
        binding.progFat.setProgressCompat(fatPct, true)
        binding.progProtein.setProgressCompat(proteinPct, true)

        binding.tvCarbGrams.text = getString(R.string.home_macro_grams, carbsG, carbsGoal)
        binding.tvFatGrams.text = getString(R.string.home_macro_grams, fatG, fatGoal)
        binding.tvProteinGrams.text = getString(R.string.home_macro_grams, proteinG, proteinGoal)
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
            }
            index == waterCount - 1 && waterCount > 0 -> {
                waterCount--
                renderWaterRow()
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
            val i = Intent(this, MealActivity::class.java)
                .putExtra("mealType", mealType) // (mealType "ห้ามแปล")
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
        val dateKey = todayKey() // ให้ตรงกับ MealFragment (dd-MM-yyyy)

        stopIntakeListener() // กันซ้ำ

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

                snap?.documents?.forEach { d ->
                    val n = d.get("nutrients") as? Map<*, *>
                    val kcal    = (n?.get("kcal") as? Number)?.toDouble() ?: 0.0
                    val protein = (n?.get("protein") as? Number)?.toDouble() ?: 0.0
                    val carbs   = (n?.get("carbs") as? Number)?.toDouble() ?: 0.0
                    val fat     = (n?.get("fat") as? Number)?.toDouble() ?: 0.0

                    sumKcal    += kcal
                    sumProtein += protein
                    sumCarb    += carbs
                    sumFat     += fat
                }

                foodCal  = sumKcal.roundToInt()
                carbsG   = sumCarb.roundToInt()
                proteinG = sumProtein.roundToInt()
                fatG     = sumFat.roundToInt()

                updateCalUI()
                updateMacrosUI()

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
            .collection("items")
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
                    }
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