package com.greatpdf.app.di

import android.content.Context
import androidx.room.Room
import com.greatpdf.app.data.local.db.DocumentDao
import com.greatpdf.app.data.local.db.GreatPdfDatabase
import com.greatpdf.app.data.local.cache.ScanCacheManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GreatPdfDatabase {
        return Room.databaseBuilder(
            context,
            GreatPdfDatabase::class.java,
            "greatpdf_database"
        ).build()
    }

    @Provides
    fun provideDocumentDao(database: GreatPdfDatabase): DocumentDao {
        return database.documentDao
    }

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun provideScanCacheManager(@ApplicationContext context: Context): ScanCacheManager {
        return ScanCacheManager(context)
    }
}
