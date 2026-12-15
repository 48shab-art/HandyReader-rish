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
 */
object PcmAudioDecoder {

    private const val DEFAULT_SAMPLE_RATE = 24000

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
            return PcmAudio(bytes, rate, channels)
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

    private fun parseWav(bytes: ByteArray): PcmAudio {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var sampleRate = DEFAULT_SAMPLE_RATE
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataLength = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            val bodyStart = offset + 8
            if (chunkSize < 0 || bodyStart > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (bodyStart + 16 <= bytes.size) {
                        channels = buf.getShort(bodyStart + 2).toInt() and 0xFFFF
                        sampleRate = buf.getInt(bodyStart + 4)
                        bitsPerSample = buf.getShort(bodyStart + 14).toInt() and 0xFFFF
                    }
                }
                "data" -> {
                    dataOffset = bodyStart
                    dataLength = minOf(chunkSize, bytes.size - bodyStart)
                    break
                }
            }
            // RIFF chunks are word-aligned (padded to even byte count)
            val paddedSize = chunkSize + (chunkSize and 1)
            offset = bodyStart + paddedSize
        }

        if (dataOffset < 0 || dataLength <= 0) {
            // Fallback: strip standard 44-byte header
            return PcmAudio(bytes.copyOfRange(44, bytes.size), sampleRate, channels)
        }
        if (bitsPerSample != 16) {
            // Let MediaCodec handle unusual bit depths
            return decodeCompressedAudio(bytes)
        }
        return PcmAudio(
            pcmBytes = bytes.copyOfRange(dataOffset, dataOffset + dataLength),
            sampleRate = sampleRate.coerceAtLeast(8000),
            channelCount = channels.coerceIn(1, 2),
        )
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
