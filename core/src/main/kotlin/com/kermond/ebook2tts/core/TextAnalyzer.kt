package com.kermond.ebook2tts.core

/** 合成段类型 */
enum class SegmentKind { NARRATION, DIALOGUE, TITLE, EMPTY }

/** 文本段 */
data class TextSegment(
    val kind: SegmentKind,
    val text: String,
)

/**
 * 小说文本分析：分句 + 旁白/对白粗分（规则实现）。
 */
object TextAnalyzer {

    /** 后置说话人（「“……”林安笑道。」）：仅用于分句时不把引号后的说话人切成独立句 */
    private val SPEAKER_AFTER = Regex(
        """[”"」』][，,]?\s*([一-龥]{1,6}?)(?:低声说|轻声说|大声说|冷冷地说|笑着说道|提醒道|说道|问道|答道|喊道|叫道|笑道|叹道|道|说|问|答|提醒|开口)[。！？!?]?$"""
    )

    private const val OPEN_QUOTES = "“「『\""

    fun analyze(raw: String): List<TextSegment> {
        // 逐行归一化：normalize() 会把换行压成空格；若整体先归一化，行结构丢失，
        // 章节标题识别与分句边界随之失效。
        val lines = raw.split('\n').map { TextClean.normalize(it).trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return listOf(TextSegment(SegmentKind.EMPTY, ""))
        if (lines.size == 1 && TextClean.isChapterTitle(lines[0])) {
            return listOf(TextSegment(SegmentKind.TITLE, TextClean.chapterSpeakText(lines[0])))
        }
        val out = mutableListOf<TextSegment>()
        for (line in lines) {
            if (TextClean.isJunkLine(line)) continue
            if (TextClean.isChapterTitle(line)) {
                out += TextSegment(SegmentKind.TITLE, TextClean.chapterSpeakText(line))
                continue
            }
            splitSentences(line).forEach { sentence ->
                val s = sentence.trim()
                if (s.isEmpty()) return@forEach
                // 纯标点碎片（如行尾残留的 」）无音可出：丢弃，避免无效合成
                if (!TextClean.hasSpeakable(s)) return@forEach
                out += classify(s)
            }
        }
        return out.ifEmpty { listOf(TextSegment(SegmentKind.EMPTY, "")) }
    }

    fun splitSentences(text: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quoteDepth = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            sb.append(ch)
            when (ch) {
                '“', '「', '『' -> quoteDepth++
                '”', '」', '』' -> if (quoteDepth > 0) quoteDepth--
                '"' -> quoteDepth = if (quoteDepth > 0) quoteDepth - 1 else quoteDepth + 1
            }

            if (ch == '\n') {
                out += sb.toString()
                sb.clear()
                quoteDepth = 0
                i++
                continue
            }

            if (ch in "。！？!?；;") {
                // 若紧跟收引号，将其并入本句；若后续是后置说话人（如“……”林安笑道。），暂不在此切断
                val next = text.getOrNull(i + 1)
                if (next != null && next in "”」』\"") {
                    val restAfterClose = text.substring(i + 1)
                    val trailingRearSpeaker = SPEAKER_AFTER.find(restAfterClose)?.range?.first == 0
                    if (trailingRearSpeaker) {
                        i++
                        continue
                    }
                    sb.append(next)
                    if (quoteDepth > 0) quoteDepth--
                    out += sb.toString()
                    sb.clear()
                    i += 2
                    continue
                }
                if (quoteDepth == 0 || sb.length >= 80) {
                    out += sb.toString()
                    sb.clear()
                }
            }
            i++
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }

    private fun classify(sentence: String): TextSegment {
        val trimmed = sentence.trim()
        val kind = if (trimmed.any { it in OPEN_QUOTES }) SegmentKind.DIALOGUE else SegmentKind.NARRATION
        return TextSegment(kind, trimmed)
    }
}
