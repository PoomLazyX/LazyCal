package com.example.lazycal

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.lazycal.databinding.ActivityExerciseBinding // <<< 1. Import View Binding
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


class ExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore

    // (สันนิษฐานว่า HistoryAdapter และ ExerciseEntity อยู่อีกไฟล์)
    private lateinit var adapter: HistoryAdapter

    // <<< 2. เปลี่ยนมาใช้ View Binding
    private lateinit var binding: ActivityExerciseBinding

    // (ลบ etSearch, emptyView)

    // เก็บทั้งหมดจาก Firestore สำหรับ filter
    private var allItems: MutableList<ExerciseEntity> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // <<< 3. ตั้งค่า View Binding
        binding = ActivityExerciseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // (ลบ findViewById)

        adapter = HistoryAdapter()
        binding.rvHistory.layoutManager = LinearLayoutManager(this) // <<< 4. ใช้ binding
        binding.rvHistory.adapter = adapter

        // โหลด history จาก Firestore
        listenHistoryFromFirebase()

        // Back
        binding.btnBack.setOnClickListener { finish() } // <<< 4. ใช้ binding

        // ไปหน้าเพิ่ม Exercise
        binding.btnCreate.setOnClickListener { // <<< 4. ใช้ binding
            startActivity(Intent(this, NewExerciseActivity::class.java))
        }

        // Realtime search
        binding.searchExercise.addTextChangedListener(object : TextWatcher { // <<< 4. ใช้ binding
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString().orEmpty()
                adapter.setQuery(q) // (นี่คือ custom function ของคุณ)
                applyFilter(q)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.searchExercise.setOnEditorActionListener { _, actionId, _ -> // <<< 4. ใช้ binding
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                actionId == EditorInfo.IME_ACTION_DONE
            ) {
                binding.searchExercise.clearFocus() // <<< 4. ใช้ binding
                true
            } else false
        }

        // ===== Swipe ลบแบบเดียวจบ =====
        val swipe = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {

            override fun onMove(
                rv: RecyclerView,
                vh: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                val pos = vh.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return

                val item = adapter.getItemAt(pos) // (นี่คือ custom function ของคุณ)

                // 1) ลบใน Firestore
                deleteHistoryFromFirebase(item)

                // 2) ลบใน list ปัจจุบันให้ UI หายทันที
                val newList = adapter.currentList.toMutableList()
                if (pos in newList.indices) {
                    newList.removeAt(pos)
                    adapter.submitList(newList)
                }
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

                    // <<< 5. เปลี่ยน "Delete" เป็น String Resource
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

        ItemTouchHelper(swipe).attachToRecyclerView(binding.rvHistory) // <<< 4. ใช้ binding
    }

    // ===== ฟัง realtime จากทุก ๆ users/{uid}/exercises/{dateKey}/history =====
    private fun listenHistoryFromFirebase() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        Firebase.firestore
            .collectionGroup("history")                 // ดึงทุก subcollection ที่ชื่อ history
            .whereEqualTo("ownerUid", uid)              // ของ user คนนี้เท่านั้น
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) {
                    android.util.Log.e("ExerciseActivity", "history listen error", e)
                    return@addSnapshotListener
                }

                // map เอกสารทั้งหมดเป็น ExerciseEntity
                allItems = snap.documents.map { d ->
                    ExerciseEntity(
                        firestoreId = d.id,  // ใช้ต่อสำหรับลบ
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
                        createdAt = d.getLong("createdAt") ?: 0L
                    )
                }.toMutableList()

                val q = binding.searchExercise.text?.toString().orEmpty() // <<< 4. ใช้ binding
                applyFilter(q)   // อัปเดต adapter + emptyView
            }
    }

    override fun onResume() {
        super.onResume()
        // ทุกครั้งที่กลับมาหน้านี้ (เช่นจาก NewExerciseActivity.finish())
        // ให้โหลด history ใหม่จาก Firestore
        listenHistoryFromFirebase()
    }

    private fun applyFilter(query: String) {
        val filtered = if (query.isBlank()) {
            allItems
        } else {
            allItems.filter {
                it.description.contains(query, ignoreCase = true)
            }
        }

        adapter.submitList(filtered)
        binding.tvEmpty.isVisible = filtered.isEmpty() // <<< 4. ใช้ binding
    }

    // ===== ลบ doc ใน Firestore ตาม path ใหม่ =====
    private fun deleteHistoryFromFirebase(item: ExerciseEntity) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (item.firestoreId.isBlank()) return

        val dateKey = if (item.dateKey.isNotBlank()) item.dateKey // (ดูเหมือน item.dateKey จะไม่มีใน Entity)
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