package com.example.flashlight.core.ui

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.R
import com.example.flashlight.databinding.ItemColorSwatchBinding

object DefaultPalette {
    val colors: List<Int> = listOf(
        0xFF4FC3F7.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(),
        0xFF81C784.toInt(), 0xFFBA68C8.toInt(), 0xFFE57373.toInt()
    )
}


sealed interface PaletteItem {
    data object Add : PaletteItem
    data class Swatch(val color: Int, val selected: Boolean, val deletable: Boolean) : PaletteItem
}

class ColorPaletteAdapter(
    @DrawableRes private val addIcon: Int = R.drawable.ic_palette,
    @ColorRes private val addIconTint: Int = R.color.primary,
    private val onAddClick: () -> Unit,
    private val onColorClick: (Int) -> Unit,
    private val onDeleteClick: ((Int) -> Unit)? = null
) : ListAdapter<PaletteItem, ColorPaletteAdapter.SwatchViewHolder>(Diff) {

    fun submit(colors: List<Int>, selected: Int?, showAdd: Boolean = true, deletable: Boolean = false) {
        val items = buildList {
            if (showAdd) add(PaletteItem.Add)
            colors.forEach { add(PaletteItem.Swatch(it, it == selected, deletable)) }
        }
        submitList(items)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = SwatchViewHolder(
        ItemColorSwatchBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: SwatchViewHolder, position: Int) = holder.bind(getItem(position))

    inner class SwatchViewHolder(private val b: ItemColorSwatchBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(item: PaletteItem) {
            val ctx = b.root.context
            val circle = GradientDrawable().apply { shape = GradientDrawable.OVAL }
            when (item) {
                PaletteItem.Add -> {
                    circle.setColor(ContextCompat.getColor(ctx, R.color.stroke))
                    b.ivIcon.setImageResource(addIcon)
                    ImageViewCompat.setImageTintList(
                        b.ivIcon,
                        ColorStateList.valueOf(ContextCompat.getColor(ctx, addIconTint))
                    )
                    b.ivIcon.isVisible = true
                    b.ivDelete.isVisible = false
                    b.swatch.contentDescription = ctx.getString(R.string.ft_add_color)
                    b.swatch.setOnClickListener { onAddClick() }
                }
                is PaletteItem.Swatch -> {
                    circle.setColor(item.color)
                    if (item.selected) {
                        circle.setStroke(
                            ctx.dpToPx(2f).toInt(),
                            ContextCompat.getColor(ctx, R.color.primary)
                        )
                    }
                    b.ivIcon.isVisible = false
                    b.ivDelete.isVisible = item.deletable
                    b.swatch.contentDescription = String.format("#%06X", 0xFFFFFF and item.color)
                    b.swatch.setOnClickListener { onColorClick(item.color) }
                    b.ivDelete.setOnClickListener { onDeleteClick?.invoke(item.color) }
                }
            }
            b.swatch.background = circle
            b.swatch.clipToOutline = true
        }
    }

    private object Diff : DiffUtil.ItemCallback<PaletteItem>() {
        override fun areItemsTheSame(old: PaletteItem, new: PaletteItem) = when {
            old is PaletteItem.Add && new is PaletteItem.Add -> true
            old is PaletteItem.Swatch && new is PaletteItem.Swatch -> old.color == new.color
            else -> false
        }

        override fun areContentsTheSame(old: PaletteItem, new: PaletteItem) = old == new
    }
}

fun RecyclerView.setupPalette(adapter: ColorPaletteAdapter) {
    layoutManager = GridLayoutManager(context, 5)
    itemAnimator = null              // tắt hiệu ứng nhấp nháy khi đổi màu chọn
    isNestedScrollingEnabled = false
    this.adapter = adapter
}