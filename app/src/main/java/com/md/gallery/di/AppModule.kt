package com.md.gallery.di

import android.content.Context
import androidx.room.Room
import com.md.gallery.data.db.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext c: Context): AppDatabase =
        Room.databaseBuilder(c, AppDatabase::class.java, "md_gallery.db").fallbackToDestructiveMigration().build()

    @Provides fun favorites(db: AppDatabase) = db.favorites()
    @Provides fun meta(db: AppDatabase) = db.meta()
    @Provides fun albums(db: AppDatabase) = db.albums()
    @Provides fun vault(db: AppDatabase) = db.vault()
    @Provides fun history(db: AppDatabase) = db.history()
}
