package com.wxn.reader.util.tts.offline

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.wxn.base.util.Logger
import com.wxn.reader.R
import com.wxn.reader.util.tts.PcmAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class ExportedAudiobook(
    val audioFileName: String,
    val lrcFileName: String,
    val audioUri: Uri,
    val lrcUri: Uri?,
    val audioMimeType: String,
    val savedPath: String,
)

/**
 * Stitches a downloaded chapter's PCM/WAV chunks from `audio_pool/` into a shareable/saveable
 * `.m4a` (AAC) audiobook file (falling back to `.wav` if AAC encoding is unavailable) plus a
 * companion `.lrc` synced-lyrics file built from `manifest.json`, saved to
 * `Downloads/HandyReader/Audiobooks/` via MediaStore.
 */
object AudiobookExporter {

    private const val RELATIVE_EXPORT_DIR = "HandyReader/Audiobooks"
    private const val EXPORT_CHANNEL_ID = "handyreader_audiobook_export"

    suspend fun exportChapter(
        context: Context,
        offlineRepo: OfflineTtsRepository,
        bookId: Long,
        chapterIndex: Int,
        bookTitle: String,
        bookAuthor: String,
        chapterTitle: String,
        paragraphTexts: Map<Int, String> = emptyMap(),
        engine: String? = null,
        voice: String? = null,
    ): Result<ExportedAudiobook> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = offlineRepo.loadManifest(bookId, chapterIndex, engine, voice)
                ?: error("Chapter audio manifest not found.")
            val sortedChunks = manifest.chunks.sortedBy { it.chunkIndex }
            if (sortedChunks.isEmpty()) {
                error("No audio chunks found for this chapter.")
            }

            val pcmChunks = ArrayList<PcmAudio>(sortedChunks.size)
            for (mc in sortedChunks) {
                val audio = offlineRepo.loadChunkAudio(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    chunkIndex = mc.chunkIndex,
                    engine = manifest.engine,
                    voice = manifest.voice,
                ) ?: error("Missing audio chunk #${mc.chunkIndex}.")
                pcmChunks.add(audio)
            }

            val targetRate = pcmChunks.first().sampleRate.coerceAtLeast(8000)
            val targetChannels = pcmChunks.first().channelCount.coerceIn(1, 2)
            val stitchedPcmStream = ByteArrayOutputStream()
            for (chunkAudio in pcmChunks) {
                stitchedPcmStream.write(chunkAudio.pcmBytes)
            }
            val stitchedPcm = stitchedPcmStream.toByteArray()
            if (stitchedPcm.isEmpty()) {
                error("Chapter audio is empty.")
            }

            val safeBook = sanitizeFileName(bookTitle.ifBlank { "Book_$bookId" }, 48)
            val safeChapter = sanitizeFileName(
                chapterTitle.ifBlank { manifest.chapterTitle }.ifBlank { "Chapter_${chapterIndex + 1}" },
                48,
            )
            val baseName = "${safeBook}_Ch${String.format(Locale.US, "%03d", chapterIndex + 1)}_$safeChapter"

            val tempM4a = File(context.cacheDir, "$baseName.tmp.m4a")
            val encodedM4a = runCatching {
                encodePcmToAacM4a(
                    pcmBytes = stitchedPcm,
                    sampleRate = targetRate,
                    channelCount = targetChannels,
                    outFile = tempM4a,
                )
            }.getOrDefault(false)

            val audioFileName: String
            val audioMime: String
            val audioSourceFile: File
            if (encodedM4a && tempM4a.exists() && tempM4a.length() > 0L) {
                audioFileName = "$baseName.m4a"
                audioMime = "audio/mp4"
                audioSourceFile = tempM4a
            } else {
                tempM4a.delete()
                val tempWav = File(context.cacheDir, "$baseName.tmp.wav")
                writeWavFile(tempWav, stitchedPcm, targetRate, targetChannels)
                audioFileName = "$baseName.wav"
                audioMime = "audio/wav"
                audioSourceFile = tempWav
            }

            val audioUri = try {
                saveFileToDownloads(
                    context = context,
                    sourceFile = audioSourceFile,
                    displayName = audioFileName,
                    mimeType = audioMime,
                )
            } finally {
                audioSourceFile.delete()
            }

            val lrcContent = buildLrcFromManifest(
                manifest = manifest,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                chapterTitle = chapterTitle.ifBlank { manifest.chapterTitle },
                paragraphTexts = paragraphTexts,
            )
            val lrcFileName = "$baseName.lrc"
            val lrcUri = runCatching {
                saveBytesToDownloads(
                    context = context,
                    bytes = lrcContent.toByteArray(Charsets.UTF_8),
                    displayName = lrcFileName,
                    mimeType = "application/octet-stream",
                )
            }.onFailure { err ->
                Logger.w("AudiobookExporter: LRC export failed: ${err.message}")
            }.getOrNull()

