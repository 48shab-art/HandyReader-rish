package com.wxn.reader.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File

object PublicDocumentsMirror {
    private const val SUBFOLDER = "HandyReader"

    fun mirrorBytes(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        extension: String,
    ): Boolean {
        val safeName = fileName.trim().ifEmpty { "untitled_note.$extension" }
        val mimeType = when (extension.lowercase()) {
            "md", "markdown" -> "text/markdown"
            "html", "htm" -> "text/html"
            else -> "text/plain"
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mirrorViaMediaStore(context, safeName, bytes, mimeType)
        } else {
            mirrorViaLegacyDocuments(safeName, bytes)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mirrorViaMediaStore(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri("external")
            val relPathWithSlash = "${Environment.DIRECTORY_DOCUMENTS}/$SUBFOLDER/"
            val relPathNoSlash = "${Environment.DIRECTORY_DOCUMENTS}/$SUBFOLDER"

            val existingUri = runCatching {
                resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND (${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?)",
                    arrayOf(fileName, relPathWithSlash, relPathNoSlash),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        ContentUris.withAppendedId(collection, cursor.getLong(0))
                    } else {
                        null
                    }
                }
            }.getOrNull()

            if (existingUri != null) {
                val updated = runCatching {
                    resolver.openOutputStream(existingUri, "wt")?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } != null
                }.getOrDefault(false)
                if (updated) return@runCatching true
            }

            fun insertWithMime(targetMime: String) = resolver.insert(
                collection,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, targetMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPathWithSlash)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                },
            )

            val candidateUri = insertWithMime(mimeType)
                ?: if (mimeType != "text/plain") insertWithMime("text/plain") else null
            val insertedUri = candidateUri ?: return@runCatching false

            val wrote = runCatching {
                resolver.openOutputStream(insertedUri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } != null
            }.getOrDefault(false)

            runCatching {
                resolver.update(
                    insertedUri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
            }
            wrote
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun mirrorViaLegacyDocuments(
        fileName: String,
        bytes: ByteArray,
    ): Boolean {
        return runCatching {
            val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val targetDir = File(docsDir, SUBFOLDER).apply { if (!exists()) mkdirs() }
            File(targetDir, fileName).writeBytes(bytes)
            true
        }.getOrDefault(false)
    }
}
