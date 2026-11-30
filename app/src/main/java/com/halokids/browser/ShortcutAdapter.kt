package com.halokids.browser

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ShortcutAdapter(
    private var items: List<ShortcutItem>,
    private val onClick: (ShortcutItem) -> Unit,
    private val onLongClick: (Int, ShortcutItem) -> Unit
) : RecyclerView.Adapter<ShortcutAdapter.ShortcutViewHolder>() {

    private val badgeColors = listOf(
        "#0D9488",
        "#EA580C",
        "#2563EB",
        "#7C3AED",
        "#DB2777",
        "#059669"
    )

    inner class ShortcutViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textViews: List<TextView> = collectTextViews(itemView)
        val badgeView: TextView? = textViews.firstOrNull()
        val titleView: TextView? = textViews.getOrNull(1) ?: textViews.firstOrNull()

        private fun collectTextViews(root: View): List<TextView> {
            val result = mutableListOf<TextView>()
            if (root is TextView) {
                result.add(root)
            } else if (root is ViewGroup) {
                for (i in 0 until root.childCount) {
                    result.addAll(collectTextViews(root.getChildAt(i)))
                }
            }
            return result
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShortcutViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_shortcut, parent, false)
        return ShortcutViewHolder(view)
    }

    @Suppress("DEPRECATION")
    override fun onBindViewHolder(holder: ShortcutViewHolder, position: Int) {
        val item = items[position]
        val cleanName = item.name.trim()
        val badgeText = if (cleanName.length >= 2) {
            cleanName.take(2).uppercase()
        } else {
            cleanName.uppercase()
        }

        holder.badgeView?.apply {
            text = badgeText
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(badgeColors[position % badgeColors.size]))
            }
        }

        if (holder.titleView !== holder.badgeView) {
            holder.titleView?.text = cleanName
        }

        holder.itemView.setOnClickListener { onClick(item) }
        holder.itemView.setOnLongClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos != RecyclerView.NO_POSITION && currentPos < items.size) {
                onLongClick(currentPos, items[currentPos])
            }
            true
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateItems(newItems: List<ShortcutItem>) {
        items = newItems.toList()
        notifyDataSetChanged()
    }
}
