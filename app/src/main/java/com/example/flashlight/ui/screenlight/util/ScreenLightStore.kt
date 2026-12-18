package com.example.flashlight.ui.screenlight.util

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.flashlight.core.data.PrefsStore
import com.example.flashlight.core.data.decodeColors
import com.example.flashlight.core.data.encodeColors
import com.example.flashlight.core.ui.DefaultPalette
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.orEmpty


data class ScreenLightConfig(
    val color: Int = DefaultPalette.colors.first(),
    /** Độ sáng màn hình khi Play, 5..100 (%). */
    val brightness: Int = 80,
    /** Màu người dùng tự thêm bằng hộp chọn màu. */
    val customColors: List<Int> = emptyList()
)

@Singleton
class ScreenLightStore @Inject constructor(
    dataStore: DataStore<Preferences>
) : PrefsStore<ScreenLightConfig>(dataStore) {

    override fun read(prefs: Preferences) = ScreenLightConfig (
        color = prefs[COLOR] ?: DefaultPalette.colors.first(),
        brightness = prefs[BRIGHTNESS] ?: 80,
        customColors = prefs[CUSTOM]?.decodeColors().orEmpty()
    )

    override fun write(prefs: MutablePreferences, value: ScreenLightConfig) {
        prefs[COLOR] = value.color
        prefs[BRIGHTNESS] = value.brightness
        prefs[CUSTOM] = value.customColors.encodeColors()
    }

    private companion object {
        val COLOR = intPreferencesKey("screenlight_color")
        val BRIGHTNESS = intPreferencesKey("screenlight_brightness")
        val CUSTOM = stringPreferencesKey("screenlight_custom_colors")
    }

}