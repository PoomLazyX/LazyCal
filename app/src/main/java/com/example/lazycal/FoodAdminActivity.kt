package com.example.lazycal

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore

class FoodAdminActivity : AppCompatActivity() {

    private val db = Firebase.firestore

    private lateinit var etNameTh: EditText
    private lateinit var etNameEn: EditText
    private lateinit var etKcal100: EditText
    private lateinit var etProtein100: EditText
    private lateinit var etCarb100: EditText
    private lateinit var etFat100: EditText

    private lateinit var etPortionLabel: EditText
    private lateinit var etPortionGram: EditText

    private lateinit var etKeywords: EditText
    private lateinit var etImageUrl: EditText

    private lateinit var btnSave: Button
    private lateinit var btnClear: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_food_admin)

        etNameTh       = findViewById(R.id.etNameTh)
        etNameEn       = findViewById(R.id.etNameEn)
        etKcal100      = findViewById(R.id.etKcal100)
        etProtein100   = findViewById(R.id.etProtein100)
        etCarb100      = findViewById(R.id.etCarb100)
        etFat100       = findViewById(R.id.etFat100)
        etPortionLabel = findViewById(R.id.etPortionLabel)
        etPortionGram  = findViewById(R.id.etPortionGram)
        etKeywords     = findViewById(R.id.etKeywords)
        etImageUrl     = findViewById(R.id.etImageUrl)

        btnSave  = findViewById(R.id.btnSaveFood)
        btnClear = findViewById(R.id.btnClearFood)

        btnSave.setOnClickListener { saveFood() }
        btnClear.setOnClickListener { clearForm() }
    }

    private fun saveFood() {
        val nameTh = etNameTh.text.toString().trim()
        val nameEn = etNameEn.text.toString().trim().ifEmpty { null }

        if (nameTh.isEmpty()) {
            etNameTh.error = "กรอกชื่อเมนูภาษาไทย"
            etNameTh.requestFocus()
            return
        }

        // ---------- โภชนาการ ----------
        val kcal100    = etKcal100.text.toString().toDoubleOrNull()
        val protein100 = etProtein100.text.toString().toDoubleOrNull()
        val carb100    = etCarb100.text.toString().toDoubleOrNull()
        val fat100     = etFat100.text.toString().toDoubleOrNull()

        if (kcal100 == null || protein100 == null || carb100 == null || fat100 == null) {
            Toast.makeText(this, "กรอกค่า kcal / protein / carb / fat ให้ครบและเป็นตัวเลข", Toast.LENGTH_SHORT).show()
            return
        }

        // ---------- portion ----------
        val portionLabel = etPortionLabel.text.toString().trim().ifEmpty { "1 portion" }
        val portionGram  = etPortionGram.text.toString().toLongOrNull() ?: 100L

        val portions = hashMapOf(
            portionLabel to portionGram
        )

        val per100g = hashMapOf(
            "kcal"    to kcal100,
            "protein" to protein100,
            "carbs"   to carb100,
            "fat"     to fat100
        )

        // ---------- keywords ----------
        val manualKW = etKeywords.text.toString()
            .split(',', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val autoKW = mutableSetOf<String>()
        autoKW.add(nameTh)
        autoKW.add(nameTh.lowercase())

        nameEn?.let {
            autoKW.add(it)
            autoKW.add(it.lowercase())
        }

        val allKeywords = (manualKW + autoKW).distinct()

        val imageUrl = etImageUrl.text.toString().trim().ifEmpty { null }

        // ---------- Document ID ตามชื่อเมนู ----------
        var docId = nameTh
            .trim()
            .replace("/", "-")  // Firestore ห้ามมี "/"

        // ---------- data ----------
        val data = hashMapOf(
            "name"      to nameTh,
            "name_en"   to (nameEn ?: ""),
            "per100g"   to per100g,
            "portions"  to portions,
            "keywords"  to allKeywords,
            "imageUrl"  to (imageUrl ?: "")
        )

        btnSave.isEnabled = false

        db.collection("foods")
            .document(docId)  // <<< ใช้ doc id ตามชื่อเมนู
            .set(data)
            .addOnSuccessListener {
                Toast.makeText(this, "บันทึกเมนูแล้ว (ID = $docId) ✔", Toast.LENGTH_SHORT).show()
                clearForm()
                btnSave.isEnabled = true
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "บันทึกไม่สำเร็จ: ${e.message}", Toast.LENGTH_LONG).show()
                btnSave.isEnabled = true
            }
    }

    private fun clearForm() {
        etNameTh.text.clear()
        etNameEn.text.clear()
        etKcal100.text.clear()
        etProtein100.text.clear()
        etCarb100.text.clear()
        etFat100.text.clear()
        etPortionLabel.text.clear()
        etPortionGram.text.clear()
        etKeywords.text.clear()
        etImageUrl.text.clear()
        etNameTh.requestFocus()
    }
}
