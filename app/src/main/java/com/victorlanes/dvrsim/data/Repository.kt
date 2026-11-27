package com.victorlanes.dvrsim.data

import com.victorlanes.dvrsim.data.db.Channel
import com.victorlanes.dvrsim.data.db.ChannelDao
import com.victorlanes.dvrsim.data.db.Recording
import com.victorlanes.dvrsim.data.db.RecordingDao
import com.victorlanes.dvrsim.data.db.SourceType
import kotlinx.coroutines.flow.Flow

class Repository(
    private val channels: ChannelDao,
    private val recordings: RecordingDao,
    val settings: SettingsStore
) {
    // ---------------- canais ----------------
    val channelsFlow: Flow<List<Channel>> = channels.observeAll()
    suspend fun getChannels() = channels.getAll()
    suspend fun getChannel(id: Long) = channels.get(id)

    suspend fun saveChannel(c: Channel): Long =
        if (c.id == 0L) {
            val pos = channels.count()
            channels.insert(c.copy(position = pos))
        } else { channels.update(c); c.id }

    suspend fun deleteChannel(c: Channel) = channels.delete(c)

    /** Preenche 4 canais de teste (streams públicos RTSP) para ver o mosaico na hora. */
    suspend fun loadTestPreset() {
        val base = channels.count()
        val demo = "rtsp://wowzaec2demo.streamlock.net/vod/mp4:BigBuckBunny_"
        val presets = listOf(
            Channel(name = "CAM 01 · Entrada", sourceType = SourceType.RTSP, url = "${demo}115k.mov", position = base),
            Channel(name = "CAM 02 · Pátio",   sourceType = SourceType.RTSP, url = "${demo}175k.mov", position = base + 1),
            Channel(name = "CAM 03 · Garagem", sourceType = SourceType.RTSP, url = "${demo}325k.mov", position = base + 2),
            Channel(name = "CAM 04 · Recepção", sourceType = SourceType.RTSP, url = "${demo}500k.mov", position = base + 3)
        )
        presets.forEach { channels.insert(it) }
    }

    // ---------------- gravações ----------------
    val recordingsFlow: Flow<List<Recording>> = recordings.observeAll()
    val recordedBytesFlow: Flow<Long> = recordings.observeTotalBytes()

    suspend fun addRecording(r: Recording): Long = recordings.insert(r)
    suspend fun deleteRecording(r: Recording) = recordings.delete(r)
    suspend fun clearRecordings() = recordings.clear()

    /** Gera gravações simuladas de "hoje" para os canais com gravação ligada. */
    suspend fun generateSimulatedDay(bitrateMbps: Float) {
        val chans = channels.getAll().filter { it.recording }
        if (chans.isEmpty()) return
        val now = System.currentTimeMillis()
        val segSec = 3600 // blocos de 1h
        val bytesPerSeg = (bitrateMbps * 1_000_000.0 / 8.0 * segSec).toLong()
        chans.forEach { ch ->
            for (h in 0 until 6) {   // últimas 6 horas
                recordings.insert(
                    Recording(
                        channelName = ch.name,
                        startedAt = now - (h + 1) * segSec * 1000L,
                        durationSec = segSec,
                        sizeBytes = bytesPerSeg,
                        filePath = null,
                        simulated = true
                    )
                )
            }
        }
    }

    /** Gravação cíclica: apaga as mais antigas até caber no limite. */
    suspend fun enforceRetention(limitBytes: Long) {
        if (limitBytes <= 0) return
        var total = recordings.sumBytes()
        while (total > limitBytes) {
            val oldest = recordings.oldest() ?: break
            recordings.delete(oldest)
            total -= oldest.sizeBytes
        }
    }
}
