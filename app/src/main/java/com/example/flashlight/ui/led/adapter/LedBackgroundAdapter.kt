package com.example.flashlight.ui.led.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.R
import com.example.flashlight.databinding.ItemLedBackgroundBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.example.flashlight.ui.led.util.LedBackgrounds

/** Hàng ảnh nền: [+] [ảnh] [ảnh] ... cuộn ngang. path = null là ô "+". */
data class BackgroundItem(val path: String?, val selected: Boolean)

class LedBackgroundAdapter(
    private val scope: CoroutineScope,
    private val onAddClick: () -> Unit,
    private val onSelect: (String) -> Unit
) : ListAdapter<BackgroundItem, LedBackgroundAdapter.VH>(Diff) {

    fun submit(paths: List<String>, selected: String?) {
        submitList(listOf(BackgroundItem(null, false)) + paths.map { BackgroundItem(it, it == selected) })
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        ItemLedBackgroundBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemLedBackgroundBinding) : RecyclerView.ViewHolder(b.root) {
        private var loadJob: Job? = null

        fun bind(item: BackgroundItem) {
            loadJob?.cancel()   // ô được tái sử dụng → hủy lần tải ảnh cũ để ảnh không bị nhầm ô
            val res = b.root.resources
            val isAdd = item.path == null
            b.root.updateLayoutParams {
                width = res.getDimensionPixelSize(if (isAdd) R.dimen.led_bg_add_width else R.dimen.led_bg_item_width)
            }
            b.ivAdd.isVisible = isAdd
            b.ivImage.isVisible = !isAdd
            b.root.isSelected = item.selected
            b.root.setBackgroundResource(if (isAdd) R.drawable.bg_ft_media_add else 0)
            b.vBorder.isVisible = !isAdd

            if (isAdd) {
                b.root.contentDescription = res.getString(R.string.led_add_background)
                b.root.setOnClickListener { onAddClick() }
            } else {
                b.ivImage.setImageDrawable(null)
                b.root.setOnClickListener { onSelect(item.path!!) }
                loadJob = scope.launch {
                    val bmp = LedBackgrounds.decode(b.root.context, item.path!!, res.getDimensionPixelSize(R.dimen.led_bg_item_width))
                    b.ivImage.setImageBitmap(bmp)
                }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<BackgroundItem>() {
        override fun areItemsTheSame(o: BackgroundItem, n: BackgroundItem) = o.path == n.path
        override fun areContentsTheSame(o: BackgroundItem, n: BackgroundItem) = o == n
    }
}
