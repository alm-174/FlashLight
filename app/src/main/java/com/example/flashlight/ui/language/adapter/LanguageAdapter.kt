package com.example.flashlight.ui.language.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.core.ui.startHandPulse
import com.example.flashlight.core.ui.stopHandPulse
import com.example.flashlight.databinding.ItemSelectableRowBinding
import com.example.flashlight.ui.language.viewmodel.LanguageOption

class LanguageAdapter(
    private val items: List<LanguageOption>,
    private val onSelect: (LanguageOption) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.VH>() {

    private var selectedCode: String? = null

    fun setSelectedCode(code: String?) {
        selectedCode = code
        notifyDataSetChanged()
    }

    var handPosition: Int = RecyclerView.NO_POSITION
        set(value) {
            if (field == value) return
            val old = field
            field = value
            if (old != RecyclerView.NO_POSITION) notifyItemChanged(old, PAYLOAD_HAND)
            if (value != RecyclerView.NO_POSITION) notifyItemChanged(value, PAYLOAD_HAND)
        }

    fun positionOf(code: String): Int = items.indexOfFirst { it.code == code }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemSelectableRowBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.binding.ivIcon.setImageResource(item.flagRes)
        holder.binding.tvName.text = item.displayName
        holder.itemView.isSelected = (item.code == selectedCode)
        holder.itemView.setOnClickListener { onSelect(item) }
        bindHand(holder, position)
    }

    // Payload: chỉ cập nhật bàn tay, không cross-fade lại cả hàng.
    override fun onBindViewHolder(holder: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_HAND)) bindHand(holder, position)
        else super.onBindViewHolder(holder, position, payloads)
    }

    private fun bindHand(holder: VH, position: Int) {
        val hand = holder.binding.ivHand
        if (position == handPosition) hand.startHandPulse() else hand.stopHandPulse()
    }

    override fun onViewRecycled(holder: VH) {
        holder.binding.ivHand.stopHandPulse()
        super.onViewRecycled(holder)
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemSelectableRowBinding) : RecyclerView.ViewHolder(binding.root)

    private companion object {
        const val PAYLOAD_HAND = "hand"
    }
}