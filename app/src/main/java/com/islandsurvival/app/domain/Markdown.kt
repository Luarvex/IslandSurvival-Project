package com.islandsurvival.app.domain

/** One block of a Markdown announcement. */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    /** A list item; [number] for "1." lists, null for "-" / "*" ones. */
    data class Item(val text: String, val number: Int?) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val text: String) : MdBlock
    data object Rule : MdBlock
}

/** A run of text inside a block, with its styles. */
data class MdSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
    val link: String? = null,
)

/**
 * The Markdown the admins' announcements are written in (競賽版: uploaded as .md files): headings
 * (#, ##, ###), paragraphs (their line breaks kept), "-"/"*"/"1." lists, "> " quotes, ``` code blocks, "---" rules, and
 * inline **bold**, *italic*, `code` and [links](https://…). Anything else shows as plain text.
 */
object Markdown {
    fun parse(md: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Paragraph(para.toString().trim())
            para.clear()
        }
        val lines = md.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val line = raw.trim()
            when {
                line.startsWith("```") -> {
                    flush()
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        if (code.isNotEmpty()) code.append('\n')
                        code.append(lines[i])
                        i++
                    }
                    out += MdBlock.Code(code.toString())
                }
                line.isEmpty() -> flush()
                HEADING.matches(line) -> {
                    flush()
                    val m = HEADING.find(line)!!
                    out += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2].trim().trimEnd('#').trim())
                }
                RULE.matches(line) -> {
                    flush()
                    out += MdBlock.Rule
                }
                BULLET.matches(line) -> {
                    flush()
                    out += MdBlock.Item(BULLET.find(line)!!.groupValues[1].trim(), null)
                }
                NUMBERED.matches(line) -> {
                    flush()
                    val m = NUMBERED.find(line)!!
                    out += MdBlock.Item(m.groupValues[2].trim(), m.groupValues[1].toInt())
                }
                line.startsWith(">") -> {
                    flush()
                    val quote = StringBuilder(line.removePrefix(">").trim())
                    while (i + 1 < lines.size && lines[i + 1].trim().startsWith(">")) {
                        i++
                        quote.append('\n').append(lines[i].trim().removePrefix(">").trim())
                    }
                    out += MdBlock.Quote(quote.toString())
                }
                else -> {
                    // Line breaks inside a paragraph stay as written (announcements are mostly Chinese).
                    if (para.isNotEmpty()) para.append('\n')
                    para.append(line.removeSuffix("\\"))
                }
            }
            i++
        }
        flush()
        return out
    }

    /** Inline styles of one block's text. */
    fun inline(text: String): List<MdSpan> {
        val out = mutableListOf<MdSpan>()
        val plain = StringBuilder()
        fun flushPlain() {
            if (plain.isNotEmpty()) out += MdSpan(plain.toString())
            plain.clear()
        }
        var i = 0
        while (i < text.length) {
            val rest = text.substring(i)
            val m = INLINE.find(rest)?.takeIf { it.range.first == 0 }
            if (m == null) {
                plain.append(text[i])
                i++
                continue
            }
            flushPlain()
            val g = m.groupValues
            out += when {
                g[1].isNotEmpty() -> MdSpan(g[1], code = true)
                g[2].isNotEmpty() -> MdSpan(g[2], link = g[3])
                g[4].isNotEmpty() -> MdSpan(g[4], bold = true)
                g[5].isNotEmpty() -> MdSpan(g[5], italic = true)
                else -> MdSpan(m.value)
            }
            i += m.value.length
        }
        flushPlain()
        return out
    }

    /** The text without the Markdown marks (for previews in the 信箱). */
    fun plain(md: String): String = parse(md).joinToString("\n") { b ->
        when (b) {
            is MdBlock.Heading -> inlinePlain(b.text)
            is MdBlock.Paragraph -> inlinePlain(b.text)
            is MdBlock.Item -> (b.number?.let { "$it. " } ?: "・") + inlinePlain(b.text)
            is MdBlock.Quote -> inlinePlain(b.text)
            is MdBlock.Code -> b.text
            MdBlock.Rule -> "—"
        }
    }

    private fun inlinePlain(text: String) = inline(text).joinToString("") { it.text }

    /**
     * An uploaded .md file as an announcement: the first "# heading" is the title (and leaves
     * the body); without one the file name is. Null when there is nothing to post.
     */
    fun announcement(fileName: String?, content: String): Pair<String, String>? {
        val text = content.removePrefix("\uFEFF").replace("\r\n", "\n").trim()
        if (text.isEmpty()) return null
        val lines = text.split('\n')
        val first = lines.indexOfFirst { it.isNotBlank() }
        val heading = lines.getOrNull(first)?.trim()?.let { H1.find(it) }
        return if (heading != null) {
            val body = lines.drop(first + 1).joinToString("\n").trim()
            heading.groupValues[1].trim() to body.ifEmpty { heading.groupValues[1].trim() }
        } else {
            val name = fileName.orEmpty().substringAfterLast('/').substringBeforeLast('.').trim()
            name.ifEmpty { tr("公告", "Announcement") } to text
        }
    }

    private val HEADING = Regex("^(#{1,6})\\s+(.+)$")
    private val H1 = Regex("^#\\s+(.+)$")
    private val RULE = Regex("^(-{3,}|\\*{3,}|_{3,})$")
    private val BULLET = Regex("^[-*+]\\s+(.+)$")
    private val NUMBERED = Regex("^(\\d{1,3})[.)]\\s+(.+)$")
    private val INLINE = Regex("`([^`]+)`|\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)|\\*\\*([^*]+)\\*\\*|\\*([^*\\s][^*]*)\\*")
}
