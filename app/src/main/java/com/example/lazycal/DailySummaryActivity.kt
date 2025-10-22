package com.example.lazycal

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.*

class DailySummaryFragment : Fragment(R.layout.fragment_daily_summary) {

    private var tvCalories: TextView? = null
    private var tvCarbs: TextView? = null
    private var tvFat: TextView? = null
    private var tvProtein: TextView? = null

    private val PCT_CARBS = 0.50
    private val PCT_FAT = 0.30
    private val PCT_PROTEIN = 0.20

    private var goalCal: Int = 0
    private var targetCarbG = 0
    private var targetFatG = 0
    private var targetProteinG = 0

    private var itemsListener: ListenerRegistration? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tvCalories = view.findViewById(R.id.tvCalories)
        tvCarbs = view.findViewById(R.id.tvCarbs)
        tvFat = view.findViewById(R.id.tvFat)
        tvProtein = view.findViewById(R.id.tvProtein)

        loadTargetsThenListenToday()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        itemsListener?.remove()
        itemsListener = null
    }

    private fun loadTargetsThenListenToday() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        Firebase.firestore.collection("users").document(uid).get()
            .addOnSuccessListener { snap ->
                val tdee = (snap.get("tdee") as? Number)?.toDouble() ?: 0.0
                if (tdee <= 0) return@addOnSuccessListener

                goalCal = tdee.toInt()
                targetCarbG = (tdee * PCT_CARBS / 4.0).toInt()
                targetFatG = (tdee * PCT_FAT / 9.0).toInt()
                targetProteinG = (tdee * PCT_PROTEIN / 4.0).toInt()

                // set ค่าเริ่มต้น (ยังไม่กิน)
                tvCalories?.text = "0 / $goalCal Cal"
                tvCarbs?.text = "0/${targetCarbG}g"
                tvFat?.text = "0/${targetFatG}g"
                tvProtein?.text = "0/${targetProteinG}g"

                listenTodayTotals(uid) // ← เริ่มฟังรายการวันนี้
            }
    }

    private fun listenTodayTotals(uid: String) {
        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val ref = Firebase.firestore
            .collection("users").document(uid)
            .collection("intake").document(today)
            .collection("items")

        itemsListener?.remove()
        itemsListener = ref.addSnapshotListener { qs, e ->
            if (e != null || qs == null) return@addSnapshotListener

            var kcal = 0.0
            var carbs = 0.0
            var fat = 0.0
            var protein = 0.0

            for (d in qs.documents) {
                val n = d.get("nutrients") as? Map<*, *> ?: continue
                kcal += (n["kcal"] as? Number)?.toDouble() ?: 0.0
                carbs += (n["carbs"] as? Number)?.toDouble() ?: 0.0
                fat += (n["fat"] as? Number)?.toDouble() ?: 0.0
                protein += (n["protein"] as? Number)?.toDouble() ?: 0.0
            }

            tvCalories?.text = "${kcal.toInt()} / $goalCal Cal"
            tvCarbs?.text    = "${carbs.toInt()}/${targetCarbG}g"
            tvFat?.text      = "${fat.toInt()}/${targetFatG}g"
            tvProtein?.text  = "${protein.toInt()}/${targetProteinG}g"
        }
    }
}
