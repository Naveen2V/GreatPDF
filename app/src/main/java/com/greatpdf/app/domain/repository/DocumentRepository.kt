package com.greatpdf.app.domain.repository

import com.greatpdf.app.data.local.db.entity.DocumentEntity
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {
    fun getAllDocuments(): Flow<List<DocumentEntity>>
    fun searchDocuments(query: String): Flow<List<DocumentEntity>>
    suspend fun getDocumentById(id: Int): DocumentEntity?
    suspend fun insertDocument(document: DocumentEntity): Long
    suspend fun deleteDocument(document: DocumentEntity)
    suspend fun deleteAllDocuments()
    suspend fun getDocumentCount(): Int
    suspend fun updateDocumentTitle(documentId: Int, newTitle: String)
}
