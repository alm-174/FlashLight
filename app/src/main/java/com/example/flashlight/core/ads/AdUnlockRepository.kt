package com.example.flashlight.core.ads

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.adUnlockDataStore by preferencesDataStore(name = "ad_unlock")

@Singleton
class AdUnlockRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyUnlocked = stringSetPreferencesKey("unlocked_keys")

    /** Danh sách key đã mở khóa. Tự phát giá trị mới mỗi khi thay đổi */
    val unlockedKeys: Flow<Set<String>> =
        context.adUnlockDataStore.data.map { prefs -> prefs[keyUnlocked] ?: emptySet() }

    /** Mở khóa vĩnh viễn 1 key */
    suspend fun unlock(key: String) {
        context.adUnlockDataStore.edit { prefs ->
            prefs[keyUnlocked] = (prefs[keyUnlocked] ?: emptySet()) + key
        }
    }
}