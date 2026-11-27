package com.auramusic.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.auramusic.core.database.dao.LyricsDao
import com.auramusic.core.database.dao.PlaylistDao
import com.auramusic.core.database.dao.TrackDao
import com.auramusic.core.database.entity.LyricsCacheEntity
import com.auramusic.core.database.entity.PlaylistEntity
import com.auramusic.core.database.entity.PlaylistTrackCrossRef
import com.auramusic.core.database.entity.TrackEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LyricsCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AuraDatabase =
        Room.databaseBuilder(context, AuraDatabase::class.java, "aura_music.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideTrackDao(db: AuraDatabase): TrackDao = db.trackDao()

    @Provides
    fun providePlaylistDao(db: AuraDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideLyricsDao(db: AuraDatabase): LyricsDao = db.lyricsDao()
}
