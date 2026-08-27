package com.greatpdf.app.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents_table")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "date_created")
    val dateCreated: Long, // Unix timestamp (millis) — for sorting newest first

    @ColumnInfo(name = "page_count")
    val pageCount: Int,

    @ColumnInfo(name = "file_uri")
    val fileUri: String, // SAF Uri.toString() — NOT a raw file path

    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long,

    @ColumnInfo(name = "thumbnail_cache_path")
    val thumbnailCachePath: String? = null, // Relative path in cacheDir for first-page thumbnail

    @ColumnInfo(name = "is_searchable")
    val isSearchable: Boolean = false // Whether OCR text layer was applied
)
