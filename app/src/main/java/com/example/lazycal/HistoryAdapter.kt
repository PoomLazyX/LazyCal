package com.example.lazycal

import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.DateFormat
import java.util.Date

class HistoryAdapter :
    ListAdapter<ExerciseEntity, HistoryAdapter.VH>(DIFF) {

    private var query: String = ""

    fun setQuery(q: String) {
        query = q.trim()
        notifyDataSetChanged()
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ExerciseEntity>() {
            override fun areItemsTheSame(o: ExerciseEntity, n: ExerciseEntity) =
                o.firestoreId == n.firestoreId

            override fun areContentsTheSame(o: ExerciseEntity, n: ExerciseEntity) = o == n
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvDateHeader: TextView = v.findViewById(R.id.tvDateHeader)
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val tvSub: TextView = v.findViewById(R.id.tvSub)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = getItem(position)

        // -----------------------
        // ⭐ 1) แสดงหัววัน (Day Header)
        // -----------------------
        val currentDate = item.dateKey
        val previousDate = if (position > 0) getItem(position - 1).dateKey else null

        if (position == 0 || currentDate != previousDate) {
            h.tvDateHeader.visibility = View.VISIBLE
            h.tvDateHeader.text = formatDateHeader(currentDate)
        } else {
            h.tvDateHeader.visibility = View.GONE
        }

        // -----------------------
        // ⭐ 2) Title + highlight
        // -----------------------
        val title = item.description.ifBlank { "Exercise" }
        if (query.isBlank()) {
            h.tvTitle.text = title
        } else {
            val start = title.lowercase().indexOf(query.lowercase())
            if (start >= 0) {
                val span = SpannableString(title)
                val color = ContextCompat.getColor(
                    h.itemView.context, R.color.textPrimary
                )
                span.setSpan(
                    StyleSpan(android.graphics.Typeface.BOLD),
                    start, start + query.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                span.setSpan(
                    ForegroundColorSpan(color),
                    start, start + query.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                h.tvTitle.text = span
            } else {
                h.tvTitle.text = title
            }
        }

        // -----------------------
        // ⭐ 3) เวลา / นาที / kcal เดิม
        // -----------------------
        val timeStr = DateFormat.getTimeInstance(DateFormat.SHORT)
            .format(Date(item.startTimeMillis))
        h.tvSub.text = "$timeStr • ${item.minutes} min • ${item.calories} kcal"
    }

    private fun formatDateHeader(dateKey: String): String {
        return try {
            // dateKey รูปแบบ dd-MM-yyyy
            val parts = dateKey.split("-")
            val d = parts[0].toInt()
            val m = parts[1].toInt()
            val y = parts[2].toInt()

            val cal = java.util.Calendar.getInstance()
            cal.set(y, m - 1, d)

            // ชื่อวันแบบย่อ + จุด
            val days = arrayOf("อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส.")
            val dow = days[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]

            // ชื่อเดือนภาษาไทยแบบเต็ม
            val months = arrayOf(
                "", // index 0 ไม่ใช้
                "มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน",
                "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม"
            )
            val monthName = months[m]

            val beYear = y + 543  // แปลงเป็น พ.ศ.

            "$dow $d $monthName $beYear"
        } catch (_: Exception) {
            dateKey   // ถ้า parse พลาดก็โชว์แบบเดิมไปก่อน
        }
    }


    fun getItemAt(position: Int): ExerciseEntity = currentList[position]
}
