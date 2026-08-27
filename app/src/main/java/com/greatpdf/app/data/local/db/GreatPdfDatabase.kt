package com.greatpdf.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.greatpdf.app.data.local.db.entity.DocumentEntity

@Database(
    entities = [DocumentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class GreatPdfDatabase : RoomDatabase() {
    abstract val documentDao: DocumentDao
}
