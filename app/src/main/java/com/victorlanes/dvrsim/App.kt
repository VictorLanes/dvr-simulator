package com.victorlanes.dvrsim

import android.app.Application
import androidx.room.Room
import com.victorlanes.dvrsim.data.Repository
import com.victorlanes.dvrsim.data.SettingsStore
import com.victorlanes.dvrsim.data.db.AppDatabase
import com.victorlanes.dvrsim.player.VlcFactory
import org.videolan.libvlc.LibVLC

class App : Application() {

    lateinit var repo: Repository
        private set

    val libVlc: LibVLC by lazy { VlcFactory.create(this) }

    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "dvrsim.db")
            .fallbackToDestructiveMigration()
            .build()
        repo = Repository(db.channelDao(), db.recordingDao(), SettingsStore(this))
    }
}
