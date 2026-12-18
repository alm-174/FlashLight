package com.example.flashlight.ui.alert.util

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.flashlight.core.data.PrefsStore
import javax.inject.Inject
import javax.inject.Singleton
import com.example.flashlight.ui.alert.model.AlertType

data class AlertTypeConfig(
    val enabled: Boolean = false,
    val onMs: Int = 500,      // "Flashing ON": sáng bao lâu mỗi nhịp
    val offMs: Int = 500      // "Flashing OFF": tắt bao lâu mỗi nhịp
)

data class AlertConfig(
    val types: Map<AlertType, AlertTypeConfig> = AlertType.entries.associateWith { AlertTypeConfig() },
    val selectedApps: Set<String> = emptySet()      // package các app chọn ở Select App
) {
    operator fun get(type: AlertType): AlertTypeConfig = types[type] ?: AlertTypeConfig()

    fun with(type: AlertType, transform: (AlertTypeConfig) -> AlertTypeConfig) =
        copy(types = types + (type to transform(get(type))))

    companion object {
        const val MIN_MS = 100
        const val MAX_MS = 2000
    }
}

@Singleton
class AlertStore @Inject constructor(
    dataStore: DataStore<Preferences>
) : PrefsStore<AlertConfig>(dataStore) {

    private fun enabledKey(t: AlertType) = booleanPreferencesKey("alert_${t.name}_enabled")
    private fun onKey(t: AlertType) = intPreferencesKey("alert_${t.name}_on")
    private fun offKey(t: AlertType) = intPreferencesKey("alert_${t.name}_off")
    private val appsKey = stringSetPreferencesKey("alert_selected_apps")

    override fun read(prefs: Preferences) = AlertConfig(
        types = AlertType.entries.associateWith { t ->
            AlertTypeConfig(
                enabled = prefs[enabledKey(t)] ?: false,
                onMs = prefs[onKey(t)] ?: 500,
                offMs = prefs[offKey(t)] ?: 500
            )
        },
        selectedApps = prefs[appsKey] ?: emptySet()
    )

    override fun write(prefs: MutablePreferences, value: AlertConfig) {
        AlertType.entries.forEach { t ->
            val c = value[t]
            prefs[enabledKey(t)] = c.enabled
            prefs[onKey(t)] = c.onMs
            prefs[offKey(t)] = c.offMs
        }
        prefs[appsKey] = value.selectedApps
    }
}