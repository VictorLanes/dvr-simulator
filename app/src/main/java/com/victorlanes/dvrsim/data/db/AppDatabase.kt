package com.victorlanes.dvrsim.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun toSource(v: String): SourceType = runCatching { SourceType.valueOf(v) }.getOrDefault(SourceType.RTSP)
    @TypeConverter fun fromSource(s: SourceType): String = s.name
}

@Database(entities = [Channel::class, Recording::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun recordingDao(): RecordingDao
}
