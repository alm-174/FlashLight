package com.example.flashlight.ui.edge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.flashlight.core.data.PrefsStore
import com.example.flashlight.core.data.decodeColors
import com.example.flashlight.core.data.encodeColors
import com.example.flashlight.core.ui.DefaultPalette
import androidx.datastore.preferences.core.Preferences
import javax.inject.Inject
import javax.inject.Singleton


enum class RunStyle { NONE, ROTATION, RUN, R_RUN, CRAWLER, R_CRAWLER, SNAKE, R_SNAKE }

/** Kiểu tai thỏ/camera trên màn hình để viền ôm theo. */
enum class NotchStyle { FULL, WATER, HOLE, PILL }


enum class DisplayMode { HOME, LOCK, OVERLAY }

data class EdgeConfig(
    val enabled: Boolean = false,
    val colors: List<Int> = DefaultPalette.colors,   // các màu chạy dọc viền, tối thiểu 1
    val icon: String? = null,                        // tên drawable icon rải dọc viền (vd "ic_butterfly"); null = không có icon
    val runStyle: RunStyle = RunStyle.NONE,
    val topRadius: Int = 40,                         // bo góc trên (dp)
    val bottomRadius: Int = 40,                      // bo góc dưới (dp)
    val width: Int = 6,                              // độ dày viền (dp)
    val colorSpeed: Int = 5,                         // 1..10
    val notch: NotchStyle = NotchStyle.FULL,
    val displayMode: DisplayMode = DisplayMode.OVERLAY
) {
    companion object {
        const val MAX_COLORS = 9
        const val MAX_RADIUS = 80
        const val MIN_WIDTH = 2
        const val MAX_WIDTH = 20
    }
}

@Singleton
class EdgeStore @Inject constructor(
    dataStore: DataStore<Preferences>
) : PrefsStore<EdgeConfig>(dataStore) {

    override fun read(prefs: Preferences) = EdgeConfig(
        enabled = prefs[ENABLED] ?: false,
        colors = prefs[COLORS]?.decodeColors()?.take(EdgeConfig.MAX_COLORS)?.takeIf { it.isNotEmpty() } ?: DefaultPalette.colors,
        icon = prefs[ICON]?.takeIf { it.isNotEmpty() },
        runStyle = enumOr(prefs[RUN], RunStyle.NONE),
        topRadius = prefs[TOP] ?: 40,
        bottomRadius = prefs[BOTTOM] ?: 40,
        width = prefs[WIDTH] ?: 6,
        colorSpeed = prefs[SPEED] ?: 5,
        notch = enumOr(prefs[NOTCH], NotchStyle.FULL),
        displayMode = enumOr(prefs[MODE], DisplayMode.OVERLAY)
    )

    override fun write(prefs: MutablePreferences, value: EdgeConfig) {
        prefs[ENABLED] = value.enabled
        prefs[COLORS] = value.colors.encodeColors()
        prefs[ICON] = value.icon.orEmpty()
        prefs[RUN] = value.runStyle.name
        prefs[TOP] = value.topRadius
        prefs[BOTTOM] = value.bottomRadius
        prefs[WIDTH] = value.width
        prefs[SPEED] = value.colorSpeed
        prefs[NOTCH] = value.notch.name
        prefs[MODE] = value.displayMode.name
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private companion object {
        val ENABLED = booleanPreferencesKey("edge_enabled")
        val COLORS = stringPreferencesKey("edge_colors")
        val ICON = stringPreferencesKey("edge_icon")
        val RUN = stringPreferencesKey("edge_run_style")
        val TOP = intPreferencesKey("edge_top_radius")
        val BOTTOM = intPreferencesKey("edge_bottom_radius")
        val WIDTH = intPreferencesKey("edge_width")
        val SPEED = intPreferencesKey("edge_color_speed")
        val NOTCH = stringPreferencesKey("edge_notch")
        val MODE = stringPreferencesKey("edge_display_mode")
    }
}