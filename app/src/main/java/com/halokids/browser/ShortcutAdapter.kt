package com.halokids.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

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

    private val executor = Executors.newFixedThreadPool(3)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val faviconCache = ConcurrentHashMap<String, Bitmap>()

    inner class ShortcutViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivFavicon: ImageView = itemView.findViewById(R.id.ivShortcutFavicon)
        val tvBadge: TextView = itemView.findViewById(R.id.tvShortcutBadge)
        val tvTitle: TextView = itemView.findViewById(R.id.tvShortcutTitle)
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

        holder.tvTitle.text = cleanName
        holder.tvBadge.text = badgeText
        holder.tvBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(badgeColors[position % badgeColors.size]))
        }

        holder.itemView.setOnClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos != RecyclerView.NO_POSITION && currentPos < items.size) {
                onClick(items[currentPos])
            } else {
                onClick(item)
            }
        }

        holder.itemView.setOnLongClickListener {
            val currentPos = holder.adapterPosition
            if (currentPos != RecyclerView.NO_POSITION && currentPos < items.size) {
                onLongClick(currentPos, items[currentPos])
            }
            true
        }

        val isLearningApp = item.url.contains("lecoinapprentissage.netlify.app", ignoreCase = true) ||
            cleanName.equals("Le coin d'apprentissage", ignoreCase = true)

        if (isLearningApp) {
            holder.ivFavicon.setImageResource(R.drawable.ic_coin_apprentissage)
            holder.ivFavicon.visibility = View.VISIBLE
            holder.tvBadge.visibility = View.GONE
            return
        }

        val host = extractHost(item.url)
        val cachedBitmap = if (host != null) faviconCache[host] else null

        if (cachedBitmap != null) {
            holder.ivFavicon.setImageBitmap(cachedBitmap)
            holder.ivFavicon.visibility = View.VISIBLE
            holder.tvBadge.visibility = View.GONE
        } else {
            holder.ivFavicon.visibility = View.GONE
            holder.tvBadge.visibility = View.VISIBLE
            if (host != null) {
                loadFaviconAsync(holder, host, item.url)
            }
        }
    }

    private fun extractHost(rawUrl: String): String? {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        return Uri.parse(normalized).host?.lowercase()?.takeIf { it.isNotBlank() }
    }

    @Suppress("DEPRECATION")
    private fun loadFaviconAsync(holder: ShortcutViewHolder, host: String, originalUrl: String) {
        executor.execute {
            val bmp = fetchFaviconBitmap(host)
            if (bmp != null) {
                faviconCache[host] = bmp
                mainHandler.post {
                    val pos = holder.adapterPosition
                    if (pos != RecyclerView.NO_POSITION && pos < items.size && items[pos].url == originalUrl) {
                        holder.ivFavicon.setImageBitmap(bmp)
                        holder.ivFavicon.visibility = View.VISIBLE
                        holder.tvBadge.visibility = View.GONE
                    }
                }
            }
        }
    }

    private fun fetchFaviconBitmap(host: String): Bitmap? {
        val candidateUrls = listOf(
            "https://www.google.com/s2/favicons?domain=$host&sz=128",
            "https://$host/favicon.ico"
        )
        for (candidate in candidateUrls) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(candidate).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 3500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    connection.inputStream.use { stream ->
                        val bitmap = BitmapFactory.decodeStream(stream)
                        if (bitmap != null && bitmap.width > 1 && bitmap.height > 1) {
                            return bitmap
                        }
                    }
                }
            } catch (_: Exception) {
                // Tente l'URL suivante
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    override fun getItemCount(): Int = items.size

    fun updateItems(newItems: List<ShortcutItem>) {
        items = newItems.toList()
        notifyDataSetChanged()
    }
}
