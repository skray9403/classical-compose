package com.classical.clone.data.lyrics

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

/**
 * Apple Music TTML parser ported from Laya's TtmlLyrics.kt (GPL-3.0) using Android XmlPullParser.
 * Adjacent timed <span> elements without whitespace merge into a single LyricWord with per-syllable timings.
 */
object TtmlParser {
    private val SKIPPED_ROLES = setOf("x-translation", "x-roman", "x-bg")

    fun looksLikeTtml(raw: String): Boolean =
        raw.contains("<tt", ignoreCase = true) || raw.contains("http://www.w3.org/ns/ttml", ignoreCase = true)

    fun parse(ttml: String): List<LyricLine> = runCatching {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(ttml))

        val lines = mutableListOf<Pair<LyricLine, String?>>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.equals("p", ignoreCase = true)) {
                val pBegin = parseTimeMs(parser.getAttributeValue(null, "begin"))
                val pEnd = parseTimeMs(parser.getAttributeValue(null, "end"))
                val agent = parser.getAttributeValue(null, "ttm:agent")
                    ?: parser.getAttributeValue(null, "agent")
                val parsed = parseParagraph(parser, pBegin, pEnd)
                if (parsed != null) {
                    lines.add(parsed to agent)
                }
            }
            event = parser.next()
        }

        if (lines.isEmpty()) return@runCatching emptyList()
        lines.sortBy { it.first.timeMs }

        // Detect duet voices: first agent on left (Start), second distinct agent on right (End)
        val firstAgent = lines.firstNotNullOfOrNull { it.second }
        val finalized = lines.mapIndexed { idx, (line, agent) ->
            val nextStart = lines.getOrNull(idx + 1)?.first?.timeMs
            val resolvedEnd = when {
                line.endMs > line.timeMs -> line.endMs
                nextStart != null && nextStart > line.timeMs -> nextStart
                else -> line.timeMs + 4_500L
            }
            val alignEnd = firstAgent != null && agent != null && agent != firstAgent
            line.copy(endMs = resolvedEnd, alignEnd = alignEnd)
        }
        finalized
    }.getOrDefault(emptyList())

    private sealed interface Piece {
        data class Timed(val beginMs: Long, val endMs: Long, val text: String) : Piece
        data object Break : Piece
    }

    private fun parseParagraph(parser: XmlPullParser, pBegin: Long?, pEnd: Long?): LyricLine? {
        val pieces = mutableListOf<Piece>()
        val rawText = StringBuilder()
        val bgBuilder = StringBuilder()
        val subBuilder = StringBuilder()
        var depth = 1
        val roleStack = ArrayDeque<String?>()
        var activeSpanBegin: Long? = null
        var activeSpanEnd: Long? = null

        fun currentRole(): String? = roleStack.lastOrNull { it != null }

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    val role = parser.getAttributeValue(null, "ttm:role")
                        ?: parser.getAttributeValue(null, "role")
                    roleStack.addLast(role)
                    if (currentRole() == null && parser.name.equals("span", ignoreCase = true)) {
                        activeSpanBegin = parseTimeMs(parser.getAttributeValue(null, "begin"))
                        activeSpanEnd = parseTimeMs(parser.getAttributeValue(null, "end"))
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty()
                    if (txt.isNotEmpty()) {
                        when (currentRole()) {
                            "x-bg" -> bgBuilder.append(txt)
                            "x-translation", "x-roman" -> subBuilder.append(txt)
                            null -> {
                                rawText.append(txt)
                                val sb = activeSpanBegin
                                val se = activeSpanEnd
                                if (sb != null && se != null) {
                                    val trimmed = txt.trim()
                                    if (txt.first().isWhitespace() && pieces.isNotEmpty()) pieces.add(Piece.Break)
                                    if (trimmed.isNotEmpty()) {
                                        pieces.add(Piece.Timed(sb, maxOf(sb, se), trimmed))
                                    }
                                    if (txt.last().isWhitespace()) pieces.add(Piece.Break)
                                } else if (txt.isBlank()) {
                                    pieces.add(Piece.Break)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (roleStack.isNotEmpty()) roleStack.removeLast()
                    if (parser.name.equals("span", ignoreCase = true)) {
                        activeSpanBegin = null
                        activeSpanEnd = null
                    }
                    depth--
                }
                XmlPullParser.END_DOCUMENT -> break
            }
        }

        val bgClean = bgBuilder.toString().replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }
        val subClean = subBuilder.toString().replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }

        val words = mergeIntoWords(pieces)
        if (words.isNotEmpty()) {
            val begin = pBegin?.let { minOf(it, words.first().startMs) } ?: words.first().startMs
            val end = maxOf(pEnd ?: 0L, words.last().endMs)
            return LyricLine(
                timeMs = begin,
                endMs = end,
                text = words.joinToString(" ") { it.text },
                words = words,
                bgText = bgClean,
                subText = subClean,
            )
        }

        val plain = rawText.toString().replace(Regex("\\s+"), " ").trim()
        val begin = pBegin ?: return null
        if (plain.isEmpty()) return null
        return LyricLine(
            timeMs = begin,
            endMs = pEnd?.takeIf { it > begin } ?: (begin + 4_000L),
            text = plain,
            words = emptyList(),
            bgText = bgClean,
            subText = subClean,
        )
    }

    private fun mergeIntoWords(pieces: List<Piece>): List<LyricWord> {
        val words = mutableListOf<LyricWord>()
        val group = mutableListOf<Piece.Timed>()

        fun flush() {
            if (group.isEmpty()) return
            val sb = StringBuilder()
            val syllables = mutableListOf<LyricSyllable>()
            for (part in group) {
                val startChar = sb.length
                sb.append(part.text)
                syllables.add(LyricSyllable(part.beginMs, part.endMs, startChar, sb.length))
            }
            val text = sb.toString()
            words.add(
                LyricWord(
                    startMs = group.first().beginMs,
                    endMs = group.maxOf { it.endMs },
                    text = text,
                    syllables = LyricSyllable.normalized(syllables, text.length),
                ),
            )
            group.clear()
        }

        for (piece in pieces) {
            when (piece) {
                is Piece.Timed -> group.add(piece)
                Piece.Break -> flush()
            }
        }
        flush()
        return words
    }

    fun parseTimeMs(raw: String?): Long? {
        val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (s.endsWith("s", ignoreCase = true)) {
            return (s.dropLast(1).toDoubleOrNull()?.times(1000.0))?.toLong()
        }
        val parts = s.split(":")
        return when (parts.size) {
            1 -> parts[0].toDoubleOrNull()?.times(1000.0)?.toLong()
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                m * 60_000L + (sec * 1000.0).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                (h * 3600L + m * 60L) * 1000L + (sec * 1000.0).toLong()
            }
            else -> null
        }
    }
}
