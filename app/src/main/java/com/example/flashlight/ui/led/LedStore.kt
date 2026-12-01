package com.example.flashlight.ui.led

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.flashlight.core.data.PrefsStore
import com.example.flashlight.core.data.decodeColors
import com.example.flashlight.core.data.encodeColors
import javax.inject.Inject
import javax.inject.Singleton

/** Hướng chữ chạy – đúng thứ tự 4 ô trong Figma: → ← ↓ ↑ */
enum class LedDirection { RIGHT, LEFT, DOWN, UP }

/** Hiệu ứng – đúng thứ tự chip trong Figma. */
enum class LedEffect { GLOW, BLINK, NEON, FADE }

data class LedConfig(
    val text: String = DEFAULT_TEXT,
    /** Cỡ chữ khi phát toàn màn hình (sp). Figma ghi "64px". */
    val fontSize: Int = 64,
    /** Thời gian chữ chạy hết 1 lượt qua màn hình (giây). Nhỏ = nhanh. */
    val speedSec: Int = 5,
    val color: Int = DEFAULT_COLOR,
    val direction: LedDirection = LedDirection.LEFT,
    val effect: LedEffect = LedEffect.GLOW,
    /** Đường dẫn ảnh nền: "asset:led_backgrounds/a.jpg" hoặc "file:/data/.../b.jpg"; null = nền đen. */
    val background: String? = null,
    val customColors: List<Int> = emptyList()
) {
    companion object {
        const val DEFAULT_TEXT = "HELLO WORLD"
        const val DEFAULT_COLOR = 0xFFFFD54F.toInt()
        const val MIN_FONT = 16
        const val MAX_FONT = 160
        const val MIN_SPEED = 1
        const val MAX_SPEED = 10
    }
}

@Singleton
class LedStore @Inject constructor(
    dataStore: DataStore<Preferences>
) : PrefsStore<LedConfig>(dataStore) {

    override fun read(prefs: Preferences) = LedConfig(
        text = prefs[TEXT] ?: LedConfig.DEFAULT_TEXT,
        fontSize = prefs[FONT] ?: 64,
        speedSec = prefs[SPEED] ?: 5,
        color = prefs[COLOR] ?: LedConfig.DEFAULT_COLOR,
        direction = prefs[DIRECTION]?.let { runCatching { LedDirection.valueOf(it) }.getOrNull() } ?: LedDirection.LEFT,
        effect = prefs[EFFECT]?.let { runCatching { LedEffect.valueOf(it) }.getOrNull() } ?: LedEffect.GLOW,
        background = prefs[BACKGROUND]?.takeIf { it.isNotEmpty() },
        customColors = prefs[CUSTOM]?.decodeColors().orEmpty()
    )

    override fun write(prefs: MutablePreferences, value: LedConfig) {
        prefs[TEXT] = value.text
        prefs[FONT] = value.fontSize
        prefs[SPEED] = value.speedSec
        prefs[COLOR] = value.color
        prefs[DIRECTION] = value.direction.name
        prefs[EFFECT] = value.effect.name
        prefs[BACKGROUND] = value.background.orEmpty()
        prefs[CUSTOM] = value.customColors.encodeColors()
    }

    private companion object {
        val TEXT = stringPreferencesKey("led_text")
        val FONT = intPreferencesKey("led_font_size")
        val SPEED = intPreferencesKey("led_speed")
        val COLOR = intPreferencesKey("led_color")
        val DIRECTION = stringPreferencesKey("led_direction")
        val EFFECT = stringPreferencesKey("led_effect")
        val BACKGROUND = stringPreferencesKey("led_background")
        val CUSTOM = stringPreferencesKey("led_custom_colors")
    }
}
