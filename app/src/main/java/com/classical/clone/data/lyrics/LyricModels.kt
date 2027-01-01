package com.classical.clone.data.lyrics

/**
 * Ported directly from Laya (https://github.com/impin2rex/Laya, GPL-3.0) LyricLine.kt.
 * Supports Apple Music TTML per-syllable timing, word-level sweep, and line-level LRC fallback.
 */
data class LyricSyllable(
    val startMs: Long,
    val endMs: Long,
    val startChar: Int,
    val endChar: Int,
) {
    companion object {
        fun normalized(parts: List<LyricSyllable>, length: Int): List<LyricSyllable> {
            val usable = parts
                .filter { it.endChar > it.startChar && it.startChar < length }
                .sortedBy { it.startChar }
            if (usable.size < 2) return emptyList()
            return usable.mapIndexed { index, part ->
                LyricSyllable(
                    startMs = part.startMs,
                    endMs = maxOf(part.startMs, part.endMs),
                    startChar = if (index == 0) 0 else part.startChar,
                    endChar = usable.getOrNull(index + 1)?.startChar ?: length,
                )
            }
        }
    }
}

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val syllables: List<LyricSyllable> = emptyList(),
) {
    fun charsSungAt(positionMs: Long): Float {
        if (positionMs <= startMs) return 0f
        if (positionMs >= endMs) return text.length.toFloat()
        if (syllables.isEmpty()) {
            val span = (endMs - startMs).coerceAtLeast(1L)
            return (positionMs - startMs).toFloat() / span * text.length
        }
        for (syllable in syllables) {
            if (positionMs < syllable.startMs) return syllable.startChar.toFloat()
            if (positionMs < syllable.endMs) {
                val span = (syllable.endMs - syllable.startMs).coerceAtLeast(1L)
                val through = (positionMs - syllable.startMs).toFloat() / span
                return syllable.startChar + through * (syllable.endChar - syllable.startChar)
            }
        }
        return text.length.toFloat()
    }
}

data class LyricLine(
    val timeMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val alignEnd: Boolean = false,
    val bgText: String? = null,
    val subText: String? = null,
) {
    val isWordSynced: Boolean get() = words.isNotEmpty()

    /**
     * Exact continuous character count revealed at [positionMs] for Laya's horizontal sweep.
     * Uses per-syllable / per-word timings when present (Apple Music TTML),
     * or smoothly sweeps across the line duration for line-synced LRC.
     */
    fun revealedChars(positionMs: Long): Float {
        if (positionMs <= timeMs) return 0f
        if (positionMs >= endMs) return text.length.toFloat()
        if (words.isEmpty()) {
            val span = (endMs - timeMs).coerceAtLeast(1L)
            return ((positionMs - timeMs).toFloat() / span).coerceIn(0f, 1f) * text.length
        }
        var offset = 0
        for (i in words.indices) {
            val w = words[i]
            if (positionMs < w.startMs) {
                return offset.toFloat()
            }
            if (positionMs < w.endMs) {
                return offset + w.charsSungAt(positionMs)
            }
            offset += w.text.length
            if (i < words.lastIndex) offset += 1 // space between words
        }
        return text.length.toFloat()
    }
}

data class LyricsFetchResult(
    val lines: List<LyricLine>,
    val source: String,
    val isWordSynced: Boolean,
)
