package com.victorlanes.dvrsim.ui.storage

import android.app.Application
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.victorlanes.dvrsim.App
import com.victorlanes.dvrsim.data.db.Recording
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class StorageUiState(
    val realTotal: Long = 0,
    val realFree: Long = 0,
    val virtualHdBytes: Long = 0,
    val cyclic: Boolean = true,
    val bitrateMbps: Float = 4f,
    val recordedBytes: Long = 0,
    val recordingChannels: Int = 0,
    val recordings: List<Recording> = emptyList()
) {
    val usingVirtual get() = virtualHdBytes > 0
    val total get() = if (usingVirtual) virtualHdBytes else realTotal
    val used get() = if (usingVirtual) recordedBytes else (realTotal - realFree)
    val free get() = (total - used).coerceAtLeast(0)
    val usedFraction get() = if (total > 0) (used.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f

    /** Bytes gravados por dia somando os canais com gravação ligada. */
    val bytesPerDay: Long
        get() {
            val chans = recordingChannels.coerceAtLeast(1)
            return (bitrateMbps * 1_000_000.0 / 8.0 * 86_400.0 * chans).toLong()
        }

    /** Dias estimados de gravação até encher o espaço livre. */
    val estimatedDays: Double
        get() = if (bytesPerDay > 0) free.toDouble() / bytesPerDay else 0.0
}

class StorageViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as App).repo

    val state: StateFlow<StorageUiState> =
        combine(
            repo.settings.flow,
            repo.recordedBytesFlow,
            repo.recordingsFlow,
            repo.channelsFlow
        ) { settings, recordedBytes, recordings, channels ->
            val (total, free) = readRealStorage()
            StorageUiState(
                realTotal = total,
                realFree = free,
                virtualHdBytes = settings.virtualHdBytes,
                cyclic = settings.cyclicOverwrite,
                bitrateMbps = settings.bitrateMbps,
                recordedBytes = recordedBytes,
                recordingChannels = channels.count { it.recording },
                recordings = recordings
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageUiState())

    private fun readRealStorage(): Pair<Long, Long> = try {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        total to free
    } catch (e: Exception) { 0L to 0L }

    fun setVirtualHd(bytes: Long) = viewModelScope.launch { repo.settings.setVirtualHd(bytes) }
    fun setCyclic(v: Boolean) = viewModelScope.launch { repo.settings.setCyclic(v) }
    fun setBitrate(mbps: Float) = viewModelScope.launch { repo.settings.setBitrate(mbps) }

    fun generateSimulated() = viewModelScope.launch {
        val s = state.value
        repo.generateSimulatedDay(s.bitrateMbps)
        if (s.cyclic && s.usingVirtual) repo.enforceRetention(s.virtualHdBytes)
    }

    fun clearRecordings() = viewModelScope.launch { repo.clearRecordings() }

    fun deleteRecording(r: Recording) = viewModelScope.launch {
        repo.deleteRecording(r)
        // apaga o arquivo real, se houver
        r.filePath?.let { runCatching { File(it).delete() } }
    }
}
