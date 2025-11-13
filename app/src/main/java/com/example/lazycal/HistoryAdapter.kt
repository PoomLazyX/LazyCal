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
                o.firestoreId == n.firestoreId     // 👈 ใช้ id จาก Firestore

            override fun areContentsTheSame(o: ExerciseEntity, n: ExerciseEntity) = o == n
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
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

    fun getItemAt(position: Int): ExerciseEntity = currentList[position]
}
