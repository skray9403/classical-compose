package com.classical.clone.data.lyrics

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Apple Music TTML parser using standard JDK/Android DOM DocumentBuilderFactory
 * (works identically on Android devices and JVM unit tests).
 * Adjacent timed <span> elements without whitespace merge into a single LyricWord with per-syllable timings,
 * while nested ttm:role="x-bg" and "x-translation"/"x-roman" spans are extracted cleanly.
 */
object TtmlParser {
    fun looksLikeTtml(raw: String): Boolean =
        raw.contains("<tt", ignoreCase = true) || raw.contains("http://www.w3.org/ns/ttml", ignoreCase = true)

    fun parse(ttml: String): List<LyricLine> = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(ttml)))
        val pNodes = doc.getElementsByTagName("p")

        val lines = mutableListOf<Pair<LyricLine, String?>>()
        for (i in 0 until pNodes.length) {
            val el = pNodes.item(i) as? Element ?: continue
            val pBegin = parseTimeMs(el.getAttribute("begin"))
            val pEnd = parseTimeMs(el.getAttribute("end"))
            val agent = el.getAttribute("ttm:agent").takeIf { it.isNotBlank() }
                ?: el.getAttribute("agent").takeIf { it.isNotBlank() }
            val parsed = parseParagraph(el, pBegin, pEnd)
            if (parsed != null) {
                lines.add(parsed to agent)
            }
        }

        if (lines.isEmpty()) return@runCatching emptyList()
        lines.sortBy { it.first.timeMs }

        // Detect duet voices: first agent on left (Start), second distinct agent on right (End)
        val firstAgent = lines.firstNotNullOfOrNull { it.second }
        lines.mapIndexed { idx, (line, agent) ->
            val nextStart = lines.getOrNull(idx + 1)?.first?.timeMs
            val resolvedEnd = when {
                line.endMs > line.timeMs -> line.endMs
                nextStart != null && nextStart > line.timeMs -> nextStart
                else -> line.timeMs + 4_500L
            }
            val alignEnd = firstAgent != null && agent != null && agent != firstAgent
            line.copy(endMs = resolvedEnd, alignEnd = alignEnd)
        }
    }.getOrDefault(emptyList())

    private sealed interface Piece {
        data class Timed(val beginMs: Long, val endMs: Long, val text: String) : Piece
        data object Break : Piece
    }

    private fun parseParagraph(pElement: Element, pBegin: Long?, pEnd: Long?): LyricLine? {
        val pieces = mutableListOf<Piece>()
        val rawText = StringBuilder()
        val bgBuilder = StringBuilder()
        val subBuilder = StringBuilder()

        fun walk(node: Node, inheritedRole: String?, spanBegin: Long?, spanEnd: Long?) {
            val children = node.childNodes
            for (i in 0 until children.length) {
                val child = children.item(i)
                when (child.nodeType) {
                    Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                        val txt = child.nodeValue.orEmpty()
                        if (txt.isEmpty()) continue
                        when (inheritedRole) {
                            "x-bg" -> bgBuilder.append(txt)
                            "x-translation", "x-roman" -> subBuilder.append(txt)
                            null -> {
                                rawText.append(txt)
                                if (spanBegin != null && spanEnd != null) {
                                    val trimmed = txt.trim()
                                    if (txt.first().isWhitespace() && pieces.isNotEmpty()) pieces.add(Piece.Break)
                                    if (trimmed.isNotEmpty()) {
                                        pieces.add(Piece.Timed(spanBegin, maxOf(spanBegin, spanEnd), trimmed))
                                    }
                                    if (txt.last().isWhitespace()) pieces.add(Piece.Break)
                                } else if (txt.isBlank()) {
                                    pieces.add(Piece.Break)
                                }
                            }
                            else -> Unit
                        }
                    }
                    Node.ELEMENT_NODE -> {
                        val el = child as Element
                        val ownRole = el.getAttribute("ttm:role").takeIf { it.isNotBlank() }
                            ?: el.getAttribute("role").takeIf { it.isNotBlank() }
                        val nextRole = inheritedRole ?: ownRole
                        val isSpan = el.tagName.equals("span", ignoreCase = true)
                        val nextBegin = if (nextRole == null && isSpan) {
                            parseTimeMs(el.getAttribute("begin")) ?: spanBegin
                        } else {
                            spanBegin
                        }
                        val nextEnd = if (nextRole == null && isSpan) {
                            parseTimeMs(el.getAttribute("end")) ?: spanEnd
                        } else {
                            spanEnd
                        }
                        walk(el, nextRole, nextBegin, nextEnd)
                    }
                }
            }
        }

        walk(pElement, null, null, null)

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
