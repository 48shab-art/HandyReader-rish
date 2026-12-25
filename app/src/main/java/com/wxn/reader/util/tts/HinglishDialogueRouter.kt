package com.wxn.reader.util.tts

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Splits prose containing Devanagari or quoted Hindi/Hinglish dialogue into sequential spans
 * tagged with whether the primary narrator voice or the secondary Hindi dialogue voice
 * should speak each span.
 */
object HinglishDialogueRouter {

    data class VoiceRoutedSpan(
        val text: String,
        val isHindiDialogue: Boolean,
    )

    data class DialogueTurn(
        val text: String,
        val isCharacter: Boolean,
    )

    private val devanagariRegex = Regex("[\\u0900-\\u097F]")
    private val quotedSegmentRegex = Regex("([\"“«][^\"”»\\n]{2,500}[\"”»])")
    private val wordTokenizerRegex = Regex("[A-Za-z']+")

    // Unambiguous Romanized Hindi / Hinglish markers (excluding English words like "the", "par", "main", "hi")
    private val hinglishMarkers = setOf(
        "hai", "hain", "hoon", "hun", "kya", "kyun", "kyu", "kyunki",
        "nahi", "naheen", "nhi", "haan", "hanji", "accha", "achha", "acha",
        "theek", "thik", "chalo", "bolo", "karo", "karna", "karke",
        "raha", "rahi", "rahe", "tum", "tumhe", "tumhara", "aap", "aapka",
        "aapko", "hum", "humara", "humne", "mera", "meri", "mere",
        "tera", "teri", "tere", "bhaiya", "didi", "yaar", "arre", "arey",
        "arrey", "abey", "oye", "suno", "dekho", "samjhe", "samjho",
        "matlab", "kahan", "kidhar", "kaise", "kaisi", "kaisa", "bahut",
        "bohot", "thoda", "thodi", "zyada", "kuch", "bilkul", "zaroor",
        "shukriya", "dhanyavaad", "namaste", "namaskar", "sahab", "sahib",
        "lekin", "magar", "phir", "toh", "abhi", "batao", "baat",
        "ghar", "paani", "khana", "dil", "pyaar", "duniya", "zindagi",
        "waqt", "subah", "shaam", "raat", "bhai", "beta", "beti",
        "kaun", "kab", "kyon", "mujhe", "mujhse", "tujhe", "isko", "usko",
        "yahan", "wahan", "sab", "koi", "apna", "apni", "apne",
    )

    fun containsDevanagari(text: String): Boolean = devanagariRegex.containsMatchIn(text)

    fun looksLikeHinglishDialogue(text: String): Boolean {
        if (containsDevanagari(text)) return true
        val tokens = wordTokenizerRegex.findAll(text.lowercase()).map { it.value }.toList()
        if (tokens.isEmpty()) return false
        var hits = 0
        for (token in tokens) {
            if (token in hinglishMarkers) {
                hits++
                if (hits >= 2) return true
            }
        }
        // Single strong greeting/exclamation/particle in short dialogue quotes
        return hits == 1 && tokens.size <= 5
    }

    fun splitForDualVoice(text: String): List<VoiceRoutedSpan> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()

        val rawSpans = ArrayList<VoiceRoutedSpan>()
        val lines = clean.split('\n')

        for (lineIdx in lines.indices) {
            val line = lines[lineIdx]
            if (line.isBlank()) continue
            val lineHasQuote = quotedSegmentRegex.containsMatchIn(line)
            if (!lineHasQuote) {
                rawSpans.add(
                    VoiceRoutedSpan(
                        text = line,
                        isHindiDialogue = looksLikeHinglishDialogue(line),
                    )
                )
            } else {
                var cursor = 0
                for (match in quotedSegmentRegex.findAll(line)) {
                    val start = match.range.first
                    val end = match.range.last + 1
                    if (start > cursor) {
                        val before = line.substring(cursor, start).trim()
                        if (before.isNotEmpty()) {
                            rawSpans.add(
                                VoiceRoutedSpan(
                                    text = before,
                                    isHindiDialogue = containsDevanagari(before),
                                )
                            )
                        }
                    }
                    val quoted = match.value.trim()
                    if (quoted.isNotEmpty()) {
                        rawSpans.add(
                            VoiceRoutedSpan(
                                text = quoted,
                                isHindiDialogue = looksLikeHinglishDialogue(quoted),
                            )
                        )
                    }
                    cursor = end
                }
                if (cursor < line.length) {
                    val tail = line.substring(cursor).trim()
                    if (tail.isNotEmpty()) {
                        rawSpans.add(
                            VoiceRoutedSpan(
                                text = tail,
                                isHindiDialogue = containsDevanagari(tail),
                            )
                        )
                    }
                }
            }
        }

