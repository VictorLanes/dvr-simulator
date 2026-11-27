package com.victorlanes.dvrsim.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Tipo de fonte do canal. */
enum class SourceType { RTSP, MP4 }

/** Um canal (câmera) do DVR simulado. */
@Entity(tableName = "channels")
data class Channel(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceType: SourceType = SourceType.RTSP,
    val url: String = "",
    val recording: Boolean = true,
    val position: Int = 0
)

/** Uma gravação (real ou simulada) listada na tela de armazenamento. */
@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelName: String,
    val startedAt: Long,
    val durationSec: Int,
    val sizeBytes: Long,
    val filePath: String? = null,   // null = gravação simulada (sem arquivo)
    val simulated: Boolean = true
)
