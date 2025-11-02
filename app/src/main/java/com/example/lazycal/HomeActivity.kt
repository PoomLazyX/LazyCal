package com.example.lazycal

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.example.lazycal.databinding.PageHomeBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.google.firebase.Firebase
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import kotlin.math.roundToInt
// ------------------------------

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

    // ---- NEW: ratios (ปรับได้) ----
    private val CARB_RATIO    = 0.50
    private val PROTEIN_RATIO = 0.20
    private val FAT_RATIO     = 0.30
    // ---- NEW: Firestore listener ----
    private var intakeListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = PageHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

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
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_profile -> { Toast.makeText(this, "Profile", Toast.LENGTH_SHORT).show(); true }
                    R.id.action_settings -> { Toast.makeText(this, "Settings", Toast.LENGTH_SHORT).show(); true }
                    R.id.action_sign_out -> { confirmSignOut(); true }
                    else -> false
                }
            }
            popup.show()
        }

        // map ids (0..6)
        dayCells = listOf(binding.dayCell0, binding.dayCell1, binding.dayCell2,
            binding.dayCell3, binding.dayCell4, binding.dayCell5, binding.dayCell6)
        tvDows   = listOf(binding.tvDow0, binding.tvDow1, binding.tvDow2,
            binding.tvDow3, binding.tvDow4, binding.tvDow5, binding.tvDow6)
        tvDates  = listOf(binding.tvDate0, binding.tvDate1, binding.tvDate2,
            binding.tvDate3, binding.tvDate4, binding.tvDate5, binding.tvDate6)

        setupWeekRow()
        glassViews = listOf(
            binding.glass0, binding.glass1, binding.glass2, binding.glass3,
            binding.glass4, binding.glass5, binding.glass6, binding.glass7
        )
        calMax = 2300
        foodCal = 0
        exerciseCal = 0
        updateCalUI()
        updateMacrosUI()
        renderWaterRow()

        binding.cardCalculator.setOnClickListener {
            startActivity(Intent(this, CalculatorActivity::class.java))
        }
        binding.cardFoodRec.setOnClickListener {
            Toast.makeText(this, "Open Food Recommendations", Toast.LENGTH_SHORT).show()
        }
        glassViews.forEachIndexed { index, iv ->
            iv.setOnClickListener { onGlassClicked(index) }
        }

        // ----- Expand/Collapse Food today -----
        val foodHeader  = findViewById<View>(R.id.foodHeader)
        val foodContent = findViewById<View>(R.id.foodContent)
        val ivFoodArrow = findViewById<ImageView>(R.id.ivFoodArrow)
        foodHeader.setOnClickListener {
            val show = foodContent.visibility != View.VISIBLE
            foodContent.visibility = if (show) View.VISIBLE else View.GONE
            ivFoodArrow.setImageResource(
                if (show) R.drawable.ic_expand_more else R.drawable.ic_expand_more
            )
        }

        // ----- ตั้งค่าแถวอาหาร 4 มื้อ -----
        setFoodRow(findViewById(R.id.rowBreakfast), "Breakfast", R.drawable.ic_breakfast, "breakfast")
        setFoodRow(findViewById(R.id.rowLunch),     "Lunch",     R.drawable.ic_lunch,     "lunch")
        setFoodRow(findViewById(R.id.rowDinner),    "Dinner",    R.drawable.ic_dinner,    "dinner")
        setFoodRow(findViewById(R.id.rowSnacks),    "Snacks",    R.drawable.ic_snack,     "snack")

        // ---- NEW: โหลดเป้าหมายจาก Firestore (tdee/bmr) ----
        loadUserGoalsFromFirestore()
    }

    // ---- NEW: start/stop realtime listener ----
    override fun onStart() {
        super.onStart()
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

    private fun setupWeekRow() {
        val today = LocalDate.now()
        val startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val dowLabels = arrayOf("S","M","T","W","Th","F","Sa")
        for (i in 0..6) {
            val date = startOfWeek.plusDays(i.toLong())
            tvDows[i].text  = dowLabels[i]
            tvDates[i].text = date.dayOfMonth.toString()
            tvDows[i].setTextColor(getColor(R.color.textSecondary))
            tvDates[i].setTextColor(getColor(R.color.textSecondary))
            dayCells[i].background = null
        }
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

    private fun updateCalUI() {
        binding.calGauge.setMax(calMax)
        binding.calGauge.setValue(remainingCalories())
        binding.tvFoodCal.text = foodCal.toString()
        binding.tvExerciseCal.text = exerciseCal.toString()
    }

    // you can call these from your buttons / log screens
    fun addFood(kcal: Int) {
        foodCal = (foodCal + kcal).coerceAtLeast(0)
        updateCalUI()
    }
    fun addExercise(kcal: Int) {
        exerciseCal = (exerciseCal + kcal).coerceAtLeast(0)
        updateCalUI()
    }
    fun setCalorieGoal(newMax: Int) {
        calMax = newMax.coerceAtLeast(1)
        updateCalUI()
    }

    private fun updateMacrosUI() {
        val carbsPct   = if (carbsGoal > 0) (carbsG * 100 / carbsGoal).coerceIn(0, 100) else 0
        val fatPct     = if (fatGoal > 0)   (fatG   * 100 / fatGoal).coerceIn(0, 100) else 0
        val proteinPct = if (proteinGoal > 0) (proteinG * 100 / proteinGoal).coerceIn(0, 100) else 0

        binding.progCarbs.setProgressCompat(carbsPct, true)
        binding.progFat.setProgressCompat(fatPct, true)
        binding.progProtein.setProgressCompat(proteinPct, true)

        binding.tvCarbGrams.text = "${carbsG}/${carbsGoal}g"
        binding.tvFatGrams.text = "${fatG}/${fatGoal}g"
        binding.tvProteinGrams.text = "${proteinG}/${proteinGoal}g"
    }

    // Call these when adding food entries:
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
        for (i in 0 until maxGlasses) {
            val res = when {
                i < waterCount -> R.drawable.glass_full
                i == waterCount && waterCount < maxGlasses -> R.drawable.glass_plus
                else -> R.drawable.glass_empty
            }
            glassViews[i].setImageResource(res)
            updateWaterLabel()
        }
    }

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
            else -> { }
        }
    }

    private fun updateWaterLabel() {
        val liters = waterCount * 0.25
        binding.watertrack.text = String.format("Water %.2f L (0.25 L each)", liters)
    }

    private fun toggleFoodCard() {
        TransitionManager.beginDelayedTransition(binding.cardFood, AutoTransition())
        foodExpanded = !foodExpanded
        binding.foodContent.isVisible = foodExpanded
        binding.ivFoodArrow.animate().rotation(if (foodExpanded) 180f else 0f).setDuration(150).start()
    }

    private fun setFoodRow(root: View, title: String, iconRes: Int, mealType: String) {
        root.findViewById<TextView>(R.id.tvTitle).text = title
        root.findViewById<ImageView>(R.id.ivIcon).setImageResource(iconRes)
        root.findViewById<View>(R.id.btnAdd).setOnClickListener {
            val i = Intent(this, MealActivity::class.java)
                .putExtra("mealType", mealType)
            startActivity(i)
        }
    }

    private fun confirmSignOut() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Sign out?")
            .setMessage("You’ll need to log in again next time.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Sign out") { _, _ ->
                FirebaseAuth.getInstance().signOut()
                Toast.makeText(this, "Signed out", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
            .show()
    }

    // =========================
    // NEW: Goals from Firestore
    // =========================
    private fun loadUserGoalsFromFirestore() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        Firebase.firestore.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val tdee = doc.getDouble("tdee")
                // val bmr  = doc.getDouble("bmr") // เผื่อใช้ต่อยอด
                if (tdee != null && tdee > 0) {
                    applyGoalsFromTdee(tdee)
                }
            }
            .addOnFailureListener {
                // เงียบไว้เพื่อ UX ที่เนียน หรือจะแจ้งเตือนเบาๆ ก็ได้
            }
    }

    private fun applyGoalsFromTdee(tdee: Double) {
        val goalCal = tdee.roundToInt()
        setCalorieGoal(goalCal)   // อัปเดต calMax + UI

        val carbG    = ((tdee * CARB_RATIO) / 4.0).roundToInt()
        val proteinG = ((tdee * PROTEIN_RATIO) / 4.0).roundToInt()
        val fatG     = ((tdee * FAT_RATIO) / 9.0).roundToInt()
        setMacroGoals(carbG, fatG, proteinG) // updateMacrosUI() ถูกเรียกในนี้แล้ว
    }

    // ==================================
    // NEW: Realtime intake (วันนี้เท่านั้น)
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
            }
    }

    // ---- NEW: ให้ตรงรูปแบบ dd-MM-yyyy ----
    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        val d = String.format("%02d", cal.get(java.util.Calendar.DAY_OF_MONTH))
        val m = String.format("%02d", cal.get(java.util.Calendar.MONTH) + 1)
        val y = cal.get(java.util.Calendar.YEAR)
        return "$d-$m-$y"
    }
}