        if (rawSpans.isEmpty()) {
            return listOf(VoiceRoutedSpan(clean, isHindiDialogue = false))
        }

        // Merge consecutive spans routed to the same voice to minimize API roundtrips
        val merged = ArrayList<VoiceRoutedSpan>(rawSpans.size)
        for (span in rawSpans) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.isHindiDialogue == span.isHindiDialogue) {
                merged[merged.lastIndex] = prev.copy(text = "${prev.text} ${span.text}".trim())
            } else {
                merged.add(span)
            }
        }
        return merged
    }

    /**
     * Splits prose into sequential Narrator / Character turns for general Dual-Voice synthesis:
     * only quoted dialogue segments become `Character` turns, while narration (including
     * unquoted Devanagari words, names, or Hindi prose) always stays on the `Narrator` voice
     * so Edge `*MultilingualNeural` male voices never flip to female on narration.
     */
    fun splitNarratorCharacterTurns(text: String): List<DialogueTurn> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()

        val rawTurns = ArrayList<DialogueTurn>()
        val lines = clean.split('\n')

        for (line in lines) {
            if (line.isBlank()) continue
            val lineHasQuote = quotedSegmentRegex.containsMatchIn(line)
            if (!lineHasQuote) {
                rawTurns.add(
                    DialogueTurn(
                        text = line.trim(),
                        isCharacter = false,
                    )
                )
            } else {
                var cursor = 0
                for (match in quotedSegmentRegex.findAll(line)) {
                    val start = match.range.first
                    val end = match.range.last + 1
                    if (start > cursor) {
                        val before = line.substring(cursor, start).trim()
                        if (before.isNotEmpty()) {
                            rawTurns.add(
                                DialogueTurn(
                                    text = before,
                                    isCharacter = false,
                                )
                            )
                        }
                    }
                    val quoted = match.value.trim()
                    if (quoted.isNotEmpty()) {
                        rawTurns.add(
                            DialogueTurn(
                                text = quoted,
                                isCharacter = true,
                            )
                        )
                    }
                    cursor = end
                }
                if (cursor < line.length) {
                    val tail = line.substring(cursor).trim()
                    if (tail.isNotEmpty()) {
                        rawTurns.add(
                            DialogueTurn(
                                text = tail,
                                isCharacter = false,
                            )
                        )
                    }
                }
            }
        }

        if (rawTurns.isEmpty()) {
            return listOf(DialogueTurn(clean, isCharacter = false))
        }

        val merged = ArrayList<DialogueTurn>(rawTurns.size)
        for (turn in rawTurns) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.isCharacter == turn.isCharacter) {
                merged[merged.lastIndex] = prev.copy(text = "${prev.text} ${turn.text}".trim())
            } else {
                merged.add(turn)
            }
        }
        return merged
    }

    fun formatMultiSpeakerScript(turns: List<DialogueTurn>): String {
        return turns.joinToString("\n") { turn ->
            val speaker = if (turn.isCharacter) "Character" else "Narrator"
            "$speaker: ${turn.text}"
        }
    }

    /**
     * Concatenates multiple PCM segments, converting sample rates / channel counts to match
     * the first segment's PCM format so AudioTrack and WAV outputs stay clean and artifact-free.
     */
    fun concatenatePcm(segments: List<PcmAudio>): PcmAudio {
        if (segments.isEmpty()) {
            return PcmAudio(ByteArray(0), 24000, 1)
        }
        if (segments.size == 1) return segments.first()

        val targetRate = segments.first().sampleRate.coerceAtLeast(8000)
        val targetChannels = segments.first().channelCount.coerceIn(1, 2)
        val normalized = segments.map { seg ->
            normalizePcm(seg, targetRate, targetChannels)
        }.filter { it.isNotEmpty() }
        if (normalized.isEmpty()) {
            return PcmAudio(ByteArray(0), targetRate, targetChannels)
        }
        val totalSize = normalized.sumOf { it.size }
        val out = ByteArray(totalSize)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        val bytesPerFrame = 2 * targetChannels
        val fadeFrames = ((targetRate * 12) / 1000).coerceAtLeast(1)

        var offset = 0
        for ((idx, bytes) in normalized.withIndex()) {
            bytes.copyInto(out, destinationOffset = offset)
            val segFrames = bytes.size / bytesPerFrame
            if (segFrames > 1) {
                val applyFadeIn = idx > 0
                val applyFadeOut = idx < normalized.lastIndex
                val actualFade = minOf(fadeFrames, segFrames / 2)
                if (actualFade > 0) {
                    if (applyFadeIn) {
                        for (f in 0 until actualFade) {
                            val gain = f.toFloat() / actualFade.toFloat()
                            for (ch in 0 until targetChannels) {
                                val bytePos = offset + (f * targetChannels + ch) * 2
                                val sample = outBuf.getShort(bytePos).toInt()
                                outBuf.putShort(bytePos, (sample * gain).toInt().toShort())
                            }
                        }
                    }
                    if (applyFadeOut) {
                        val fadeStartFrame = segFrames - actualFade
                        for (f in 0 until actualFade) {
                            val gain = (actualFade - 1 - f).toFloat() / actualFade.toFloat()
                            val frameIdx = fadeStartFrame + f
                            for (ch in 0 until targetChannels) {
                                val bytePos = offset + (frameIdx * targetChannels + ch) * 2
                                val sample = outBuf.getShort(bytePos).toInt()
                                outBuf.putShort(bytePos, (sample * gain).toInt().toShort())
                            }
                        }
                    }
                }
            }
            offset += bytes.size
        }
        return PcmAudio(
            pcmBytes = out,
            sampleRate = targetRate,
            channelCount = targetChannels,
        )
    }

    private fun normalizePcm(audio: PcmAudio, targetRate: Int, targetChannels: Int): ByteArray {
        val srcRate = audio.sampleRate.coerceAtLeast(8000)
        val srcChannels = audio.channelCount.coerceIn(1, 2)
        if (srcRate == targetRate && srcChannels == targetChannels) {
            return audio.pcmBytes
        }

        val srcFrames = audio.pcmBytes.size / (2 * srcChannels)
        if (srcFrames <= 0) return ByteArray(0)

        val srcBuf = ByteBuffer.wrap(audio.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val monoSamples = ShortArray(srcFrames)
        for (i in 0 until srcFrames) {
            monoSamples[i] = if (srcChannels == 1) {
                srcBuf.getShort(i * 2)
            } else {
                val l = srcBuf.getShort(i * 4).toInt()
                val r = srcBuf.getShort(i * 4 + 2).toInt()
                ((l + r) / 2).toShort()
            }
        }

        val dstFrames = if (srcRate == targetRate) {
            srcFrames
        } else {
            ((srcFrames.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
        }
        val out = ByteArray(dstFrames * 2 * targetChannels)
        val dstBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until dstFrames) {
            val sample: Short = if (srcRate == targetRate) {
                monoSamples[i]
            } else {
                val srcPos = (i.toDouble() * srcRate) / targetRate
                val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
                val idx1 = (idx0 + 1).coerceIn(0, srcFrames - 1)
                val frac = srcPos - idx0
                (monoSamples[idx0] * (1.0 - frac) + monoSamples[idx1] * frac).toInt().toShort()
            }
            if (targetChannels == 1) {
                dstBuf.putShort(sample)
            } else {
                dstBuf.putShort(sample)
                dstBuf.putShort(sample)
            }
        }
        return out
    }
}
