package com.example.lazycal

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query
import androidx.core.view.isVisible
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore


class ExerciseActivity : AppCompatActivity() {

    private val db = Firebase.firestore
    private lateinit var adapter: HistoryAdapter
    // ไว้เก็บทั้งหมดสำหรับ filter
    private var allItems: List<ExerciseEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise)
        val etSearch = findViewById<EditText>(R.id.searchExercise)

        // RecyclerView
        adapter = HistoryAdapter()
        val rv = findViewById<RecyclerView>(R.id.rvHistory)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        val emptyView = findViewById<TextView>(R.id.tvEmpty)

        // ✅ แทนที่ vm.history.observe ด้วยการโหลดจาก Firestore
        loadHistoryFromFirebase(etSearch, emptyView)

        // Back
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // Go to New Exercise Activity
        findViewById<AppCompatButton>(R.id.btnCreate).setOnClickListener {
            startActivity(Intent(this, NewExerciseActivity::class.java))
        }

        // Real-time search
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString().orEmpty()
                adapter.setQuery(q)              // ใช้สำหรับทำไฮไลต์
                applyFilter(q, emptyView)        // ใช้ filter จาก allItems
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Keyboard search/enter button
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                etSearch.clearFocus()
                true
            } else false
        }

        // ===== Two-stage swipe: first reveal, second delete =====
        val clampPx = (resources.displayMetrics.density * 60f).toInt()
        val clamped = mutableSetOf<Int>() // positions that are currently "opened"

        fun isClamped(vh: RecyclerView.ViewHolder) =
            clamped.contains(vh.bindingAdapterPosition)

        fun setClamped(vh: RecyclerView.ViewHolder, value: Boolean) {
            val pos = vh.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                if (value) clamped.add(pos) else clamped.remove(pos)
            }
        }

        val swipe = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {

            override fun onMove(
                rv: RecyclerView,
                vh: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            // เรียกเมื่อปัดครบ threshold เท่านั้น
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {
                val pos = vh.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return

                if (!isClamped(vh)) {
                    setClamped(vh, true)
                    adapter.notifyItemChanged(pos)
                    return
                }

                // จังหวะที่สอง: ลบจริง
                val item = adapter.getItemAt(pos)
                deleteHistory(item)              // ✅ ใช้ฟังก์ชันใหม่
                setClamped(vh, false)
            }


            // ครั้งแรกให้ threshold สูงเพื่อไม่ให้ onSwiped ถูกเรียกง่าย ๆ
            override fun getSwipeThreshold(vh: RecyclerView.ViewHolder): Float =
                if (isClamped(vh)) 0.35f else 2.0f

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

                // วาดพื้นหลังแดง + "Delete"
                if (dX < 0 || isClamped(vh)) {
                    val bg = Paint().apply { color = Color.parseColor("#E53935") }
                    val reveal = if (isClamped(vh)) clampPx.toFloat()
                    else (-dX).coerceAtMost(clampPx.toFloat())
                    c.drawRect(v.right - reveal, v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat(), bg)

                    val text = "Delete"
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 42f }
                    val tw = tp.measureText(text)
                    c.drawText(text, v.right - clampPx / 2f - tw / 2f, v.top + v.height / 2f + 14f, tp)
                }

                // ระหว่างลาก: จำกัดช่วง [-clampPx, 0]
                val base = if (isClamped(vh)) dX - clampPx else dX
                val tx = base.coerceIn(-clampPx.toFloat(), 0f)
                v.translationX = tx

                // ปล่อยนิ้ว: ตัดสินใจ "ค้าง/ปิด" แล้ว SNAP ไปตำแหน่งสุดท้าย
                if (!isCurrentlyActive) {
                    if (!isClamped(vh) && tx <= -clampPx / 2f) {
                        setClamped(vh, true)
                        v.translationX = -clampPx.toFloat()
                    } else if (isClamped(vh) && tx > -clampPx / 2f) {
                        setClamped(vh, false)
                        v.translationX = 0f
                    } else {
                        v.translationX = if (isClamped(vh)) -clampPx.toFloat() else 0f
                    }
                }

                super.onChildDraw(c, rv, vh, dX, dY, actionState, isCurrentlyActive)
            }

            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                // ย้ำตำแหน่งสุดท้ายหลัง animation
                vh.itemView.translationX = if (isClamped(vh)) -clampPx.toFloat() else 0f
            }
        }

        ItemTouchHelper(swipe).attachToRecyclerView(rv)

    }

    private fun loadHistoryFromFirebase(etSearch: EditText, emptyView: TextView) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        db.collection("users")
            .document(uid)
            .collection("history") // เปลี่ยนชื่อ collection ให้ตรงของจริง
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) return@addSnapshotListener

                allItems = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(ExerciseEntity::class.java)?.apply {
                        firestoreId = doc.id          // ✅ ผูก doc.id เข้า field
                    }
                }

                val q = etSearch.text?.toString().orEmpty()
                applyFilter(q, emptyView)
            }
    }

    private fun deleteHistory(item: ExerciseEntity) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (item.firestoreId.isBlank()) return

        db.collection("users")
            .document(uid)
            .collection("history")
            .document(item.firestoreId)
            .delete()
    }


    private fun applyFilter(query: String, emptyView: TextView) {
        val filtered = if (query.isBlank()) {
            allItems
        } else {
            allItems.filter { item ->
                item.description.contains(query, ignoreCase = true)
            }
        }

        adapter.setItems(filtered)       // ✅ ตอนนี้จะไปเรียก submitList()

        emptyView.isVisible = filtered.isEmpty()
    }


}
