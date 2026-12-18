package com.example.flashlight.ui.edge.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.databinding.ItemEdgeCategoryBinding
import com.example.flashlight.databinding.ItemEdgeIconBinding
import com.example.flashlight.ui.edge.model.EdgeIconCategory

// Dùng chung cho 2 adapter dưới: so sánh theo "key" (first), đổi UI theo cờ chọn (second).
private class PairDiff<T> : DiffUtil.ItemCallback<Pair<T, Boolean>>() {
    override fun areItemsTheSame(o: Pair<T, Boolean>, n: Pair<T, Boolean>) = o.first == n.first
    override fun areContentsTheSame(o: Pair<T, Boolean>, n: Pair<T, Boolean>) = o == n
}

class EdgeCategoryAdapter(
    private val onClick: (EdgeIconCategory) -> Unit
) : ListAdapter<Pair<EdgeIconCategory, Boolean>, EdgeCategoryAdapter.VH>(PairDiff()) {

    // Luôn hiển thị đủ tất cả danh mục, chỉ "selected" được bôi nổi.
    fun submit(selected: EdgeIconCategory) {
        submitList(EdgeIconCategory.values().map { it to (it == selected) })
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemEdgeCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false).root)

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (category, selected) = getItem(position)
        holder.chip.setText(category.titleRes)
        holder.chip.isSelected = selected
        holder.chip.setOnClickListener { onClick(category) }
    }

    class VH(val chip: TextView) : RecyclerView.ViewHolder(chip)
}

class EdgeIconAdapter(
    private val onClick: (Int) -> Unit
) : ListAdapter<Pair<Int, Boolean>, EdgeIconAdapter.VH>(PairDiff()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemEdgeIconBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (iconId, selected) = getItem(position)
        val b = holder.binding

        b.ivIcon.setImageResource(iconId)
        b.ivIcon.isSelected = selected

        b.ivIcon.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
            onClick(getItem(pos).first)
        }
    }

    class VH(val binding: ItemEdgeIconBinding) : RecyclerView.ViewHolder(binding.root)
}
