package com.example.lazycal

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.lazycal.databinding.ActivityExerciseBinding
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.time.temporal.TemporalAdjusters

class ExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore

    private lateinit var adapter: HistoryAdapter
    private lateinit var binding: ActivityExerciseBinding

    // เก็บทั้งหมดจาก Firestore สำหรับ filter
    private var allItems: MutableList<ExerciseEntity> = mutableListOf()

    // ชุด dateKey (dd-MM-yyyy) ของทั้งอาทิตย์ที่ต้องแสดงในหน้านี้
    private var weekKeysForScreen: Set<String> = emptySet()

    // วันที่ที่เลือกจากหน้า Home (เป็น string แบบ dd-MM-yyyy)
    private var selectedDateKey: String =
        SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

    // formatter สำหรับ parse/format สัปดาห์
    private val weekFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd-MM-yyyy")

    // สร้าง set ของ dateKey สำหรับทั้งอาทิตย์ของ baseDate
    private fun getWeekDateKeys(baseDate: LocalDate): Set<String> {
        // ใช้ "อาทิตย์ที่แล้วหรือวันอาทิตย์ของสัปดาห์นี้" เหมือนใน HomeActivity
        val startOfWeek = baseDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))

        return (0..6).map { offset ->
            startOfWeek.plusDays(offset.toLong()).format(weekFormatter)
        }.toSet()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityExerciseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 1) รับ dateKey จาก Intent (ส่งมาจากหน้า Home)
        val rawDateKey = intent.getStringExtra("dateKey")
        if (!rawDateKey.isNullOrBlank()) {
            selectedDateKey = rawDateKey
        }

        // 2) แปลงเป็น LocalDate ถ้า parse ไม่ได้ให้ fallback เป็นวันนี้
        val baseDate = try {
            LocalDate.parse(selectedDateKey, weekFormatter)
        } catch (e: Exception) {
            LocalDate.now()
        }

        // 3) คำนวณชุด dateKey สำหรับทั้งอาทิตย์นี้
        weekKeysForScreen = getWeekDateKeys(baseDate)

        // ตั้งค่า RecyclerView + Adapter
        adapter = HistoryAdapter()
        binding.rvHistory.layoutManager = LinearLayoutManager(this)
        binding.rvHistory.adapter = adapter

        // โหลด history จาก Firestore
        listenHistoryFromFirebase()

        // Back
        binding.btnBack.setOnClickListener { finish() }

        // ไปหน้าเพิ่ม Exercise (ส่ง dateKey ไปด้วย)
        binding.btnCreate.setOnClickListener {
            val i = Intent(this, NewExerciseActivity::class.java)
                .putExtra("dateKey", selectedDateKey)
            startActivity(i)
        }

        // Realtime search
        binding.searchExercise.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString().orEmpty()
                adapter.setQuery(q)
                applyFilter(q)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.searchExercise.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE
            ) {
                binding.searchExercise.clearFocus()
                true
            } else false
        }

        // ===== Swipe ลบ =====
        val swipe = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                rv: RecyclerView,
                vh: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                val pos = vh.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return

                // list ปัจจุบันของ adapter (เป็น HistoryRow ทั้ง header + exercise)
                val rows = adapter.currentList.toMutableList()
                val row = rows.getOrNull(pos)

                // ถ้าเป็น header ให้ยกเลิกการลบ
                val exerciseRow = row as? HistoryRow.ExerciseItem
                if (exerciseRow == null) {
                    adapter.notifyItemChanged(pos)
                    return
                }

                val entity = exerciseRow.entity
                val dateKey = entity.dateKey

                // 1) ลบแถว exercise ออกจาก list UI ก่อน
                rows.removeAt(pos)

                // 2) เช็กว่ายังมี exercise ของวันเดียวกันเหลือไหม
                val stillHasExerciseSameDay = rows.any {
                    it is HistoryRow.ExerciseItem && it.entity.dateKey == dateKey
                }

                // 3) ถ้าไม่มี exercise วันนั้นแล้ว → ลบ header ของวันนั้นออกด้วย
                if (!stillHasExerciseSameDay) {
                    val headerIndex = rows.indexOfFirst {
                        it is HistoryRow.DayHeader && it.dateKey == dateKey
                    }
                    if (headerIndex >= 0) {
                        rows.removeAt(headerIndex)
                    }
                }

                // 4) อัปเดต UI
                adapter.submitList(rows)

                // 5) ลบใน Firestore จริง ๆ
                deleteHistoryFromFirebase(entity)
            }

            override fun onChildDraw(
                c: Canvas,
                rv: RecyclerView,
                vh: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                val v = vh.itemView
                if (vh.bindingAdapterPosition == RecyclerView.NO_POSITION) return

                if (dX < 0) {
                    val bg = Paint().apply { color = Color.parseColor("#E53935") }
                    c.drawRect(
                        v.right + dX,
                        v.top.toFloat(),
                        v.right.toFloat(),
                        v.bottom.toFloat(),
                        bg
                    )

                    val text = getString(R.string.common_delete)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 42f
                    }
                    val tw = tp.measureText(text)
                    val x = v.right - (v.width / 4f) - tw / 2f
                    val y = v.top + v.height / 2f + 14f
                    c.drawText(text, x, y, tp)
                }

                super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive)
            }
        }

        ItemTouchHelper(swipe).attachToRecyclerView(binding.rvHistory)
    }

    override fun onResume() {
        super.onResume()
        // เรียกโหลดใหม่ทุกครั้งที่กลับเข้าหน้า
        listenHistoryFromFirebase()
    }

    // ===== ฟัง realtime จากทุก ๆ users/{uid}/exercises/{dateKey}/history =====
    private fun listenHistoryFromFirebase() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        Firebase.firestore
            .collectionGroup("history")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) {
                    android.util.Log.e("ExerciseActivity", "history listen error", e)
                    return@addSnapshotListener
                }

                val weekKeys = weekKeysForScreen

                allItems = snap.documents.mapNotNull { d ->
                    val dateKey = d.getString("dateKey") ?: return@mapNotNull null
                    if (!weekKeys.contains(dateKey)) return@mapNotNull null

                    ExerciseEntity(
                        firestoreId = d.id,
                        description = d.getString("description")
                            ?: d.getString("exerciseName")
                            ?: "",
                        minutes = (d.getLong("minutes")
                            ?: d.getLong("durationMin")
                            ?: 0L).toInt(),
                        calories = (d.getLong("calories")
                            ?: d.getLong("caloriesBurned")
                            ?: 0L).toInt(),
                        startTimeMillis = d.getLong("startTimeMillis")
                            ?: d.getLong("startMillis")
                            ?: 0L,
                        createdAt = d.getLong("createdAt") ?: 0L,
                        dateKey = dateKey
                    )
                }.toMutableList()

                val q = binding.searchExercise.text?.toString().orEmpty()
                applyFilter(q)
            }
    }

    private fun applyFilter(query: String) {
        val base = if (query.isBlank()) {
            allItems
        } else {
            allItems.filter {
                it.description.contains(query, ignoreCase = true)
            }
        }

        // เรียงตามวัน + เวลา
        val sorted = base.sortedWith(
            compareBy<ExerciseEntity> { it.dateKey }
                .thenBy { it.startTimeMillis }
                .thenBy { it.createdAt }
        )

        // แปลงเป็น list ของ HistoryRow (หัววัน + exercise)
        val rows = mutableListOf<HistoryRow>()
        var lastDate: String? = null
        for (e in sorted) {
            if (e.dateKey != lastDate) {
                rows.add(HistoryRow.DayHeader(e.dateKey))
                lastDate = e.dateKey
            }
            rows.add(HistoryRow.ExerciseItem(e))
        }

        adapter.submitList(rows)
        binding.tvEmpty.isVisible = rows.isEmpty()
    }


    // ===== ลบ doc ใน Firestore ตาม path =====
    private fun deleteHistoryFromFirebase(item: ExerciseEntity) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (item.firestoreId.isBlank()) return

        val dateKey = if (item.dateKey.isNotBlank()) item.dateKey
        else SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        db.collection("users")
            .document(uid)
            .collection("exercises")
            .document(dateKey)
            .collection("history")
            .document(item.firestoreId)
            .delete()
            .addOnFailureListener { e ->
                android.util.Log.e("ExerciseActivity", "delete history failed", e)
            }
    }
}
