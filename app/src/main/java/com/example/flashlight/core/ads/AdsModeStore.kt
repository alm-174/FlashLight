package com.example.flashlight.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.flashlight.core.ads.AdsMode
import javax.inject.Inject

class AdsModeStore @Inject constructor(
    dataStore: DataStore<Preferences>,
) : PrefsStore<AdsMode>(dataStore) {

    private val key = stringPreferencesKey("debug_ads_mode")

    override fun read(prefs: Preferences): AdsMode =
        AdsMode.entries.firstOrNull { it.name == prefs[key] } ?: AdsMode.AUTO

    override fun write(prefs: MutablePreferences, value: AdsMode) {
        prefs[key] = value.name
    }
}