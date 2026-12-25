package com.wxn.reader.util.tts

import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class PcmAudio(
    val pcmBytes: ByteArray,
    val sampleRate: Int,
    val channelCount: Int = 1,
)

/**
 * Decodes Gemini (WAV / raw L16 PCM / compressed) and Edge TTS (MP3) audio payloads
 * into uniform 16-bit little-endian PCM suitable for gapless AudioTrack playback.
 * Handles streaming WAV sizes (0xFFFFFFFF), WAVE_FORMAT_EXTENSIBLE (0xFFFE), IEEE float WAVs,
 * and trailing C2PA / JUMBF metadata chunks cleanly so voices like Sulafat never click or distort.
 */
object PcmAudioDecoder {

    private const val DEFAULT_SAMPLE_RATE = 24000
    private const val WAVE_FORMAT_PCM = 1
    private const val WAVE_FORMAT_IEEE_FLOAT = 3
    private const val WAVE_FORMAT_EXTENSIBLE = 0xFFFE

    fun decodeWavOrPcm(bytes: ByteArray, mimeType: String?): PcmAudio {
        if (bytes.isEmpty()) {
            throw TtsSynthesisException("Received empty audio payload.")
        }

        if (isRiffWave(bytes)) {
            return parseWav(bytes)
        }

        val lowerMime = mimeType.orEmpty().lowercase()
        if (lowerMime.contains("l16") || lowerMime.contains("pcm")) {
            val rate = Regex("rate=(\\d+)").find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: DEFAULT_SAMPLE_RATE
            val channels = Regex("channels=(\\d+)").find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: 1
            val safeChannels = channels.coerceIn(1, 2)
            val blockAlign = 2 * safeChannels
            val c2paCut = findTrailingMetadataOffset(bytes, 0)
            val validLen = (c2paCut - (c2paCut % blockAlign)).coerceAtLeast(0)
            val cleaned = if (validLen == bytes.size) bytes else bytes.copyOfRange(0, validLen)
            return PcmAudio(cleaned, rate.coerceAtLeast(8000), safeChannels)
        }

        return decodeCompressedAudio(bytes)
    }

    fun decodeCompressedAudio(encodedBytes: ByteArray): PcmAudio {
        if (encodedBytes.isEmpty()) {
            throw TtsSynthesisException("Received empty audio stream.")
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(ByteArrayMediaDataSource(encodedBytes))
            val trackIndex = findAudioTrackIndex(extractor)
            if (trackIndex < 0) {
                throw TtsSynthesisException("Audio stream contains no playable track.")
            }
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw TtsSynthesisException("Unknown audio codec format.")

            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                DEFAULT_SAMPLE_RATE
            }
            var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val pcmOut = ByteArrayOutputStream(encodedBytes.size * 4)
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var idleSpinCount = 0

            while (!outputDone && idleSpinCount < 400) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        val sampleSize = if (inputBuffer != null) {
                            extractor.readSampleData(inputBuffer, 0)
                        } else {
                            -1
                        }
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                sampleSize,
                                extractor.sampleTime.coerceAtLeast(0L),
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outputIndex >= 0 -> {
                        idleSpinCount = 0
                        val outBuf = codec.getOutputBuffer(outputIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.get(chunk)
                            pcmOut.write(chunk)
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (inputDone) {
                            idleSpinCount++
                        }
                    }
                }
            }

