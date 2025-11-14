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
import com.example.lazycal.databinding.ActivityPageFoodrecommendBinding // <<< 1. Import View Binding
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

    // <<< 2. เปลี่ยนมาใช้ View Binding
    private lateinit var binding: ActivityPageFoodrecommendBinding
    private lateinit var foodAdapter: FoodCardAdapter
    private lateinit var db: FirebaseFirestore
    private lateinit var layoutManager: LinearLayoutManager

    // (ลบตัวแปร View อื่นๆ)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // <<< 3. ตั้งค่า View Binding
        binding = ActivityPageFoodrecommendBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener {
            finish()
        }

        // --- Initialize Views ---
        db = FirebaseFirestore.getInstance()

        // --- Initialize Adapter ---
        foodAdapter = FoodCardAdapter(emptyList())

        // === ตั้งค่า RecyclerView (ใช้ binding) ===
        layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.viewPagerFood.layoutManager = layoutManager
        binding.viewPagerFood.adapter = foodAdapter
        val snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(binding.viewPagerFood)

        // --- ตั้งค่า Listener ให้ ChipGroup (ใช้ binding) ---
        setupChipGroupListener()

        // --- โหลดข้อมูลครั้งแรก ---
        loadFoodDataFromFirestore("all")
    }


    private fun setupChipGroupListener() {
        // (ใช้ binding.chipGroupFilters)
        binding.chipGroupFilters.setOnCheckedStateChangeListener { group, checkedIds ->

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
        // (โค้ด Query เหมือนเดิม)
        val queryBase: Query = db.collection("food_recommend")
        val finalQuery = if (filterKey == "all") {
            queryBase
        } else {
            queryBase.whereEqualTo("tags.$filterKey", true)
        }

        finalQuery.get()
            .addOnSuccessListener { querySnapshot ->
                val tempList = mutableListOf<FoodItem>()
                for (document in querySnapshot.documents) {
                    // (ใช้ Data Class ของคุณ)
                    val foodItem = document.toObject(FoodItem::class.java)
                    if(foodItem != null) {
                        tempList.add(foodItem)
                    }
                }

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


    // <<< ⭐️ 4. แก้ไข Adapter ให้ใช้ String Resource ⭐️ >>>
    class FoodCardAdapter(private var foodList: List<FoodItem>) :
        RecyclerView.Adapter<FoodCardAdapter.FoodViewHolder>() {

        class FoodViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            // (ตรวจสอบ ID ให้ตรงกับ item_food_card.xml)
            // (ผมเดา ID จากโค้ดเก่าของคุณ ถ้าไม่ตรงให้แก้ตาม layout item_food_card.xml)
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
                .inflate(R.layout.item_food_card, parent, false) // (ต้องมี layout นี้)
            return FoodViewHolder(view)
        }

        override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {
            val food = foodList[position]
            val context = holder.itemView.context // (ดึง Context)

            // (ดึง String Resource)
            val unitKcal = context.getString(R.string.food_card_kcal_unit)
            val unitG = context.getString(R.string.food_card_gram_unit)
            val unitMg = context.getString(R.string.food_card_mg_unit)

            val labelFat = context.getString(R.string.food_card_fat)
            val labelProtein = context.getString(R.string.food_card_protein)
            val labelFiber = context.getString(R.string.food_card_fiber)
            val labelSugar = context.getString(R.string.food_card_sugar)
            val labelCarbs = context.getString(R.string.food_card_carbs)

            // (ตั้งค่า View โดยใช้ String Resource)
            holder.tvFoodName.text = food.name
            holder.tvServingSize.text = food.serving
            holder.btnCalories.text = "${food.kcal} $unitKcal"
            holder.tvFat.text = "$labelFat ${food.fat} $unitG"
            holder.tvProtein.text = "$labelProtein ${food.protein} $unitG"
            holder.tvFiber.text = "$labelFiber ${food.fiber} $unitMg"
            holder.tvSugar.text = "$labelSugar ${food.sugar} $unitG"
            holder.tvCarbs.text = "$labelCarbs ${food.carbs} $unitG"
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