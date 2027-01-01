package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EntryType(val labelTr: String) {
    FOLDER("Klasör"),
    NOTE("Not"),
    IMAGE("Görsel"),
    DOCUMENT("Belge")
}

enum class SortOption(val labelTr: String) {
    NAME_ASC("Ada göre (A–Z)"),
    DATE_DESC("En yeni önce"),
    SIZE_DESC("Boyuta göre"),
    TYPE("Türe göre")
}

enum class SearchFilter(val labelTr: String) {
    ALL("Tümü"),
    FOLDER("Klasör"),
    NOTE("Not"),
    IMAGE("Görsel"),
    DOCUMENT("Belge")
}

enum class AppTab(val labelTr: String) {
    EXPLORER("Klasörler"),
    SEARCH("Ara & Son"),
    TRASH("Çöp Kutusu")
}

enum class FolderColor(
    val key: String,
    val labelTr: String,
    val color: Color,
    val containerColor: Color
) {
    TEAL("teal", "Çam Yeşili", Color(0xFF1B5E5A), Color(0xFFD6EAE8)),
    AMBER("amber", "Amber", Color(0xFFC2762E), Color(0xFFF9E5CE)),
    TERRACOTTA("terracotta", "Terrakota", Color(0xFFC85D44), Color(0xFFFBE1DA)),
    COBALT("cobalt", "Kobalt", Color(0xFF2F5E8E), Color(0xFFDCE8F5)),
    SAGE("sage", "Adaçayı", Color(0xFF4F7A5A), Color(0xFFDEEBE1)),
    PLUM("plum", "Lavanta", Color(0xFF6B4E84), Color(0xFFEBE1F2)),
    SLATE("slate", "Arduvaz", Color(0xFF4F5D66), Color(0xFFE1E6EA)),
    BURGUNDY("burgundy", "Bordo", Color(0xFF8C3B4A), Color(0xFFF5DDE2));

    companion object {
        fun fromKey(key: String): FolderColor = entries.find { it.key == key } ?: TEAL
    }
}

enum class FolderIcon(
    val key: String,
    val labelTr: String,
    val icon: ImageVector
) {
    FOLDER("folder", "Klasör", Icons.Rounded.Folder),
    WORK("work", "İş", Icons.Rounded.Work),
    HOME("home", "Ev", Icons.Rounded.Home),
    PHOTO("photo", "Fotoğraf", Icons.Rounded.PhotoLibrary),
    DOC("doc", "Belge", Icons.Rounded.Description),
    EDUCATION("education", "Eğitim", Icons.Rounded.School),
    FINANCE("finance", "Finans", Icons.Rounded.AccountBalanceWallet),
    TRAVEL("travel", "Seyahat", Icons.Rounded.Flight),
    MUSIC("music", "Müzik", Icons.Rounded.MusicNote),
    STAR("star", "Favori", Icons.Rounded.Star);

    companion object {
        fun fromKey(key: String): FolderIcon = entries.find { it.key == key } ?: FOLDER
    }
}

@Entity(
    tableName = "folder_items",
    indices = [
        Index("parentId"),
        Index("isTrashed"),
        Index("isPinned"),
        Index("lastOpenedAt")
    ]
)
data class FolderItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val parentId: Long? = null,
    val name: String,
    val type: EntryType,
    /** Relative path inside filesDir/klasorler, e.g. "uuid_123.jpg" or "folder_abc" */
    val relativePath: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val colorKey: String = FolderColor.TEAL.key,
    val iconKey: String = FolderIcon.FOLDER.key,
    val description: String = "",
    val notePreview: String = "",
    val isPinned: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis()
)

data class StorageSummary(
    val totalBytes: Long = 0L,
    val folderCount: Int = 0,
    val fileCount: Int = 0,
    val imageBytes: Long = 0L,
    val documentBytes: Long = 0L,
    val noteBytes: Long = 0L
)

data class BreadcrumbSegment(
    val id: Long?,
    val name: String
)

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    val df = DecimalFormat("#.#")
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${df.format(bytes / kb)} KB"
        bytes < 1024L * 1024L * 1024L -> "${df.format(bytes / mb)} MB"
        else -> "${df.format(bytes / gb)} GB"
    }
}

fun formatTurkishDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("tr-TR"))
    return formatter.format(Date(timestamp))
}

fun formatShortTurkishDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("d MMM", Locale.forLanguageTag("tr-TR"))
    return formatter.format(Date(timestamp))
}
