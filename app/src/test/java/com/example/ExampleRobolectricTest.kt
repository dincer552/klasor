package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.LocalFileStorage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun appResources_matchTurkishKlasorumBranding() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Klasörüm", context.getString(R.string.app_name))
        assertEquals("Klasörler", context.getString(R.string.nav_folders))
        assertEquals("Ara & Son", context.getString(R.string.nav_search))
        assertEquals("Çöp Kutusu", context.getString(R.string.nav_trash))
    }

    @Test
    fun localFileStorage_writesReadsAndDeletesTextNote() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = LocalFileStorage(context)

        val (relativePath, sizeBytes) = storage.writeTextNote(
            existingRelativePath = null,
            content = "Merhaba Klasörüm!"
        )
        assertTrue("Expected positive note file size", sizeBytes > 0L)
        assertEquals("Merhaba Klasörüm!", storage.readTextNote(relativePath))

        val backingFile = storage.getFile(relativePath)
        assertTrue("Expected note file to exist on disk", backingFile.exists())

        storage.deleteFile(relativePath)
        assertFalse("Expected deleted note file to be removed", backingFile.exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun localFileStorage_rejectsPathTraversal() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = LocalFileStorage(context)
        storage.getFile("../secret.txt")
    }
}
