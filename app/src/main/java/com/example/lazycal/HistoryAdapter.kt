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
import java.util.*

/** แถวใน RecyclerView มีได้ 2 แบบ: หัววัน / exercise */
sealed class HistoryRow {
    data class DayHeader(val dateKey: String) : HistoryRow()
    data class ExerciseItem(val entity: ExerciseEntity) : HistoryRow()
}

class HistoryAdapter :
    ListAdapter<HistoryRow, RecyclerView.ViewHolder>(DIFF) {

    private var query: String = ""

    fun setQuery(q: String) {
        query = q.trim()
        notifyDataSetChanged()
    }

    companion object {
        private const val VIEW_HEADER = 0
        private const val VIEW_EXERCISE = 1

        private val DIFF = object : DiffUtil.ItemCallback<HistoryRow>() {
            override fun areItemsTheSame(o: HistoryRow, n: HistoryRow): Boolean {
                return when {
                    o is HistoryRow.DayHeader && n is HistoryRow.DayHeader ->
                        o.dateKey == n.dateKey
                    o is HistoryRow.ExerciseItem && n is HistoryRow.ExerciseItem ->
                        o.entity.firestoreId == n.entity.firestoreId
                    else -> false
                }
            }

            override fun areContentsTheSame(o: HistoryRow, n: HistoryRow): Boolean = o == n
        }
    }

    /** ViewHolder สำหรับหัววัน */
    class DayVH(v: View) : RecyclerView.ViewHolder(v) {
        val tvDateHeader: TextView = v.findViewById(R.id.tvDateHeader)
    }

    /** ViewHolder สำหรับการ์ด exercise */
    class ExerciseVH(v: View) : RecyclerView.ViewHolder(v) {
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val tvSub: TextView = v.findViewById(R.id.tvSub)
    }

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is HistoryRow.DayHeader -> VIEW_HEADER
            is HistoryRow.ExerciseItem -> VIEW_EXERCISE
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_HEADER -> {
                val v = inflater.inflate(R.layout.item_history_header, parent, false)
                DayVH(v)
            }
            else -> {
                val v = inflater.inflate(R.layout.item_history, parent, false)
                ExerciseVH(v)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is HistoryRow.DayHeader -> bindHeader(holder as DayVH, row)
            is HistoryRow.ExerciseItem -> bindExercise(holder as ExerciseVH, row.entity)
        }
    }

    private fun bindHeader(h: DayVH, row: HistoryRow.DayHeader) {
        h.tvDateHeader.text = formatDateHeader(row.dateKey)
    }

    private fun bindExercise(h: ExerciseVH, item: ExerciseEntity) {
        val title = item.description.ifBlank { "Exercise" }
        if (query.isBlank()) {
            h.tvTitle.text = title
        } else {
            val start = title.lowercase().indexOf(query.lowercase())
            if (start >= 0) {
                val span = SpannableString(title)
                val color = ContextCompat.getColor(
                    h.itemView.context,
                    R.color.textPrimary
                )
                span.setSpan(
                    StyleSpan(android.graphics.Typeface.BOLD),
                    start,
                    start + query.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                span.setSpan(
                    ForegroundColorSpan(color),
                    start,
                    start + query.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                h.tvTitle.text = span
            } else {
                h.tvTitle.text = title
            }
        }

        val timeStr = DateFormat.getTimeInstance(DateFormat.SHORT)
            .format(Date(item.startTimeMillis))
        h.tvSub.text = "$timeStr • ${item.minutes} min • ${item.calories} kcal"
    }

    private fun formatDateHeader(dateKey: String): String {
        return try {
            // dateKey: dd-MM-yyyy
            val parts = dateKey.split("-")
            val d = parts[0].toInt()
            val m = parts[1].toInt()
            val y = parts[2].toInt()

            val cal = Calendar.getInstance()
            cal.set(y, m - 1, d)

            val days = arrayOf("อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส.")
            val dow = days[cal.get(Calendar.DAY_OF_WEEK) - 1]

            val months = arrayOf(
                "",
                "มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน",
                "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม"
            )
            val monthName = months[m]
            val beYear = y + 543

            "$dow $d $monthName $beYear"
        } catch (_: Exception) {
            dateKey
        }
    }

    /** ใช้ตอนลบ: ถ้าตำแหน่งนั้นเป็น exercise ก็คืนค่าออกมา ถ้าเป็น header จะได้ null */
    fun getExerciseAt(position: Int): ExerciseEntity? {
        val row = currentList.getOrNull(position) ?: return null
        return (row as? HistoryRow.ExerciseItem)?.entity
    }
}
