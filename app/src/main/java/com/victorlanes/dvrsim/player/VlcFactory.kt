package com.victorlanes.dvrsim.player

import android.content.Context
import org.videolan.libvlc.LibVLC

/** Cria a instância do LibVLC com opções de baixa latência para RTSP. */
object VlcFactory {
    fun create(context: Context): LibVLC = LibVLC(
        context,
        arrayListOf(
            "--rtsp-tcp",
            "--network-caching=600",
            "--live-caching=600",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--no-audio-time-stretch",
            "--avcodec-hw=any",
            "-v"
        )
    )
}
