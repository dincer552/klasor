package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.FolderDao
import com.example.data.model.EntryType
import com.example.data.model.FolderColor
import com.example.data.model.FolderIcon
import com.example.data.model.FolderItemEntity
import com.example.data.storage.LocalFileStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class FolderRepository(
    context: Context,
    private val dao: FolderDao,
    val storage: LocalFileStorage
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val allActive: Flow<List<FolderItemEntity>> = dao.observeAllActive()
    val allTrashed: Flow<List<FolderItemEntity>> = dao.observeAllTrashed()
    val pinnedItems: Flow<List<FolderItemEntity>> = dao.observePinned()
    val recentItems: Flow<List<FolderItemEntity>> = dao.observeRecent()

    suspend fun seedStarterFoldersIfNeeded() = withContext(Dispatchers.IO) {
        if (prefs.getBoolean(KEY_SEEDED, false)) return@withContext
        val existing = dao.getAllActiveOnce()
        val existingTrashed = dao.getAllTrashedOnce()
        if (existing.isEmpty() && existingTrashed.isEmpty()) {
            val now = System.currentTimeMillis()
            val starters = listOf(
                FolderItemEntity(
                    name = "Belgeler",
                    type = EntryType.FOLDER,
                    colorKey = FolderColor.TEAL.key,
                    iconKey = FolderIcon.DOC.key,
                    description = "PDF ve resmi dosyalar",
                    createdAt = now - 4000,
                    updatedAt = now - 4000,
                    lastOpenedAt = now - 4000
                ),
                FolderItemEntity(
                    name = "İş",
                    type = EntryType.FOLDER,
                    colorKey = FolderColor.COBALT.key,
                    iconKey = FolderIcon.WORK.key,
                    description = "Projeler, sunumlar ve faturalar",
                    createdAt = now - 3000,
                    updatedAt = now - 3000,
                    lastOpenedAt = now - 3000
                ),
                FolderItemEntity(
                    name = "Fotoğraflar",
                    type = EntryType.FOLDER,
                    colorKey = FolderColor.TERRACOTTA.key,
                    iconKey = FolderIcon.PHOTO.key,
                    description = "Sakladığınız önemli görseller",
                    createdAt = now - 2000,
                    updatedAt = now - 2000,
                    lastOpenedAt = now - 2000
                ),
                FolderItemEntity(
                    name = "Notlar",
                    type = EntryType.FOLDER,
                    colorKey = FolderColor.AMBER.key,
                    iconKey = FolderIcon.STAR.key,
                    description = "Kişisel metinler ve listeler",
                    createdAt = now - 1000,
                    updatedAt = now - 1000,
                    lastOpenedAt = now - 1000
                )
            )
            starters.forEach { dao.insert(it) }
        }
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
    }

    suspend fun createFolder(
        parentId: Long?,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String
    ): Long {
        val now = System.currentTimeMillis()
        val safeName = LocalFileStorage.sanitizeDisplayName(name)
        return dao.insert(
            FolderItemEntity(
                parentId = parentId,
                name = safeName,
                type = EntryType.FOLDER,
                colorKey = colorKey,
                iconKey = iconKey,
                description = description.trim(),
                createdAt = now,
                updatedAt = now,
                lastOpenedAt = now
            )
        )
    }

    suspend fun updateFolder(
        folder: FolderItemEntity,
        name: String,
        description: String,
        colorKey: String,
        iconKey: String
    ) {
        val safeName = LocalFileStorage.sanitizeDisplayName(name)
        dao.update(
            folder.copy(
                name = safeName,
                description = description.trim(),
                colorKey = colorKey,
                iconKey = iconKey,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameItem(item: FolderItemEntity, newName: String) {
        val safeName = LocalFileStorage.sanitizeDisplayName(newName)
        dao.update(
            item.copy(
                name = safeName,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveNote(
        existingId: Long?,
        parentId: Long?,
        title: String,
        content: String
    ): Long {
        val now = System.currentTimeMillis()
        val safeTitle = LocalFileStorage.sanitizeDisplayName(title.ifBlank { "Yeni Not" })
        val preview = content.trim().replace(Regex("\\s+"), " ").take(140)
        val existing = existingId?.let { dao.getById(it) }
        val (relPath, size) = storage.writeTextNote(existing?.relativePath, content)

        return if (existing != null) {
            dao.update(
                existing.copy(
                    name = safeTitle,
                    sizeBytes = size,
                    relativePath = relPath,
                    notePreview = preview,
                    mimeType = "text/plain",
                    updatedAt = now,
                    lastOpenedAt = now
                )
            )
            existing.id
        } else {
            dao.insert(
                FolderItemEntity(
                    parentId = parentId,
                    name = safeTitle,
                    type = EntryType.NOTE,
                    relativePath = relPath,
                    mimeType = "text/plain",
                    sizeBytes = size,
                    notePreview = preview,
                    createdAt = now,
                    updatedAt = now,
                    lastOpenedAt = now
                )
            )
        }
    }

    suspend fun readNoteContent(item: FolderItemEntity): String {
        return storage.readTextNote(item.relativePath)
    }

    suspend fun importMediaOrFile(
        parentId: Long?,
        uri: Uri,
        forceImage: Boolean = false
    ): FolderItemEntity {
        val info = storage.copyFromUri(
            uri = uri,
            fallbackMime = if (forceImage) "image/jpeg" else "application/octet-stream"
        )
        val entryType = when {
            forceImage || info.mimeType.startsWith("image/") -> EntryType.IMAGE
            info.mimeType.startsWith("text/") && info.sizeBytes < 256_000L -> EntryType.NOTE
            else -> EntryType.DOCUMENT
        }
        val preview = if (entryType == EntryType.NOTE) {
            runCatching { storage.readTextNote(info.relativePath).trim().replace(Regex("\\s+"), " ").take(140) }
                .getOrDefault("")
        } else ""
        val now = System.currentTimeMillis()
        val id = dao.insert(
            FolderItemEntity(
                parentId = parentId,
                name = info.displayName,
                type = entryType,
                relativePath = info.relativePath,
                mimeType = info.mimeType,
                sizeBytes = info.sizeBytes,
                notePreview = preview,
                createdAt = now,
                updatedAt = now,
                lastOpenedAt = now
            )
        )
        return dao.getById(id) ?: throw IllegalStateException("Dosya kaydedilemedi")
    }

    suspend fun togglePin(item: FolderItemEntity) {
        dao.setPinned(item.id, !item.isPinned, System.currentTimeMillis())
    }

    suspend fun markOpened(id: Long) {
        dao.touchOpened(id, System.currentTimeMillis())
    }

    suspend fun moveItem(item: FolderItemEntity, targetParentId: Long?) {
        if (item.id == targetParentId) return
        if (item.type == EntryType.FOLDER && targetParentId != null) {
            val descendants = collectDescendantIds(item.id)
            if (targetParentId in descendants) return
        }
        dao.moveToParent(item.id, targetParentId, System.currentTimeMillis())
    }

    suspend fun moveToTrash(item: FolderItemEntity) {
        dao.trashById(item.id, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(item: FolderItemEntity) {
        val parent = item.parentId?.let { dao.getById(it) }
        val targetParentId = if (parent != null && !parent.isTrashed) item.parentId else null
        if (targetParentId != item.parentId) {
            dao.moveToParent(item.id, null, System.currentTimeMillis())
        }
        dao.restoreById(item.id, System.currentTimeMillis())
    }

    suspend fun deletePermanently(item: FolderItemEntity) {
        val idsToDelete = mutableListOf(item.id)
        val filesToDelete = mutableListOf<String>()
        if (item.relativePath.isNotBlank()) {
            filesToDelete += item.relativePath
        }
        if (item.type == EntryType.FOLDER) {
            val descendants = collectDescendantEntities(item.id)
            descendants.forEach { child ->
                idsToDelete += child.id
                if (child.relativePath.isNotBlank()) {
                    filesToDelete += child.relativePath
                }
            }
        }
        filesToDelete.forEach { storage.deleteFile(it) }
        dao.deleteByIds(idsToDelete)
    }

    suspend fun emptyTrash() {
        val trashed = dao.getAllTrashedOnce()
        trashed.forEach { deletePermanently(it) }
    }

    suspend fun getDescendantIds(folderId: Long): Set<Long> = collectDescendantIds(folderId)

    private suspend fun collectDescendantIds(folderId: Long): Set<Long> {
        return collectDescendantEntities(folderId).map { it.id }.toSet()
    }

    private suspend fun collectDescendantEntities(folderId: Long): List<FolderItemEntity> {
        val result = mutableListOf<FolderItemEntity>()
        val queue = ArrayDeque<Long>()
        queue.add(folderId)
        val visited = mutableSetOf(folderId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val children = dao.getChildrenOnce(current)
            for (child in children) {
                if (visited.add(child.id)) {
                    result += child
                    if (child.type == EntryType.FOLDER) {
                        queue.add(child.id)
                    }
                }
            }
        }
        return result
    }

    fun getBackingFile(item: FolderItemEntity): File? {
        if (item.relativePath.isBlank()) return null
        return runCatching { storage.getFile(item.relativePath) }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "klasorum_prefs"
        private const val KEY_SEEDED = "starter_folders_seeded_v1"
    }
}
