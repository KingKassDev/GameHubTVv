package com.kaique.gamehubtv

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class GameAdapter(private val games: List<Game>, private val click: (Game) -> Unit) :
    RecyclerView.Adapter<GameAdapter.Holder>() {
    class Holder(val box: LinearLayout, val cover: ImageView, val title: TextView, val system: TextView) :
        RecyclerView.ViewHolder(box)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val ctx = parent.context
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            isFocusable = true
            isFocusableInTouchMode = true
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF1B2432.toInt()); cornerRadius = 14f
            }
            setOnFocusChangeListener { v, focused ->
                v.scaleX = if (focused) 1.06f else 1f
                v.scaleY = if (focused) 1.06f else 1f
                v.elevation = if (focused) 12f else 2f
            }
        }
        val cover = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 180)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF28384D.toInt())
        }
        val title = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 15f; maxLines = 2; setPadding(4, 8, 4, 2) }
        val system = TextView(ctx).apply { setTextColor(0xFF9EB1C9.toInt()); textSize = 12f; setPadding(4, 2, 4, 6) }
        box.addView(cover); box.addView(title); box.addView(system)
        return Holder(box, cover, title, system)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val game = games[position]
        holder.title.text = game.title
        holder.system.text = game.system
        if (game.coverUrl != null) Glide.with(holder.cover).load(game.coverUrl).into(holder.cover)
        else holder.cover.setImageDrawable(null)
        holder.box.setOnClickListener { click(game) }
    }
    override fun getItemCount() = games.size
}
