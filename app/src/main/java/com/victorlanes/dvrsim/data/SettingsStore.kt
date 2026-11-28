package com.victorlanes.dvrsim.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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

/** Configuração de rede do "DVR" (portas e IP), estilo menu de um DVR comum. */
data class NetworkConfig(
    val rtspPort: Int = 8554,   // porta RTSP realmente servida (554 é bloqueada no Android sem root)
    val tcpPort: Int = 37777,   // porta de cliente/TCP (padrão Intelbras/Dahua) — informativa
    val httpPort: Int = 8080,   // porta web/HTTP — informativa
    val staticIp: String = "",  // IP estático desejado (configurado no Wi-Fi/roteador)
    val serverEnabled: Boolean = false
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val VHD = longPreferencesKey("virtual_hd_bytes")
        val CYCLIC = booleanPreferencesKey("cyclic")
        val BITRATE = floatPreferencesKey("bitrate_mbps")
        val RTSP_PORT = intPreferencesKey("rtsp_port")
        val TCP_PORT = intPreferencesKey("tcp_port")
        val HTTP_PORT = intPreferencesKey("http_port")
        val STATIC_IP = stringPreferencesKey("static_ip")
        val SERVER = booleanPreferencesKey("server_enabled")
    }

    val flow: Flow<StorageSettings> = context.dataStore.data.map { p ->
        StorageSettings(
            virtualHdBytes = p[Keys.VHD] ?: 0L,
            cyclicOverwrite = p[Keys.CYCLIC] ?: true,
            bitrateMbps = p[Keys.BITRATE] ?: 4f
        )
    }

    val networkFlow: Flow<NetworkConfig> = context.dataStore.data.map { p ->
        NetworkConfig(
            rtspPort = p[Keys.RTSP_PORT] ?: 8554,
            tcpPort = p[Keys.TCP_PORT] ?: 37777,
            httpPort = p[Keys.HTTP_PORT] ?: 8080,
            staticIp = p[Keys.STATIC_IP] ?: "",
            serverEnabled = p[Keys.SERVER] ?: false
        )
    }

    suspend fun setVirtualHd(bytes: Long) { context.dataStore.edit { it[Keys.VHD] = bytes } }
    suspend fun setCyclic(v: Boolean) { context.dataStore.edit { it[Keys.CYCLIC] = v } }
    suspend fun setBitrate(mbps: Float) { context.dataStore.edit { it[Keys.BITRATE] = mbps } }

    suspend fun setRtspPort(v: Int) { context.dataStore.edit { it[Keys.RTSP_PORT] = v } }
    suspend fun setTcpPort(v: Int) { context.dataStore.edit { it[Keys.TCP_PORT] = v } }
    suspend fun setHttpPort(v: Int) { context.dataStore.edit { it[Keys.HTTP_PORT] = v } }
    suspend fun setStaticIp(v: String) { context.dataStore.edit { it[Keys.STATIC_IP] = v } }
    suspend fun setServerEnabled(v: Boolean) { context.dataStore.edit { it[Keys.SERVER] = v } }
}
