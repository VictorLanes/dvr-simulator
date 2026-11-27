package com.victorlanes.dvrsim.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Configurações de armazenamento/gravação. */
data class StorageSettings(
    val virtualHdBytes: Long = 0L,     // 0 = usar armazenamento real do aparelho
    val cyclicOverwrite: Boolean = true, // true = sobrescrever | false = parar quando cheio
    val bitrateMbps: Float = 4f          // bitrate por canal (estimativa de gravação)
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val VHD = longPreferencesKey("virtual_hd_bytes")
        val CYCLIC = booleanPreferencesKey("cyclic")
        val BITRATE = floatPreferencesKey("bitrate_mbps")
    }

    val flow: Flow<StorageSettings> = context.dataStore.data.map { p ->
        StorageSettings(
            virtualHdBytes = p[Keys.VHD] ?: 0L,
            cyclicOverwrite = p[Keys.CYCLIC] ?: true,
            bitrateMbps = p[Keys.BITRATE] ?: 4f
        )
    }

    suspend fun setVirtualHd(bytes: Long) { context.dataStore.edit { it[Keys.VHD] = bytes } }
    suspend fun setCyclic(v: Boolean) { context.dataStore.edit { it[Keys.CYCLIC] = v } }
    suspend fun setBitrate(mbps: Float) { context.dataStore.edit { it[Keys.BITRATE] = mbps } }
}
