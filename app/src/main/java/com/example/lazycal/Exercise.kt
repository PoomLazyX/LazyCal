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
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class ExerciseActivity : AppCompatActivity() {

    private lateinit var vm: ExerciseViewModel
    private lateinit var adapter: HistoryAdapter
    // Store all items for filtering
    private var allItems: List<ExerciseEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_exercise)
        val etSearch = findViewById<EditText>(R.id.searchExercise)
        vm = ViewModelProvider(this)[ExerciseViewModel::class.java]

        // RecyclerView
        adapter = HistoryAdapter()
        val rv = findViewById<RecyclerView>(R.id.rvHistory)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        val emptyView = findViewById<TextView>(R.id.tvEmpty)

        // Observe list from Room -> store in allItems and apply current filter
        vm.history.observe(this) { list ->
            allItems = list ?: emptyList()
            applyFilter(etSearch.text?.toString().orEmpty(), emptyView)
        }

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
                adapter.setQuery(q)
                applyFilter(q, emptyView)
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
                    // จังหวะแรก: แค่เปิดปุ่มค้าง → ยกเลิกการลบ
                    setClamped(vh, true)
                    adapter.notifyItemChanged(pos) // reset สถานะ "ถูกลบ" ของ ITH
                    return
                }

                // จังหวะที่สอง: ลบจริง
                val item = adapter.getItemAt(pos)
                vm.delete(item)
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

    private fun applyFilter(query: String, emptyView: TextView) {
        val filteredList = if (query.isBlank()) {
            allItems
        } else {
            allItems.filter { it.description.contains(query, ignoreCase = true) }
        }
        adapter.submitList(filteredList)
        emptyView.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
    }
}
