package com.halokids.browser

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ShortcutAdapter(
    private var items: List<ShortcutItem>,
    private val onClick: (ShortcutItem) -> Unit,
    private val onLongClick: (Int, ShortcutItem) -> Unit
) : RecyclerView.Adapter<ShortcutAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvBadge: TextView = view.findViewById(R.id.tvShortcutBadge)
        val tvTitle: TextView = view.findViewById(R.id.tvShortcutTitle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_shortcut, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.tvTitle.text = item.name
        val lowerName = item.name.lowercase()
        val label = when {
            item.iconType == "cartoon" || lowerName.contains("dessin") || lowerName.contains("anime") || lowerName.contains("kids") -> "TV"
            item.iconType == "school" || lowerName.contains("lumni") || lowerName.contains("vikidia") || lowerName.contains("ecole") -> "ED"
            else -> item.name.take(2).uppercase().ifEmpty { "HK" }
        }
        holder.tvBadge.text = label
        holder.itemView.setOnClickListener { onClick(item) }
        holder.itemView.setOnLongClickListener {
            onLongClick(position, item)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateItems(newItems: List<ShortcutItem>) {
        items = newItems
        notifyDataSetChanged()
    }
}
