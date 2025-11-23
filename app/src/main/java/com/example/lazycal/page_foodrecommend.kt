package com.example.lazycal

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.example.lazycal.databinding.ActivityPageFoodrecommendBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// --- Data Class ---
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

    private lateinit var binding: ActivityPageFoodrecommendBinding
    private lateinit var foodAdapter: FoodCardAdapter
    private lateinit var db: FirebaseFirestore
    private lateinit var layoutManager: LinearLayoutManager
    private lateinit var snapHelper: PagerSnapHelper // ตัวช่วยให้เลื่อนแล้วหยุดกึกๆ

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPageFoodrecommendBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ปุ่ม Back
        binding.btnBack.setOnClickListener {
            finish()
        }

        // Initialize Firebase
        db = FirebaseFirestore.getInstance()

        // Initialize Adapter
        foodAdapter = FoodCardAdapter(emptyList())

        // === Setup RecyclerView ===
        layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.viewPagerFood.layoutManager = layoutManager
        binding.viewPagerFood.adapter = foodAdapter

        // Setup SnapHelper (เพื่อให้เลื่อนทีละการ์ด)
        snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(binding.viewPagerFood)

        // === Listener สำหรับเปลี่ยนสีจุดตอนเลื่อน ===
        binding.viewPagerFood.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                // เมื่อหยุดเลื่อน ให้คำนวณว่าอยู่หน้าไหน
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    val centerView = snapHelper.findSnapView(layoutManager)
                    val pos = centerView?.let { layoutManager.getPosition(it) } ?: 0
                    updateDots(pos)
                }
            }
        })

        // Listener ChipGroup
        setupChipGroupListener()

        // โหลดข้อมูล
        loadFoodDataFromFirestore("all")
    }

    private fun setupChipGroupListener() {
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
                    val foodItem = document.toObject(FoodItem::class.java)
                    if(foodItem != null) {
                        tempList.add(foodItem)
                    }
                }

                foodAdapter.updateData(tempList)
                Log.d("FirestoreDebug", "Successfully loaded ${tempList.size} items.")

                // *** สร้างจุดตามจำนวนข้อมูลที่โหลดมาได้ ***
                setupDots(tempList.size)
            }
            .addOnFailureListener { e ->
                Log.e("FirestoreDebug", "Error loading data: ", e)
            }
    }

    // === ฟังก์ชันสร้างจุด (Dots) ===
    private fun setupDots(count: Int) {
        binding.layoutDots.removeAllViews() // ล้างจุดเก่าออกก่อน
        if (count <= 1) return // ถ้ามีแค่ 1 หน้า ไม่ต้องโชว์จุด

        val dots = arrayOfNulls<ImageView>(count)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(10, 0, 10, 0) // ระยะห่างระหว่างจุด
        }

        for (i in 0 until count) {
            dots[i] = ImageView(this)
            // ใช้รูปวงกลมที่เราสร้างใน bg_dot_selector.xml
            dots[i]?.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.bg_dot_selector))
            // จุดแรกให้เป็นสีเขียว (Selected)
            dots[i]?.isSelected = (i == 0)
            binding.layoutDots.addView(dots[i], params)
        }
    }

    // === ฟังก์ชันอัปเดตสีจุดเมื่อเลื่อน ===
    private fun updateDots(position: Int) {
        val count = binding.layoutDots.childCount
        if (position >= count || position < 0) return

        for (i in 0 until count) {
            val dot = binding.layoutDots.getChildAt(i)
            // ถ้า Index ตรงกับหน้าปัจจุบัน ให้เป็น true (สีเขียว), ถ้าไม่ตรงเป็น false (สีเทา)
            dot.isSelected = (i == position)
        }
    }

    // --- Adapter (เหมือนเดิม) ---
    class FoodCardAdapter(private var foodList: List<FoodItem>) :
        RecyclerView.Adapter<FoodCardAdapter.FoodViewHolder>() {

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

            // ใช้ Hardcode เพื่อให้ Run ผ่านแน่นอน
            val unitKcal = "kcal"
            val unitG = "g."
            val unitMg = "mg."

            holder.tvFoodName.text = food.name
            holder.tvServingSize.text = food.serving
            holder.btnCalories.text = "${food.kcal} $unitKcal"

            holder.tvFat.text = "ไขมัน ${food.fat} $unitG"
            holder.tvProtein.text = "โปรตีน ${food.protein} $unitG"
            holder.tvFiber.text = "ใยอาหาร ${food.fiber} $unitMg"
            holder.tvSugar.text = "น้ำตาล ${food.sugar} $unitG"
            holder.tvCarbs.text = "คาร์บ ${food.carbs} $unitG"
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