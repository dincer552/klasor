package com.example.data.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Manages real app-scoped files inside filesDir/klasorler/.
 * Zero dangerous storage permissions required.
 */
class LocalFileStorage(private val context: Context) {

    private val rootDir: File by lazy {
        File(context.filesDir, ROOT_FOLDER_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun resolveSafeFile(relativePath: String): File {
        val trimmed = relativePath.trimStart('/')
        require(trimmed.isNotEmpty() && !trimmed.contains("..")) { "Geçersiz dosya yolu" }
        val target = File(rootDir, trimmed)
        val rootCanonical = rootDir.canonicalPath
        val targetCanonical = target.canonicalPath
        if (!targetCanonical.startsWith(rootCanonical + File.separator) && targetCanonical != rootCanonical) {
            throw SecurityException("Erişim reddedildi: kök klasör dışındaki yol.")
        }
        return target
    }

    fun getFile(relativePath: String): File = resolveSafeFile(relativePath)

    fun getContentUri(relativePath: String): Uri {
        val file = resolveSafeFile(relativePath)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun writeTextNote(existingRelativePath: String?, content: String): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            val relPath = existingRelativePath?.takeIf { it.isNotBlank() }
                ?: "not_${UUID.randomUUID().toString().replace("-", "").take(12)}.txt"
            val file = resolveSafeFile(relPath)
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            relPath to file.length()
        }

    suspend fun readTextNote(relativePath: String): String = withContext(Dispatchers.IO) {
        if (relativePath.isBlank()) return@withContext ""
        val file = resolveSafeFile(relativePath)
        if (!file.exists()) return@withContext ""
        file.readText(Charsets.UTF_8)
    }

    data class ImportedFileInfo(
        val displayName: String,
        val relativePath: String,
        val mimeType: String,
        val sizeBytes: Long
    )

    suspend fun copyFromUri(uri: Uri, fallbackMime: String = "application/octet-stream"): ImportedFileInfo =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val queriedName = queryDisplayName(uri)
            val resolvedMime = resolver.getType(uri)
                ?: guessMimeFromName(queriedName)
                ?: fallbackMime
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime)
                ?: queriedName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
                ?: "bin"
            val safeDisplayName = sanitizeDisplayName(
                queriedName.ifBlank { "dosya_${System.currentTimeMillis() % 10000}.$ext" }
            )
            val storageName = "f_${UUID.randomUUID().toString().replace("-", "").take(14)}.$ext"
            val target = resolveSafeFile(storageName)
            target.parentFile?.mkdirs()

            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: throw IOException("Seçilen dosya okunamadı.")

            ImportedFileInfo(
                displayName = safeDisplayName,
                relativePath = storageName,
                mimeType = resolvedMime,
                sizeBytes = target.length()
            )
        }

    suspend fun exportToUri(relativePath: String, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            val source = resolveSafeFile(relativePath)
            if (!source.exists()) return@withContext false
            context.contentResolver.openOutputStream(targetUri)?.use { output ->
                source.inputStream().use { input ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: return@withContext false
            true
        }

    suspend fun deleteFile(relativePath: String) = withContext(Dispatchers.IO) {
        if (relativePath.isBlank()) return@withContext
        runCatching {
            val target = resolveSafeFile(relativePath)
            if (target.exists()) {
                if (target.isDirectory) target.deleteRecursively() else target.delete()
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull().orEmpty()
    }

    private fun guessMimeFromName(name: String): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isBlank()) return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
    }

    companion object {
        private const val ROOT_FOLDER_NAME = "klasorler"

        fun sanitizeDisplayName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("""[/\\:*?"<>|\u0000]"""), "_")
                .trimStart('.')
            return cleaned.ifBlank { "Adsız" }.take(120)
        }
    }
}
