package com.example.lazycal

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import android.widget.ImageButton
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// --- Data Class (เหมือนเดิม) ---
data class FoodItem(
    val name: String = "",
    val serving: String = "",
    val kcal: Long = 0,
    val fat: Long = 0,
    val protein: Long = 0,
    val fiber: Long = 0,
    val sugar: Long = 0,
    val carbs: Long = 0,
    val tags: Map<String, Boolean> = emptyMap()
)

class page_foodrecommend : AppCompatActivity() {

    private lateinit var foodRecyclerView: RecyclerView
    private lateinit var chipGroup: ChipGroup
    private lateinit var foodAdapter: FoodCardAdapter
    private lateinit var db: FirebaseFirestore
    private lateinit var layoutManager: LinearLayoutManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_page_foodrecommend)

        val btnClose = findViewById<ImageButton>(R.id.btnClose)
        btnClose.setOnClickListener {
            finish()
        }

        // --- Initialize Views ---
        foodRecyclerView = findViewById(R.id.viewPagerFood)
        chipGroup = findViewById(R.id.chipGroupFilters)
        db = FirebaseFirestore.getInstance()

        // --- Initialize Adapter ---
        foodAdapter = FoodCardAdapter(emptyList())

        // === ตั้งค่า RecyclerView ===
        layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        foodRecyclerView.layoutManager = layoutManager
        foodRecyclerView.adapter = foodAdapter
        val snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(foodRecyclerView)

        // --- ตั้งค่า Listener ให้ ChipGroup ---
        setupChipGroupListener()

        // --- โหลดข้อมูลครั้งแรก ---
        loadFoodDataFromFirestore("all")
    }


    private fun setupChipGroupListener() {
        // ... (โค้ดข้างในเหมือนเดิม) ...
        chipGroup.setOnCheckedStateChangeListener { group, checkedIds ->

            val filterKey = if (checkedIds.isEmpty()) {
                "all"
            } else {
                when (checkedIds.first()) {
                    R.id.chipLowFat -> "low_fat"
                    R.id.chipHighProtein -> "high_protein"
                    R.id.chipHighFiber -> "high_fiber"
                    R.id.chipLowSugar -> "low_sugar"
                    R.id.chipHighCarb -> "high_carb"
                    R.id.chipLowCarb -> "low_carb"
                    else -> "all"
                }
            }
            loadFoodDataFromFirestore(filterKey)
        }
    }

    private fun loadFoodDataFromFirestore(filterKey: String) {
        // ... (โค้ด Query เหมือนเดิม) ...

        val queryBase: Query = db.collection("foods")
        val finalQuery = if (filterKey == "all") {
            queryBase
        } else {
            queryBase.whereEqualTo("tags.$filterKey", true)
        }

        finalQuery.get()
            .addOnSuccessListener { querySnapshot ->
                val tempList = mutableListOf<FoodItem>()
                for (document in querySnapshot.documents) {
                    val food = document.toObject(FoodItem::class.java)
                    if (food != null) {
                        tempList.add(food)
                    }
                }

                // setupTabLayout(tempList.size) // <--- ลบการเรียกฟังก์ชันนี้

                foodAdapter.updateData(tempList)
                Log.d("FirestoreDebug", "Successfully loaded ${tempList.size} items.")

                if (tempList.isEmpty()) {
                    Log.w("FirestoreDebug", "Query successful, but no items found for filter: $filterKey")
                }
            }
            .addOnFailureListener { e ->
                Log.e("FirestoreDebug", "Error loading data: ", e)
            }
    }


    // --- Adapter Class (เหมือนเดิมเป๊ะๆ ไม่ต้องแก้) ---
    class FoodCardAdapter(private var foodList: List<FoodItem>) :
        RecyclerView.Adapter<FoodCardAdapter.FoodViewHolder>() {
        // ... (โค้ดข้างใน Adapter เหมือนเดิม) ...
        class FoodViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvFoodName: TextView = itemView.findViewById(R.id.tvFoodName)
            val tvServingSize: TextView = itemView.findViewById(R.id.tvServingSize)
            val btnCalories: Button = itemView.findViewById(R.id.btnCalories)
            val tvFat: TextView = itemView.findViewById(R.id.tvFat)
            val tvProtein: TextView = itemView.findViewById(R.id.tvProtein)
            val tvFiber: TextView = itemView.findViewById(R.id.tvFiber)
            val tvSugar: TextView = itemView.findViewById(R.id.tvSugar)
            val tvCarbs: TextView = itemView.findViewById(R.id.tvCarbs)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_food_card, parent, false)
            return FoodViewHolder(view)
        }

        override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {
            val food = foodList[position]
            holder.tvFoodName.text = food.name
            holder.tvServingSize.text = food.serving
            holder.btnCalories.text = "${food.kcal} kcal"
            holder.tvFat.text = "ไขมัน ${food.fat} g"
            holder.tvProtein.text = "โปรตีน ${food.protein} g"
            holder.tvFiber.text = "ไฟเบอร์ ${food.fiber} mg"
            holder.tvSugar.text = "น้ำตาล ${food.sugar} g"
            holder.tvCarbs.text = "คาร์บ ${food.carbs} g"
        }

        override fun getItemCount(): Int {
            return foodList.size
        }

        fun updateData(newList: List<FoodItem>) {
            foodList = newList
            notifyDataSetChanged()
        }
    }
}