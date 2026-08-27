package com.greatpdf.app.data.local.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Query("SELECT * FROM documents_table ORDER BY date_created DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents_table WHERE id = :documentId LIMIT 1")
    suspend fun getDocumentById(documentId: Int): DocumentEntity?

    @Query("SELECT * FROM documents_table WHERE title LIKE '%' || :query || '%' ORDER BY date_created DESC")
    fun searchDocuments(query: String): Flow<List<DocumentEntity>>

    @Delete
    suspend fun deleteDocument(document: DocumentEntity)

    @Query("DELETE FROM documents_table")
    suspend fun deleteAllDocuments()

    @Query("SELECT COUNT(*) FROM documents_table")
    suspend fun getDocumentCount(): Int

    @Query("UPDATE documents_table SET title = :newTitle WHERE id = :documentId")
    suspend fun updateDocumentTitle(documentId: Int, newTitle: String)
}
