package com.greatpdf.app.data.repository

import com.greatpdf.app.data.local.db.DocumentDao
import com.greatpdf.app.data.local.db.entity.DocumentEntity
import com.greatpdf.app.domain.repository.DocumentRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DocumentRepositoryImpl @Inject constructor(
    private val documentDao: DocumentDao
) : DocumentRepository {

    override fun getAllDocuments(): Flow<List<DocumentEntity>> =
        documentDao.getAllDocuments()

    override fun searchDocuments(query: String): Flow<List<DocumentEntity>> =
        documentDao.searchDocuments(query)

    override suspend fun getDocumentById(id: Int): DocumentEntity? =
        documentDao.getDocumentById(id)

    override suspend fun insertDocument(document: DocumentEntity): Long =
        documentDao.insertDocument(document)

    override suspend fun deleteDocument(document: DocumentEntity) =
        documentDao.deleteDocument(document)

    override suspend fun deleteAllDocuments() =
        documentDao.deleteAllDocuments()

    override suspend fun getDocumentCount(): Int =
        documentDao.getDocumentCount()

    override suspend fun updateDocumentTitle(documentId: Int, newTitle: String) =
        documentDao.updateDocumentTitle(documentId, newTitle)
}
