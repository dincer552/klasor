package com.example

import com.example.data.model.FolderColor
import com.example.data.model.FolderIcon
import com.example.data.model.formatFileSize
import com.example.data.storage.LocalFileStorage
import com.example.ui.viewmodel.NoteEditorState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun sanitizeDisplayName_cleansForbiddenCharsAndPreservesTurkish() {
        assertEquals("Rapor_2027_Özet", LocalFileStorage.sanitizeDisplayName("  Rapor/2027:Özet  "))
        assertEquals("Adsız", LocalFileStorage.sanitizeDisplayName("   ...   "))
        assertEquals("Şifreler_İş", LocalFileStorage.sanitizeDisplayName("Şifreler*İş"))
    }

    @Test
    fun formatFileSize_formatsBytesKbMbAndGb() {
        assertEquals("0 B", formatFileSize(0L))
        assertEquals("512 B", formatFileSize(512L))
        assertEquals("1 KB", formatFileSize(1024L))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("2 GB", formatFileSize(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun folderColorAndIcon_fallbackSafelyForUnknownKeys() {
        assertEquals(FolderColor.TEAL, FolderColor.fromKey("unknown_color"))
        assertEquals(FolderColor.TERRACOTTA, FolderColor.fromKey("terracotta"))
        assertEquals(FolderIcon.FOLDER, FolderIcon.fromKey("unknown_icon"))
        assertEquals(FolderIcon.WORK, FolderIcon.fromKey("work"))
    }

    @Test
    fun noteEditorState_detectsUnsavedChanges() {
        val clean = NoteEditorState(
            initialTitle = "Başlık",
            initialBody = "İçerik",
            title = "Başlık",
            body = "İçerik"
        )
        assertFalse(clean.hasChanges)
        assertTrue(clean.copy(body = "Güncel içerik").hasChanges)
        assertTrue(clean.copy(title = "Yeni başlık").hasChanges)
    }
}
