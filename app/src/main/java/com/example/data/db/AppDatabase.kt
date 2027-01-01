package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.EntryType
import com.example.data.model.FolderItemEntity

class EntryTypeConverters {
    @TypeConverter
    fun fromEntryType(value: EntryType): String = value.name

    @TypeConverter
    fun toEntryType(value: String): EntryType =
        runCatching { EntryType.valueOf(value) }.getOrDefault(EntryType.DOCUMENT)
}

@Database(
    entities = [FolderItemEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(EntryTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun folderDao(): FolderDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "klasorum.db"
                ).build().also { instance = it }
            }
        }
    }
}
