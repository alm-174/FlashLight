package com.example.flashlight.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

abstract class PrefsStore<T>(private val dataStore: DataStore<Preferences>) {

    protected abstract fun read(prefs: Preferences): T
    protected abstract fun write(prefs: MutablePreferences, value: T)

    val flow: Flow<T> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { read(it) }
        .distinctUntilChanged()

    suspend fun current(): T = flow.first()

    suspend fun update(transform: (T) -> T) {
        dataStore.edit { prefs -> write(prefs, transform(read(prefs))) }
    }
}

fun List<Int>.encodeColors(): String = joinToString(",") { Integer.toHexString(it) }

fun String.decodeColors(): List<Int> =
    split(',').filter { it.isNotBlank() }.mapNotNull { it.toLongOrNull(16)?.toInt() }