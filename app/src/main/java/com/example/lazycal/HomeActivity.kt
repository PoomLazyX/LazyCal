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

class HomeActivity : AppCompatActivity() {
    private lateinit var dayCells: List<View>
    private lateinit var tvDows:  List<TextView>
    private lateinit var tvDates: List<TextView>
    private var calMax = 2300
    private var foodCal = 0       // calories consumed today
    private var exerciseCal = 0
    // Macro goals (g) — adjust anytime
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = PageHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnOverflow.setOnClickListener { v ->
            val themedCtx = ContextThemeWrapper(this, R.style.ThemeOverlay_LazyCal_PopupMenu)
            val popup = PopupMenu(themedCtx, v)
            popup.menuInflater.inflate(R.menu.home_menu, popup.menu)

            popup.setForceShowIcon(true)

            val tint = ContextCompat.getColor(this, R.color.textPrimary) // black or dark gray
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

        setupWeekRow()   // ⬅ fill labels + numbers + highlight today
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
            startActivity(Intent(this, CalculatorActivity::class.java));
        }

        binding.cardFoodRec.setOnClickListener {
            // TODO: navigate to your Food Recommendations page
            startActivity(Intent(this, page_foodrecommend::class.java));
        }
        glassViews.forEachIndexed { index, iv ->
            iv.setOnClickListener { onGlassClicked(index) }
        }

        binding.cardExercise.setOnClickListener {
            // TODO: navigate to your Exercise page
            startActivity(Intent(this, ExerciseActivity::class.java));
        }

        // Header row toggles expand/collapse
        val toggle = View.OnClickListener { toggleFoodCard() }
        binding.foodHeader.setOnClickListener(toggle)
        binding.ivFoodArrow.setOnClickListener(toggle)

        // Set rows
        setFoodRow(root = binding.rowBreakfast.root, title = "Breakfast", iconRes = R.drawable.ic_breakfast)
        setFoodRow(root = binding.rowLunch.root,     title = "Lunch",     iconRes = R.drawable.ic_lunch)
        setFoodRow(root = binding.rowDinner.root,    title = "Dinner",    iconRes = R.drawable.ic_dinner)
        setFoodRow(root = binding.rowSnacks.root,    title = "Snacks",    iconRes = R.drawable.ic_snack)
    }
    private fun setupWeekRow() {
        val today = LocalDate.now()  // device timezone
        // Force Sunday as first day (matches your mock). If you want locale-first-day, ask me.
        val startOfWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

        // Static DOW labels like your UI
        val dowLabels = arrayOf("S","M","T","W","Th","F","Sa")

        for (i in 0..6) {
            val date = startOfWeek.plusDays(i.toLong())
            tvDows[i].text  = dowLabels[i]
            tvDates[i].text = date.dayOfMonth.toString()

            // default style
            tvDows[i].setTextColor(getColor(R.color.textSecondary))
            tvDates[i].setTextColor(getColor(R.color.textSecondary))
            dayCells[i].background = null
        }

        // highlight TODAY
        val idxToday = ChronoUnit.DAYS.between(startOfWeek, today).toInt()  // 0..6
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
        // guard against divide-by-zero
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
        // Set each glass to full / plus / empty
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
            // tap on the "+" glass -> fill it
            index == waterCount && waterCount < maxGlasses -> {
                waterCount++
                renderWaterRow()
            }
            // tap on the latest full glass -> unfill it
            index == waterCount - 1 && waterCount > 0 -> {
                waterCount--
                renderWaterRow()
            }
            // else ignore (or jump to that count if you want)
            else -> {
            }
        }
    }
    private fun updateWaterLabel() {
        val liters = waterCount * 0.25
        binding.watertrack.text = String.format("Water %.2f L (0.25 L each)", liters)
    }
    private fun toggleFoodCard() {
        // Animate size change
        TransitionManager.beginDelayedTransition(binding.cardFood, AutoTransition())
        foodExpanded = !foodExpanded
        binding.foodContent.isVisible = foodExpanded
        binding.ivFoodArrow.animate().rotation(if (foodExpanded) 180f else 0f).setDuration(150).start()
    }

    private fun setFoodRow(root: View, title: String, iconRes: Int) {
        root.findViewById<TextView>(R.id.tvTitle).text = title
        root.findViewById<ImageView>(R.id.ivIcon).setImageResource(iconRes)
        root.findViewById<View>(R.id.btnAdd).setOnClickListener {
            // TODO: open your Add-Food screen or bottom sheet
        }
    }
    private fun confirmSignOut() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Sign out?")
            .setMessage("You’ll need to log in again next time.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Sign out") { _, _ ->
                // TODO: clear auth/session, e.g. FirebaseAuth.getInstance().signOut()
                Toast.makeText(this, "Signed out", Toast.LENGTH_SHORT).show()
                // TODO: go to LoginActivity and finish()
            }
            .show()
    }


}