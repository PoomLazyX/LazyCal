package com.example.lazycal

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
// import androidx.viewpager2.widget.ViewPager2 // <--- ไม่ใช้แล้ว
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
// import com.google.android.material.tabs.TabLayoutMediator // <--- ไม่ใช้แล้ว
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

    // === เปลี่ยนจาก ViewPager2 เป็น RecyclerView ===
    private lateinit var foodRecyclerView: RecyclerView
    private lateinit var tabLayout: TabLayout
    private lateinit var chipGroup: ChipGroup
    private lateinit var foodAdapter: FoodCardAdapter
    private lateinit var db: FirebaseFirestore

    // === ตัวจัดการ Layout (ใหม่) ===
    private lateinit var layoutManager: LinearLayoutManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_page_foodrecommend)

        // --- Initialize Views ---
        // === เปลี่ยน ID และ Type ===
        foodRecyclerView = findViewById(R.id.viewPagerFood)
        tabLayout = findViewById(R.id.tabLayoutDots)
        chipGroup = findViewById(R.id.chipGroupFilters)
        db = FirebaseFirestore.getInstance()

        // --- Initialize Adapter (เหมือนเดิม) ---
        foodAdapter = FoodCardAdapter(emptyList())

        // === ตั้งค่า RecyclerView (ใหม่ทั้งหมด) ===
        // 1. ตั้งค่า Layout Manager ให้เป็นแนวนอน
        layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        foodRecyclerView.layoutManager = layoutManager

        // 2. ตั้งค่า Adapter
        foodRecyclerView.adapter = foodAdapter

        // 3. (สำคัญ) ทำให้มันเลื่อนทีละหน้าเหมือน ViewPager
        val snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(foodRecyclerView)

        // 4. (ใหม่) สร้าง "จุด" เชื่อมกับ TabLayout
        setupDotsWithRecyclerView()

        // --- ตั้งค่า Listener ให้ ChipGroup (เหมือนเดิม) ---
        setupChipGroupListener()

        // --- โหลดข้อมูลครั้งแรก (เหมือนเดิม) ---
        loadFoodDataFromFirestore("all")
    }

    // === (ใหม่) ฟังก์ชันสำหรับอัปเดต "จุด" เวลาเลื่อน ===
    private fun setupDotsWithRecyclerView() {
        foodRecyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                // หาตำแหน่งของ item ที่อยู่ตรงกลางจอที่สุด
                val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()
                if (firstVisibleItemPosition != RecyclerView.NO_POSITION) {
                    val currentTab = tabLayout.getTabAt(firstVisibleItemPosition)
                    if (currentTab != null && !currentTab.isSelected) {
                        currentTab.select()
                    }
                }
            }
        })
    }

    // === (ใหม่) ฟังก์ชันสำหรับสร้าง "จุด" ใน TabLayout ===
    private fun setupTabLayout(count: Int) {
        tabLayout.removeAllTabs() // ล้างของเก่า
        for (i in 0 until count) {
            tabLayout.addTab(tabLayout.newTab()) // ไม่ต้องตั้งชื่อ
        }
    }


    private fun setupChipGroupListener() {
        // ... (โค้ดส่วนนี้เหมือนเดิมเป๊ะๆ ไม่ต้องแก้) ...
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
        // ... (โค้ดส่วนนี้เหมือนเดิมเป๊ะๆ) ...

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

                // === (อัปเดต) เมื่อได้ข้อมูลมา ให้สร้าง "จุด" ด้วย ===
                setupTabLayout(tempList.size)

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