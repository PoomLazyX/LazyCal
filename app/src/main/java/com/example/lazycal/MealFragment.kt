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
import android.content.Intent
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import android.widget.AutoCompleteTextView
import android.widget.ArrayAdapter
import java.util.*

// ------- Data models -------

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
    val imageUrl: String? = null,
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

    private var adminTapCount = 0
    private val adminTapRequired = 10

    private val mealType by lazy { arguments?.getString("mealType") ?: "breakfast" }
    private val dateKey by lazy {
        arguments?.getString("dateKey") ?: todayKey()
    }

    private lateinit var etFoodName: AutoCompleteTextView
    private lateinit var btnSearch: ImageButton
    private lateinit var listMeals: LinearLayout

    private lateinit var suggestionAdapter: ArrayAdapter<String>
    private val allKeywords = mutableListOf<String>()   // เก็บ keyword + ชื่อเมนูจาก Firestore

    companion object {
        fun newInstance(mealType: String, dateKey: String) = MealFragment().apply {
            arguments = bundleOf(
                "mealType" to mealType,
                "dateKey" to dateKey
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // title ตามมื้อ
        // title ตามมื้อ
        val tvTitle = view.findViewById<TextView>(R.id.tvMealTitle)
        tvTitle.text = when (mealType.lowercase()) {
            "breakfast" -> "มื้อเช้า"
            "lunch"     -> "มื้อเที่ยง"
            "dinner"    -> "มื้อเย็น"
            "snack"     -> "ของว่าง"
            else        -> "Meal"
        }

// 🔐 กดชื่อมื้ออาหาร 10 ครั้งเพื่อเปิดหน้า Admin
        tvTitle.setOnClickListener {
            adminTapCount++

            if (adminTapCount == adminTapRequired) {
                adminTapCount = 0  // รีเซ็ตไว้รอบหน้า
                Toast.makeText(requireContext(), "🔓 Admin Mode", Toast.LENGTH_SHORT).show()

                val i = Intent(requireContext(), FoodAdminActivity::class.java)
                startActivity(i)
            }
        }


        // icon มื้อ
        val ivMealIcon = view.findViewById<ImageView>(R.id.ivMealIcon)
        when (mealType.lowercase()) {
            "breakfast" -> ivMealIcon.setImageResource(R.drawable.ic_weather)
            "lunch"     -> ivMealIcon.setImageResource(R.drawable.ic_lunch_weather)
            "dinner"    -> ivMealIcon.setImageResource(R.drawable.ic_dinenr_weather)
            "snack"     -> ivMealIcon.setImageResource(R.drawable.ic_snack_1)
        }

        val btnBack = view.findViewById<ImageView>(R.id.btnBack)
        btnBack.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        etFoodName = view.findViewById(R.id.etFoodName)
        btnSearch  = view.findViewById(R.id.btnSearch)
        listMeals  = view.findViewById(R.id.listMeals)

        // ---------- ตั้งค่า auto-complete ----------
        suggestionAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            mutableListOf<String>()  // เราจะใส่ข้อมูลเองตอนพิมพ์
        )
        etFoodName.setAdapter(suggestionAdapter)
        etFoodName.threshold = 1

        // filter ด้วย contains() + จำกัดไม่เกิน 8 รายการ
        etFoodName.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val input = s?.toString()?.trim().orEmpty()
                if (input.isEmpty()) {
                    suggestionAdapter.clear()
                    suggestionAdapter.notifyDataSetChanged()
                    etFoodName.dismissDropDown()
                } else {
                    val filtered = allKeywords
                        .filter { it.contains(input, ignoreCase = true) }
                        .take(8)  // จำกัดไม่เกิน 8 อัน

                    suggestionAdapter.clear()
                    suggestionAdapter.addAll(filtered)
                    suggestionAdapter.notifyDataSetChanged()

                    if (filtered.isNotEmpty() && etFoodName.hasFocus()) {
                        etFoodName.showDropDown()
                    } else {
                        etFoodName.dismissDropDown()
                    }
                }
            }

            override fun afterTextChanged(s: android.text.Editable?) {}
        })


        // โหลด keyword + ชื่อเมนูมาทั้งหมดครั้งเดียว
        preloadFoodKeywords()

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

    private fun preloadFoodKeywords() {
        val db = Firebase.firestore
        db.collection("foods")
            .get()
            .addOnSuccessListener { snap ->
                allKeywords.clear()
                for (doc in snap.documents) {

                    // 1) keywords เดิม
                    val kws = doc.get("keywords") as? List<*> ?: emptyList<Any>()
                    for (k in kws) {
                        val s = k?.toString()?.trim().orEmpty()
                        if (s.isNotEmpty() && !allKeywords.contains(s)) {
                            allKeywords.add(s)
                        }
                    }

                    // 2) ชื่อเมนู name / name_en (จะได้ใช้ค้นด้วย เช่น พิมพ์ "ไก่" แล้วเจอ "อกไก่ย่างสมุนไพร")
                    val name = doc.getString("name")?.trim().orEmpty()
                    if (name.isNotEmpty() && !allKeywords.contains(name)) {
                        allKeywords.add(name)
                    }
                    val nameEn = doc.getString("name_en")?.trim().orEmpty()
                    if (nameEn.isNotEmpty() && !allKeywords.contains(nameEn)) {
                        allKeywords.add(nameEn)
                    }
                }
                // ไม่ต้องยุ่งกับ adapter ที่นี่ เพราะเราจะ filter ตอนพิมพ์
            }
            .addOnFailureListener {
                // จะ Toast ก็ได้ถ้าอยาก debug
            }
    }

    // ---------- ลบด้วยปุ่ม X ----------

    private fun attachDeleteHandler(card: View, dateKey: String, docId: String) {
        val btnDelete = card.findViewById<ImageButton>(R.id.btnDelete)
        btnDelete.visibility = View.VISIBLE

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

        val raw   = query.trim()
        val lower = raw.lowercase()

        db.collection("foods")
            .whereArrayContainsAny("keywords", listOf(raw, lower))
            .limit(10)
            .get()
            .addOnSuccessListener { res ->
                if (res.isEmpty) {
                    Toast.makeText(requireContext(), "ไม่พบ \"$query\"", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                val foods = res.documents.mapNotNull { it.toObject(Food::class.java) }

                if (foods.size == 1) {
                    addEditableCard(foods[0])
                    etFoodName.setText("")
                    return@addOnSuccessListener
                }

                val labels = foods.map { f ->
                    f.name.ifBlank { f.name_en ?: "" }
                }.toTypedArray()

                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("เลือกเมนูอาหาร")
                    .setItems(labels) { _, which ->
                        addEditableCard(foods[which])
                        etFoodName.setText("")
                    }
                    .setNegativeButton("ยกเลิก", null)
                    .show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "ค้นหาล้มเหลว: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // ---------- โหลดรายการเก่าของมื้อนี้ ----------

    private fun loadExistingMealsForThisMeal() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        val db = Firebase.firestore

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

    // ---------- การ์ดแบบ editable ตอนเพิ่มใหม่ ----------

    private fun addEditableCard(food: Food) {
        val card = layoutInflater.inflate(R.layout.item_meal_card, listMeals, false)

        val ivIcon   = card.findViewById<ShapeableImageView>(R.id.ivFoodIcon)
        val tvName   = card.findViewById<TextView>(R.id.tvFoodName)
        val tvCal    = card.findViewById<TextView>(R.id.tvCal)
        val tvProtein= card.findViewById<TextView>(R.id.tvProtein)
        val tvCarb   = card.findViewById<TextView>(R.id.tvCarb)
        val tvFat    = card.findViewById<TextView>(R.id.tvFat)
        val tvPortion= card.findViewById<TextView>(R.id.tvPortion)
        val btnMinus = card.findViewById<ImageButton>(R.id.btnMinus)
        val btnPlus  = card.findViewById<ImageButton>(R.id.btnPlus)
        val btnCancel= card.findViewById<Button>(R.id.btnCancel)
        val btnConfirm = card.findViewById<Button>(R.id.btnConfirm)
        val btnDelete  = card.findViewById<ImageButton>(R.id.btnDelete)

        btnDelete.visibility = View.GONE

        tvName.text = food.name.ifBlank { food.name_en ?: "" }
        if (!food.imageUrl.isNullOrBlank()) {
            ivIcon.load(food.imageUrl) { crossfade(true) }
        }

        var qty = 1
        val portionKeyDefault = food.portions.keys.firstOrNull() ?: "100g"
        var portionKey = portionKeyDefault

        fun refresh() {
            val n = calcForPortion(food, portionKey, qty)
            tvCal.text     = n.kcal.toInt().toString()
            tvProtein.text = String.format("%.1f", n.protein)
            tvCarb.text    = String.format("%.1f", n.carbs)
            tvFat.text     = String.format("%.1f", n.fat)
            tvPortion.text = "$qty $portionKey"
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
                dateKey = dateKey
            )

            saveMealToFirestore(
                log,
                onOk = { docId ->
                    lockCard(card)
                    attachDeleteHandler(card, dateKey, docId)
                    Toast.makeText(requireContext(), "บันทึกแล้ว", Toast.LENGTH_SHORT).show()
                },
                onErr = {
                    Toast.makeText(requireContext(), "บันทึกล้มเหลว: ${it.message}", Toast.LENGTH_LONG).show()
                }
            )
        }

        listMeals.addView(card)
    }

    // ---------- การ์ดแบบล็อก ----------

    private fun addLockedCardFromLog(log: MealLog, docId: String) {
        val card = layoutInflater.inflate(R.layout.item_meal_card, listMeals, false)

        val ivIcon   = card.findViewById<ShapeableImageView>(R.id.ivFoodIcon)
        val tvName   = card.findViewById<TextView>(R.id.tvFoodName)
        val tvCal    = card.findViewById<TextView>(R.id.tvCal)
        val tvProtein= card.findViewById<TextView>(R.id.tvProtein)
        val tvCarb   = card.findViewById<TextView>(R.id.tvCarb)
        val tvFat    = card.findViewById<TextView>(R.id.tvFat)
        val tvPortion= card.findViewById<TextView>(R.id.tvPortion)

        tvName.text = log.name
        tvCal.text = log.nutrients.kcal.toInt().toString()
        tvProtein.text = String.format("%.1f", log.nutrients.protein)
        tvCarb.text = String.format("%.1f", log.nutrients.carbs)
        tvFat.text = String.format("%.1f", log.nutrients.fat)
        tvPortion.text = "${log.qty} ${log.portionKey}"

        if (!log.imageUrl.isNullOrBlank()) {
            ivIcon.load(log.imageUrl) { crossfade(true) }
        }

        lockCard(card)
        attachDeleteHandler(card, dateKey, docId)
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
        card.findViewById<Button>(R.id.btnCancel).visibility = View.GONE
        card.findViewById<Button>(R.id.btnConfirm).visibility = View.GONE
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
            .addOnSuccessListener { docRef -> onOk(docRef.id) }
            .addOnFailureListener { onErr(it) }
    }

    private fun hideKeyboard(view: View) {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }
}
