package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.FolderItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    @Query("SELECT * FROM folder_items WHERE isTrashed = 0 ORDER BY type = 'FOLDER' DESC, name COLLATE NOCASE ASC")
    fun observeAllActive(): Flow<List<FolderItemEntity>>

    @Query("SELECT * FROM folder_items WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeAllTrashed(): Flow<List<FolderItemEntity>>

    @Query("SELECT * FROM folder_items WHERE isTrashed = 0 AND isPinned = 1 ORDER BY type = 'FOLDER' DESC, name COLLATE NOCASE ASC")
    fun observePinned(): Flow<List<FolderItemEntity>>

    @Query("SELECT * FROM folder_items WHERE isTrashed = 0 ORDER BY lastOpenedAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<FolderItemEntity>>

    @Query("SELECT * FROM folder_items WHERE isTrashed = 0")
    suspend fun getAllActiveOnce(): List<FolderItemEntity>

    @Query("SELECT * FROM folder_items WHERE isTrashed = 1")
    suspend fun getAllTrashedOnce(): List<FolderItemEntity>

    @Query("SELECT * FROM folder_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FolderItemEntity?

    @Query("SELECT * FROM folder_items WHERE parentId = :parentId")
    suspend fun getChildrenOnce(parentId: Long): List<FolderItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: FolderItemEntity): Long

    @Update
    suspend fun update(item: FolderItemEntity)

    @Query("UPDATE folder_items SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE folder_items SET lastOpenedAt = :now WHERE id = :id")
    suspend fun touchOpened(id: Long, now: Long)

    @Query("UPDATE folder_items SET isTrashed = 1, trashedAt = :now, isPinned = 0 WHERE id = :id")
    suspend fun trashById(id: Long, now: Long)

    @Query("UPDATE folder_items SET isTrashed = 0, trashedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restoreById(id: Long, now: Long)

    @Query("UPDATE folder_items SET parentId = :targetParentId, updatedAt = :now WHERE id = :id")
    suspend fun moveToParent(id: Long, targetParentId: Long?, now: Long)

    @Query("DELETE FROM folder_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM folder_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
