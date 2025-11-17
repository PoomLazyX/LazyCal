package com.example.lazycal

import android.content.Context
import android.os.Bundle
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import coil.load
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.*

// ------- Data models (ยกมาจากของเก่า) -------
data class Nutrients(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0
)

data class Food(
    val name: String = "",
    val name_en: String? = null,
    val per100g: Nutrients = Nutrients(),
    val portions: Map<String, Long> = emptyMap(),
    val keywords: List<String>? = null,
    val imageUrl: String? = null
)

data class MealLog(
    val name: String = "",
    val portionKey: String = "",
    val qty: Int = 1,
    val grams: Int = 0,
    val nutrients: Nutrients = Nutrients(),
    val mealType: String = "breakfast",
    val imageUrl: String? = null,   // 👈 เพิ่มบรรทัดนี้
    val ts: com.google.firebase.Timestamp = com.google.firebase.Timestamp.now(),
    val dateKey: String = ""
)


data class MealSummary(
    var kcal: Double = 0.0,
    var protein: Double = 0.0,
    var carbs: Double = 0.0,
    var fat: Double = 0.0
)

// ------- Main Fragment -------
class MealFragment : Fragment(R.layout.fragment_meal) {

    private val mealType by lazy { arguments?.getString("mealType") ?: "breakfast" }
    private val dateKey by lazy {                      // 👈 เพิ่มตัวนี้
        arguments?.getString("dateKey") ?: todayKey()
    }
    // views
    private lateinit var etFoodName: EditText
    private lateinit var btnSearch: ImageButton
    private lateinit var listMeals: LinearLayout

    companion object {
        fun newInstance(mealType: String, dateKey: String) = MealFragment().apply {
            arguments = bundleOf(
                "mealType" to mealType,
                "dateKey" to dateKey           // 👈 ส่งไปพร้อมกัน
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // set title ตาม mealType (ใช้ตัวแปรชั้นบน ไม่ประกาศซ้ำ)
        val tvTitle = view.findViewById<TextView>(R.id.tvMealTitle)
        tvTitle.text = when (mealType.lowercase()) {
            "breakfast" -> "มื้อเช้า"
            "lunch"     -> "มื้อเที่ยง"
            "dinner"    -> "มื้อบ่าย"
            "snack"     -> "อาหารว่าง"
            else        -> "Meal"
        }

// ตั้งค่าไอคอนมื้ออาหาร (ต้องมี ImageView id=ivMealIcon ใน XML header)
        val ivMealIcon = view.findViewById<ImageView>(R.id.ivMealIcon)
        when (mealType.lowercase()) {
            "breakfast" -> ivMealIcon.setImageResource(R.drawable.ic_weather)
            "lunch"     -> ivMealIcon.setImageResource(R.drawable.ic_lunch_weather)
            "dinner"    -> ivMealIcon.setImageResource(R.drawable.ic_dinenr_weather)
            "snack"     -> ivMealIcon.setImageResource(R.drawable.ic_snack_1)
        }


        val btnBack = view.findViewById<ImageView>(R.id.btnBack)
        btnBack.setOnClickListener { requireActivity().onBackPressedDispatcher.onBackPressed() }

        etFoodName = view.findViewById(R.id.etFoodName)
        btnSearch  = view.findViewById(R.id.btnSearch)
        listMeals  = view.findViewById(R.id.listMeals)

        btnSearch.setOnClickListener {
            val q = etFoodName.text.toString().trim()
            if (q.isNotEmpty()) {
                searchAndAddCard(q)
                hideKeyboard(etFoodName)
            }
        }
        etFoodName.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                val q = v.text.toString().trim()
                if (q.isNotEmpty()) {
                    searchAndAddCard(q)
                    hideKeyboard(v)
                }
                true
            } else false
        }
        loadExistingMealsForThisMeal()
    }

