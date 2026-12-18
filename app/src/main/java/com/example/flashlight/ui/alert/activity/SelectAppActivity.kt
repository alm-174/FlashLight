package com.example.flashlight.ui.alert.activity

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ui.VerticalSpaceItemDecoration
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.ItemSelectableRowBinding
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.example.flashlight.databinding.ActivitySelectAppBinding
import kotlinx.coroutines.flow.combine
import com.example.flashlight.ui.alert.util.AlertStore

data class InstalledApp(val packageName: String, val label: String, val icon: Drawable)

@HiltViewModel
class SelectAppViewModel @Inject constructor(
    private val store: AlertStore,
    @ApplicationContext private val appContext: Context
) : ViewModel() {
    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    private val _selected = MutableStateFlow<Set<String>>(emptySet())  // lựa chọn tạm
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()

    init {
        viewModelScope.launch {
            _selected.value = store.current().selectedApps
            _apps.value = loadLaunchableApps()
        }
    }

    private suspend fun loadLaunchableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != appContext.packageName }
            .map { InstalledApp(it.packageName, pm.getApplicationLabel(it).toString(), pm.getApplicationIcon(it)) }
            .sortedBy { it.label.lowercase() }
    }

    fun toggle(packageName: String) {
        _selected.value = _selected.value.let { if (packageName in it) it - packageName else it + packageName }
    }

    fun toggleAll() {
        val all = _apps.value.orEmpty().map { it.packageName }.toSet()
        _selected.value = if (_selected.value.containsAll(all)) emptySet() else all
    }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val chosen = _selected.value
        store.update { it.copy(selectedApps = chosen) }
        onDone()
    }
}

@AndroidEntryPoint
class SelectAppActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySelectAppBinding
    private val viewModel: SelectAppViewModel by viewModels()
    private val firstApps = AppAdapter { viewModel.toggle(it) }
    private val remainingApps = AppAdapter { viewModel.toggle(it) }
    private val adRow = SelectAppAdRowAdapter(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivitySelectAppBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootSelectApp.fitSystemBars()

        binding.header.tvTitle.setText(R.string.alert_select_app)
        binding.header.btnBack.setOnClickListener { finish() }
        binding.header.tvAction.isVisible = true
        binding.header.tvAction.setText(R.string.alert_select_all)
        binding.header.tvAction.setOnClickListener { viewModel.toggleAll() }
        binding.btnDone.setOnClickListener { viewModel.save { finish() } }

        binding.rvApps.layoutManager = LinearLayoutManager(this)
        if (binding.rvApps.itemDecorationCount == 0) {
            val spacePx = resources.getDimensionPixelSize(R.dimen.list_item_gap)
            binding.rvApps.addItemDecoration(VerticalSpaceItemDecoration(spacePx))
        }
        binding.rvApps.adapter = ConcatAdapter(firstApps, adRow, remainingApps)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.apps.combine(viewModel.selected) { apps, sel -> apps to sel }
                    .collect { (apps, selected) ->
                        binding.progress.isVisible = apps == null
                        binding.btnDone.isVisible = apps != null && selected.isNotEmpty()
                        val rows = apps.orEmpty().map { it to (it.packageName in selected) }
                        val showAd = rows.size >= 4 && AdsInitializer.isReady &&
                            AdConfig.canRequest(
                                this@SelectAppActivity, AdPlacement.NATIVE_CARD_SELECT_APP,
                            )

                        if (!showAd) adRow.setVisible(false)
                        firstApps.submitList(rows.take(4)) {
                            adRow.setVisible(showAd)
                        }
                        remainingApps.submitList(rows.drop(4))
                    }
            }
        }
    }
}


private class SelectAppAdRowAdapter(
    private val activity: AppCompatActivity,
) : RecyclerView.Adapter<SelectAppAdRowAdapter.Holder>() {

    private var visible = false

    fun setVisible(value: Boolean) {
        if (visible == value) return
        visible = value
        if (value) notifyItemInserted(0) else notifyItemRemoved(0)
    }

    override fun getItemCount(): Int = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val container = FrameLayout(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        return Holder(container)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        NativeAdsUtils.bind(activity, AdPlacement.NATIVE_CARD_SELECT_APP, holder.container)
    }

    override fun onViewRecycled(holder: Holder) {
        NativeAdsUtils.unbind(holder.container)
        super.onViewRecycled(holder)
    }

    class Holder(val container: FrameLayout) : RecyclerView.ViewHolder(container)
}

private class AppAdapter(
    private val onToggle: (String) -> Unit
) : ListAdapter<Pair<InstalledApp, Boolean>, AppAdapter.VH>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemSelectableRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        binding.ivCheck.setImageResource(R.drawable.selector_check_icon_primary)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (app, selected) = getItem(position)
        holder.b.ivIcon.setImageDrawable(app.icon)
        holder.b.tvName.text = app.label
        holder.itemView.isSelected = selected
        holder.b.root.setOnClickListener { onToggle(app.packageName) }
    }

    class VH(val b: ItemSelectableRowBinding) : RecyclerView.ViewHolder(b.root)

    private object Diff : DiffUtil.ItemCallback<Pair<InstalledApp, Boolean>>() {
        override fun areItemsTheSame(o: Pair<InstalledApp, Boolean>, n: Pair<InstalledApp, Boolean>) =
            o.first.packageName == n.first.packageName
        override fun areContentsTheSame(o: Pair<InstalledApp, Boolean>, n: Pair<InstalledApp, Boolean>) =
            o.second == n.second && o.first.label == n.first.label
    }
}