            val pcmBytes = pcmOut.toByteArray()
            if (pcmBytes.isEmpty()) {
                throw TtsSynthesisException("Decoded audio was empty.")
            }
            return PcmAudio(pcmBytes, sampleRate, channelCount)
        } finally {
            try {
                codec?.stop()
            } catch (_: Throwable) {
            }
            try {
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                extractor.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun isRiffWave(bytes: ByteArray): Boolean {
        return bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
    }

    internal fun parseWav(bytes: ByteArray): PcmAudio {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var audioFormat = WAVE_FORMAT_PCM
        var sampleRate = DEFAULT_SAMPLE_RATE
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataLength = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val rawChunkSize = buf.getInt(offset + 4).toLong() and 0xFFFFFFFFL
            val bodyStart = offset + 8
            if (bodyStart > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (bodyStart + 16 <= bytes.size) {
                        audioFormat = buf.getShort(bodyStart).toInt() and 0xFFFF
                        channels = buf.getShort(bodyStart + 2).toInt() and 0xFFFF
                        sampleRate = buf.getInt(bodyStart + 4)
                        bitsPerSample = buf.getShort(bodyStart + 14).toInt() and 0xFFFF
                        if (audioFormat == WAVE_FORMAT_EXTENSIBLE && bodyStart + 40 <= bytes.size) {
                            audioFormat = buf.getShort(bodyStart + 24).toInt() and 0xFFFF
                        }
                    }
                }
                "data" -> {
                    dataOffset = bodyStart
                    val available = bytes.size - bodyStart
                    dataLength = if (rawChunkSize == 0xFFFFFFFFL || rawChunkSize == 0L || rawChunkSize > available.toLong()) {
                        // Streaming / indeterminate WAV size: guard against trailing C2PA/JUMBF blocks
                        findTrailingMetadataOffset(bytes, bodyStart) - bodyStart
                    } else {
                        rawChunkSize.toInt().coerceIn(0, available)
                    }
                    break
                }
            }

            if (rawChunkSize == 0xFFFFFFFFL || rawChunkSize > (bytes.size - bodyStart).toLong()) {
                break
            }
            // RIFF chunks are word-aligned (padded to even byte count)
            val paddedSize = rawChunkSize + (rawChunkSize and 1L)
            val nextOffset = bodyStart.toLong() + paddedSize
            if (nextOffset <= offset.toLong() || nextOffset > bytes.size.toLong()) break
            offset = nextOffset.toInt()
        }

        val safeRate = sampleRate.coerceAtLeast(8000)
        val safeChannels = channels.coerceIn(1, 2)

        if (dataOffset < 0 || dataLength <= 0) {
            val fallbackEnd = findTrailingMetadataOffset(bytes, 44)
            val blockAlign = 2 * safeChannels
            val rawLen = (fallbackEnd - 44).coerceAtLeast(0)
            val alignedLen = rawLen - (rawLen % blockAlign)
            return PcmAudio(bytes.copyOfRange(44, 44 + alignedLen), safeRate, safeChannels)
        }

        if (audioFormat == WAVE_FORMAT_IEEE_FLOAT && bitsPerSample == 32) {
            val blockAlign = 4 * safeChannels
            val alignedLen = dataLength - (dataLength % blockAlign)
            val sampleCount = alignedLen / 4
            val pcmOut = ByteArray(sampleCount * 2)
            val outBuf = ByteBuffer.wrap(pcmOut).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                val f = buf.getFloat(dataOffset + i * 4).coerceIn(-1f, 1f)
                val s = (f * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                outBuf.putShort(i * 2, s)
            }
            return PcmAudio(pcmOut, safeRate, safeChannels)
        }

        if (bitsPerSample != 16 || (audioFormat != WAVE_FORMAT_PCM && audioFormat != 0)) {
            return decodeCompressedAudio(bytes)
        }

        val blockAlign = 2 * safeChannels
        val alignedLen = dataLength - (dataLength % blockAlign)
        return PcmAudio(
            pcmBytes = bytes.copyOfRange(dataOffset, dataOffset + alignedLen),
            sampleRate = safeRate,
            channelCount = safeChannels,
        )
    }

    /**
     * Scans the tail of an indeterminate/unbounded stream for known trailing RIFF/C2PA/JUMBF
     * metadata chunk signatures (`c2pa`, `jumb`, `JUMB`, `id3 `, `ID3`, `LIST`, `META`, `PAD `)
     * so non-audio bytes are never decoded as PCM samples.
     */
    private fun findTrailingMetadataOffset(bytes: ByteArray, startOffset: Int): Int {
        val safeStart = startOffset.coerceIn(0, bytes.size)
        if (bytes.size - safeStart < 16) return bytes.size
        // Scan up to 512 KB from the tail for C2PA/JUMBF boxes or validated RIFF trailer chunks.
        val scanStart = maxOf(safeStart, bytes.size - 524_288)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val c2paMarkers = arrayOf("jumb", "JUMB", "c2pa")
        val riffTrailerMarkers = arrayOf("id3 ", "LIST", "META", "PAD ", "fact")

        for (i in scanStart..(bytes.size - 8)) {
            // Check JUMBF / C2PA box markers
            for (m in c2paMarkers) {
                if (matchesAscii(bytes, i, m)) {
                    val boxStart = if ((m == "jumb" || m == "JUMB") && i >= safeStart + 4) i - 4 else i
                    return boxStart.coerceAtLeast(safeStart)
                }
            }
            // Check ID3v2 header signature ("ID3" + major version 2..4 + rev 0)
            if (bytes[i] == 'I'.code.toByte() &&
                bytes[i + 1] == 'D'.code.toByte() &&
                bytes[i + 2] == '3'.code.toByte() &&
                (bytes[i + 3].toInt() and 0xFF) in 2..4 &&
                bytes[i + 4].toInt() == 0
            ) {
                return i.coerceAtLeast(safeStart)
            }
            // Check RIFF subchunk trailers only when their declared LE chunk size fits remaining bytes
            for (m in riffTrailerMarkers) {
                if (matchesAscii(bytes, i, m)) {
                    val chunkSize = buf.getInt(i + 4).toLong() and 0xFFFFFFFFL
                    val remaining = (bytes.size - (i + 8)).toLong()
                    if (chunkSize in 1L..remaining && i + 8 + chunkSize.toInt() <= bytes.size) {
                        return i.coerceAtLeast(safeStart)
                    }
                }
            }
        }
        return bytes.size
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, tag: String): Boolean {
        return bytes[offset] == tag[0].code.toByte() &&
            bytes[offset + 1] == tag[1].code.toByte() &&
            bytes[offset + 2] == tag[2].code.toByte() &&
            bytes[offset + 3] == tag[3].code.toByte()
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)
            if (mime != null && mime.startsWith("audio/")) {
                return i
            }
        }
        return -1
    }

    private class ByteArrayMediaDataSource(
        private val data: ByteArray,
    ) : MediaDataSource() {
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position < 0 || position >= data.size) return -1
            val available = (data.size - position).toInt()
            val toRead = minOf(size, available)
            System.arraycopy(data, position.toInt(), buffer, offset, toRead)
            return toRead
        }

        override fun getSize(): Long = data.size.toLong()

        override fun close() = Unit
    }
}
