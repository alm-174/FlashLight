package com.example.flashlight.core.data


import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import javax.inject.Inject

class PrivacyOptionsStore @Inject constructor(
    dataStore: DataStore<Preferences>,
) : PrefsStore<Boolean>(dataStore) {

    private val key = booleanPreferencesKey("privacy_options_required")

    override fun read(prefs: Preferences): Boolean = prefs[key] ?: false

    override fun write(prefs: MutablePreferences, value: Boolean) {
        prefs[key] = value
    }
}