    private fun attachDeleteHandler(card: View, dateKey: String, docId: String) {
        val btnDelete = card.findViewById<ImageButton>(R.id.btnDelete)
        btnDelete.visibility = View.VISIBLE   // โชว์ปุ่ม X เฉพาะรายการที่บันทึกแล้ว

        btnDelete.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("ลบรายการนี้?")
                .setMessage("ต้องการลบ \"${card.findViewById<TextView>(R.id.tvFoodName).text}\" ออกจากมื้อนี้หรือไม่")
                .setNegativeButton("ยกเลิก", null)
                .setPositiveButton("ลบ") { _, _ ->
                    deleteMealFromFirestore(dateKey, docId) { success ->
                        if (success) {
                            listMeals.removeView(card)
                            Toast.makeText(requireContext(), "ลบแล้ว", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(requireContext(), "ลบไม่สำเร็จ", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .show()
        }
    }


    private fun deleteMealFromFirestore(dateKey: String, docId: String, done: (Boolean) -> Unit) {
        val uid = Firebase.auth.currentUser?.uid ?: return done(false)
        Firebase.firestore.collection("users").document(uid)
            .collection("intake").document(dateKey)
            .collection("items").document(docId)
            .delete()
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }


    // ---------- Firestore search ----------
    private fun searchAndAddCard(query: String) {
        val db = Firebase.firestore
        val q = query.lowercase()

        db.collection("foods")
            .whereArrayContains("keywords", q)
            .limit(1)
            .get()
            .addOnSuccessListener { res ->
                val food = res.documents.firstOrNull()?.toObject(Food::class.java)
                if (food == null) {
                    Toast.makeText(requireContext(), "ไม่พบ \"$query\"", Toast.LENGTH_SHORT).show()
                } else {
                    addEditableCard(food)
                    etFoodName.setText("")
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "ค้นหาล้มเหลว: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
    private fun loadExistingMealsForThisMeal() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        val db = Firebase.firestore

        // ล้าง list ก่อน กันซ้อน
        listMeals.removeAllViews()

        db.collection("users").document(uid)
            .collection("intake").document(dateKey)
            .collection("items")
            .whereEqualTo("mealType", mealType)
            .get()
            .addOnSuccessListener { snap ->
                for (doc in snap.documents) {
                    val log = doc.toObject(MealLog::class.java) ?: continue
                    addLockedCardFromLog(log, doc.id)
                }
            }
    }


    // ---------- Add card ----------
    private fun addEditableCard(food: Food) {
        val card = layoutInflater.inflate(R.layout.item_meal_card, listMeals, false)

        val ivIcon   = card.findViewById<ShapeableImageView>(R.id.ivFoodIcon)
        val tvName    = card.findViewById<TextView>(R.id.tvFoodName)
        val tvCal     = card.findViewById<TextView>(R.id.tvCal)
        val tvProtein = card.findViewById<TextView>(R.id.tvProtein)
        val tvCarb    = card.findViewById<TextView>(R.id.tvCarb)
        val tvFat     = card.findViewById<TextView>(R.id.tvFat)
        val tvPortion = card.findViewById<TextView>(R.id.tvPortion)
        val btnMinus  = card.findViewById<ImageButton>(R.id.btnMinus)
        val btnPlus   = card.findViewById<ImageButton>(R.id.btnPlus)
        val btnCancel = card.findViewById<Button>(R.id.btnCancel)
        val btnConfirm= card.findViewById<Button>(R.id.btnConfirm)
        val btnDelete = card.findViewById<ImageButton>(R.id.btnDelete)
        btnDelete.visibility = View.GONE

        // ชื่อ + รูป
        tvName.text = food.name.ifBlank { food.name_en ?: "" }
        if (!food.imageUrl.isNullOrBlank()) {
            ivIcon.load(food.imageUrl) {
                crossfade(true)
            }
        }

        // state
        var qty = 1
        // ใช้ key แรกใน portions เป็นค่า default
        val portionKeyDefault = food.portions.keys.firstOrNull() ?: "100g"
        var portionKey = portionKeyDefault
        fun refresh() {
            val n = calcForPortion(food, portionKey, qty)
            tvCal.text     = "${n.kcal.toInt()}"
            tvProtein.text = String.format("%.1f", n.protein)
            tvCarb.text    = String.format("%.1f", n.carbs)
            tvFat.text     = String.format("%.1f", n.fat)
            //  แก้ตรงนี้: ใช้ชื่อ portionKey จริง
            tvPortion.text =                                                                "$qty $portionKey"
        }
        refresh()

        btnMinus.setOnClickListener { if (qty > 1) { qty--; refresh() } }
        btnPlus.setOnClickListener  { qty++; refresh() }

        btnCancel.setOnClickListener { listMeals.removeView(card) }

        btnConfirm.setOnClickListener {
            val n = calcForPortion(food, portionKey, qty)
            val grams = gramsFor(food, portionKey, qty)
            val log = MealLog(
                name = tvName.text.toString(),
                portionKey = portionKey,
                qty = qty,
                grams = grams,
                nutrients = n,
                mealType = mealType,
                imageUrl = food.imageUrl,
                dateKey = dateKey              // ✅ ใช้วันที่ถูกเลือกจากหน้า Home
            )



            saveMealToFirestore(
                log,
                onOk = { docId ->
                    lockCard(card)
                    attachDeleteHandler(card, dateKey, docId)  // 👈 ผูกลบให้การ์ดนี้
                    Toast.makeText(requireContext(), "บันทึกแล้ว", Toast.LENGTH_SHORT).show()
                },
                onErr = {
                    Toast.makeText(requireContext(), "บันทึกล้มเหลว: ${it.message}", Toast.LENGTH_LONG).show()
                }
            )
        }

        listMeals.addView(card)
    }

    private fun addLockedCardFromLog(log: MealLog, docId: String) {
        val card = layoutInflater.inflate(R.layout.item_meal_card, listMeals, false)

        val ivIcon   = card.findViewById<ShapeableImageView>(R.id.ivFoodIcon)
        val tvName    = card.findViewById<TextView>(R.id.tvFoodName)
        val tvCal     = card.findViewById<TextView>(R.id.tvCal)
        val tvProtein = card.findViewById<TextView>(R.id.tvProtein)
        val tvCarb    = card.findViewById<TextView>(R.id.tvCarb)
        val tvFat     = card.findViewById<TextView>(R.id.tvFat)
        val tvPortion = card.findViewById<TextView>(R.id.tvPortion)

        tvName.text = log.name
        tvCal.text = log.nutrients.kcal.toInt().toString()
        tvProtein.text = String.format("%.1f", log.nutrients.protein)
        tvCarb.text = String.format("%.1f", log.nutrients.carbs)
        tvFat.text = String.format("%.1f", log.nutrients.fat)
        tvPortion.text = "${log.qty} ${log.portionKey}"

        // โหลดรูป
        if (!log.imageUrl.isNullOrBlank()) {
            ivIcon.load(log.imageUrl) { crossfade(true) }
        }

        lockCard(card)
        attachDeleteHandler(card, dateKey, docId)   // ใช้ docId ที่รับมา
        listMeals.addView(card)
    }




    // ---------- helpers ----------
    private fun calcForPortion(food: Food, portionKey: String, qty: Int = 1): Nutrients {
        val gramsPerUnit = (food.portions[portionKey] ?: 100).toDouble()
        val grams = gramsPerUnit * qty
        val f = grams / 100.0
        return Nutrients(
            kcal = food.per100g.kcal * f,
            protein = food.per100g.protein * f,
            carbs = food.per100g.carbs * f,
            fat = food.per100g.fat * f
        )
    }

    private fun gramsFor(food: Food, key: String, qty: Int): Int {
        val g = (food.portions[key] ?: 100L).toInt()
        return g * qty
    }

    private fun lockCard(card: View) {
        // ซ่อนปุ่มยกเลิก + ยืนยัน
        card.findViewById<Button>(R.id.btnCancel).visibility = View.GONE
        card.findViewById<Button>(R.id.btnConfirm).visibility = View.GONE
        // ซ่อนปุ่ม + / -
        card.findViewById<ImageButton>(R.id.btnMinus).visibility = View.GONE
        card.findViewById<ImageButton>(R.id.btnPlus).visibility  = View.GONE
        card.alpha = 0.96f
    }

    private fun todayKey(): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun saveMealToFirestore(
        log: MealLog,
        onOk: (String) -> Unit,
        onErr: (Exception) -> Unit
    ) {
        val uid = Firebase.auth.currentUser?.uid
            ?: return onErr(IllegalStateException("not logged in"))

        val db = Firebase.firestore

        val data = hashMapOf(
            "ownerUid" to uid,
            "name" to log.name,
            "portionKey" to log.portionKey,
            "qty" to log.qty,
            "grams" to log.grams,
            "nutrients" to mapOf(
                "kcal" to log.nutrients.kcal,
                "protein" to log.nutrients.protein,
                "carbs" to log.nutrients.carbs,
                "fat" to log.nutrients.fat
            ),
            "mealType" to log.mealType,
            "imageUrl" to log.imageUrl,
            "dateKey" to log.dateKey,
            "ts" to com.google.firebase.Timestamp.now()
        )

        db.collection("users").document(uid)
            .collection("intake").document(log.dateKey)
            .collection("items")
            .add(data)
            .addOnSuccessListener { docRef ->
                onOk(docRef.id)
            }
            .addOnFailureListener { onErr(it) }
    }

    private fun hideKeyboard(view: View) {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }
}