            val exported = ExportedAudiobook(
                audioFileName = audioFileName,
                lrcFileName = lrcFileName,
                audioUri = audioUri,
                lrcUri = lrcUri,
                audioMimeType = audioMime,
                savedPath = "Download/$RELATIVE_EXPORT_DIR/$audioFileName",
            )
            showExportCompleteNotification(context, exported)
            exported
        }
    }

    private fun buildLrcFromManifest(
        manifest: OfflineChapterManifest,
        bookTitle: String,
        bookAuthor: String,
        chapterTitle: String,
        paragraphTexts: Map<Int, String>,
    ): String = buildString {
        if (chapterTitle.isNotBlank()) append("[ti:").append(chapterTitle).append("]\n")
        if (bookTitle.isNotBlank()) append("[al:").append(bookTitle).append("]\n")
        if (bookAuthor.isNotBlank()) append("[ar:").append(bookAuthor).append("]\n")
        append("[by:HandyReader]\n")

        val mappings = manifest.paragraphMappings.sortedBy { it.startMsInChapter }
        if (mappings.isNotEmpty()) {
            for (pm in mappings) {
                val ts = formatLrcTimestamp(pm.startMsInChapter)
                val lineText = paragraphTexts[pm.paragraphIndex]
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "Paragraph ${pm.paragraphIndex + 1}"
                append(ts).append(lineText).append('\n')
            }
        } else {
            for (mc in manifest.chunks.sortedBy { it.chunkIndex }) {
                for (st in mc.sentenceTimings) {
                    val ts = formatLrcTimestamp(mc.startMsInChapter + st.startMs)
                    val lineText = paragraphTexts[st.paragraphIndex]
                        ?.replace(Regex("\\s+"), " ")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: "Paragraph ${st.paragraphIndex + 1}"
                    append(ts).append(lineText).append('\n')
                }
            }
        }
    }

    private fun formatLrcTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centis = (safe % 1000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centis)
    }

    private fun encodePcmToAacM4a(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channelCount: Int,
        outFile: File,
    ): Boolean {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                channelCount,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            val bytesPerFrame = 2 * channelCount
            var inputOffset = 0
            var inputDone = false
            var outputDone = false
            var ptsUs = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            if (inputOffset >= pcmBytes.size) {
                                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val toWrite = minOf(inBuf.remaining(), pcmBytes.size - inputOffset)
                                val alignedWrite = (toWrite / bytesPerFrame) * bytesPerFrame
                                if (alignedWrite > 0) {
                                    inBuf.put(pcmBytes, inputOffset, alignedWrite)
                                    val frames = (alignedWrite / bytesPerFrame).toLong()
                                    codec.queueInputBuffer(inIdx, 0, alignedWrite, ptsUs, 0)
                                    ptsUs += (frames * 1_000_000L) / sampleRate
                                    inputOffset += alignedWrite
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                }
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            if (muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            return muxerStarted
        } catch (t: Throwable) {
            Logger.w("AudiobookExporter AAC encode fallback to WAV: ${t.message}")
            return false
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun writeWavFile(
        outFile: File,
        pcmBytes: ByteArray,
        sampleRate: Int,
        channelCount: Int,
    ) {
        val totalDataLen = pcmBytes.size + 36
        val byteRate = sampleRate * channelCount * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channelCount.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channelCount * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes.size)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }

    private fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
    ): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$RELATIVE_EXPORT_DIR")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore entry for $displayName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Failed to open MediaStore output stream")
                val clearPending = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, clearPending, null, null)
                return uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(downloadsDir, RELATIVE_EXPORT_DIR).apply { mkdirs() }
            val destFile = File(targetDir, displayName)
            sourceFile.copyTo(destFile, overwrite = true)
            return Uri.fromFile(destFile)
        }
    }

    private fun showExportCompleteNotification(context: Context, exported: ExportedAudiobook) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                EXPORT_CHANNEL_ID,
                context.getString(R.string.tts_export_audiobook),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            nm.createNotificationChannel(channel)
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(exported.audioUri, exported.audioMimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val viewPi = PendingIntent.getActivity(
            context,
            exported.audioFileName.hashCode(),
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = exported.audioMimeType
                putExtra(Intent.EXTRA_STREAM, exported.audioUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            context.getString(R.string.tts_export_share),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val sharePi = PendingIntent.getActivity(
            context,
            exported.audioFileName.hashCode() + 1,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, EXPORT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.tts_export_audiobook))
            .setContentText(exported.savedPath)
            .setStyle(NotificationCompat.BigTextStyle().bigText(exported.savedPath))
            .setContentIntent(viewPi)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.tts_export_share), sharePi)
            .build()

        nm.notify(44000 + (exported.audioFileName.hashCode() and 0x3FFF), notif)
    }

    private fun saveBytesToDownloads(
        context: Context,
        bytes: ByteArray,
        displayName: String,
        mimeType: String,
    ): Uri {
        val temp = File(context.cacheDir, "$displayName.tmp")
        return try {
            temp.writeBytes(bytes)
            saveFileToDownloads(context, temp, displayName, mimeType)
        } finally {
            temp.delete()
        }
    }

    private fun sanitizeFileName(raw: String, maxLen: Int): String {
        return raw.trim()
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .take(maxLen)
            .ifEmpty { "Audiobook" }
    }
}
