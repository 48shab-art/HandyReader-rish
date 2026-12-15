package com.wxn.reader.util.tts

import android.content.Context
import com.wxn.base.util.Logger
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class CachedChunkAudio(
    val audio: PcmAudio,
    val boundaries: List<EdgeBoundary>,
)

/**
 * Lookahead disk cache for synthesized TTS chunks, keyed by
 * (bookId, chapterIndex, chunkIndex, engine, voice).
 */
@Singleton
class TtsChunkCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    data class CacheKey(
        val bookId: Long,
        val chapterIndex: Int,
        val chunkIndex: Int,
        val engine: String,
        val voice: String,
    )

    private val rootDir: File by lazy {
        File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    }

    private val ioLock = Any()

    fun get(key: CacheKey): CachedChunkAudio? {
        val wavFile = wavFileFor(key)
        val metaFile = metaFileFor(key)
        if (!wavFile.exists() || wavFile.length() <= 44L) return null

        return try {
            val audio = readWavFile(wavFile) ?: return null
            val boundaries = readBoundaries(metaFile)
            val now = System.currentTimeMillis()
            wavFile.setLastModified(now)
            if (metaFile.exists()) metaFile.setLastModified(now)
            CachedChunkAudio(audio = audio, boundaries = boundaries)
        } catch (t: Throwable) {
            Logger.w("TtsChunkCache: failed reading chunk ${key.chunkIndex}: ${t.message}")
            null
        }
    }

    fun contains(key: CacheKey): Boolean {
        val wavFile = wavFileFor(key)
        return wavFile.exists() && wavFile.length() > 44L
    }

    fun put(
        key: CacheKey,
        audio: PcmAudio,
        boundaries: List<EdgeBoundary> = emptyList(),
    ) {
        if (audio.pcmBytes.isEmpty()) return
        synchronized(ioLock) {
            try {
                val wavFile = wavFileFor(key)
                wavFile.parentFile?.mkdirs()
                val tmpWav = File(wavFile.parentFile, "${wavFile.name}.tmp")
                writeWavFile(tmpWav, audio)
                if (wavFile.exists()) wavFile.delete()
                if (!tmpWav.renameTo(wavFile)) {
                    tmpWav.copyTo(wavFile, overwrite = true)
                    tmpWav.delete()
                }

                val metaFile = metaFileFor(key)
                if (boundaries.isNotEmpty()) {
                    val tmpMeta = File(metaFile.parentFile, "${metaFile.name}.tmp")
                    writeBoundaries(tmpMeta, boundaries)
                    if (metaFile.exists()) metaFile.delete()
                    if (!tmpMeta.renameTo(metaFile)) {
                        tmpMeta.copyTo(metaFile, overwrite = true)
                        tmpMeta.delete()
                    }
                } else if (metaFile.exists()) {
                    metaFile.delete()
                }

                trimToMaxSizeLocked(MAX_CACHE_BYTES)
            } catch (t: Throwable) {
                Logger.w("TtsChunkCache: failed writing chunk ${key.chunkIndex}: ${t.message}")
            }
        }
    }

    fun clearBook(bookId: Long) {
        synchronized(ioLock) {
            File(rootDir, "book_$bookId").deleteRecursively()
        }
    }

    private fun wavFileFor(key: CacheKey): File {
        val dir = File(
            File(File(rootDir, "book_${key.bookId}"), "ch_${key.chapterIndex}"),
            "${sanitizeSegment(key.engine)}_${sanitizeSegment(key.voice)}",
        )
        return File(dir, "chunk_${key.chunkIndex}.wav")
    }

    private fun metaFileFor(key: CacheKey): File {
        val dir = File(
            File(File(rootDir, "book_${key.bookId}"), "ch_${key.chapterIndex}"),
            "${sanitizeSegment(key.engine)}_${sanitizeSegment(key.voice)}",
        )
        return File(dir, "chunk_${key.chunkIndex}.meta.json")
    }

    private fun sanitizeSegment(raw: String): String {
        return raw.ifBlank { "default" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(64)
    }

    private fun writeBoundaries(file: File, boundaries: List<EdgeBoundary>) {
        val arr = JSONArray()
        for (b in boundaries) {
            arr.put(
                JSONObject().apply {
                    put("offsetMs", b.offsetMs)
                    put("durationMs", b.durationMs)
                    put("text", b.text)
                }
            )
        }
        val root = JSONObject().put("boundaries", arr)
        file.writeText(root.toString(), Charsets.UTF_8)
    }

    private fun readBoundaries(file: File): List<EdgeBoundary> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val arr = root.optJSONArray("boundaries") ?: return emptyList()
            val out = ArrayList<EdgeBoundary>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                out.add(
                    EdgeBoundary(
                        offsetMs = obj.optLong("offsetMs", 0L),
                        durationMs = obj.optLong("durationMs", 0L),
                        text = obj.optString("text", ""),
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun trimToMaxSizeLocked(maxBytes: Long) {
        val allFiles = rootDir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.toList()
        var totalSize = allFiles.sumOf { it.length() }
        if (totalSize <= maxBytes) return

        val sorted = allFiles.sortedBy { it.lastModified() }
        for (f in sorted) {
            if (totalSize <= (maxBytes * 0.8).toLong()) break
            val len = f.length()
            if (f.delete()) {
                totalSize -= len
            }
        }
    }

    companion object {
        private const val CACHE_DIR_NAME = "tts_audio_cache"
        private const val MAX_CACHE_BYTES = 100L * 1024L * 1024L

        fun writeWavFile(file: File, audio: PcmAudio) {
            val pcm = audio.pcmBytes
            val sampleRate = audio.sampleRate.coerceAtLeast(8000)
            val channels = audio.channelCount.coerceIn(1, 2)
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcm.size
            val chunkSize = 36 + dataSize

            val header = ByteArray(44)
            header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
            putIntLE(header, 4, chunkSize)
            header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
            header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
            putIntLE(header, 16, 16) // PCM fmt chunk size
            putShortLE(header, 20, 1) // PCM format
            putShortLE(header, 22, channels)
            putIntLE(header, 24, sampleRate)
            putIntLE(header, 28, byteRate)
            putShortLE(header, 32, blockAlign)
            putShortLE(header, 34, bitsPerSample)
            header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
            putIntLE(header, 40, dataSize)

            file.outputStream().use { out ->
                out.write(header)
                out.write(pcm)
            }
        }

        fun readWavFile(file: File): PcmAudio? {
            if (!file.exists() || file.length() <= 44L) return null
            val bytes = file.readBytes()
            return PcmAudioDecoder.decodeWavOrPcm(bytes, "audio/wav")
        }

        private fun putIntLE(buf: ByteArray, offset: Int, value: Int) {
            buf[offset] = (value and 0xFF).toByte()
            buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
            buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
            buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
        }

        private fun putShortLE(buf: ByteArray, offset: Int, value: Int) {
            buf[offset] = (value and 0xFF).toByte()
            buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        }
    }
}
