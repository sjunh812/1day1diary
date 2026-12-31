package org.sjhstudio.diary.core.model.richtext

import org.sjhstudio.diary.core.model.BodyStyles
import org.sjhstudio.diary.core.model.decodeHtmlEntity

/** 글로 옮긴 목록 줄의 앞머리 */
const val BULLET_PREFIX: String = "• "

/**
 * 본문 HTML을 서식 없는 글로 바꿈(contracts/rich-text-html.md "서식 없는 글 만들기")
 *
 * - 문단(`p`) 사이는 빈 줄 하나(`"\n\n"`), 목록(`ul`) 앞뒤는 줄바꿈 하나
 *   편집기에서 목록은 이웃 줄에 붙어 있고, 띄운 줄은 `br`로 남음
 * - `br`과 `li` 사이는 줄바꿈 하나, `li` 앞에는 `• `를 붙임
 * - 엔티티는 글자로 풀고, 공백·탭·`\r`은 줄이거나 바꾸지 않음
 * - 허용 목록 밖의 태그는 태그만 버리고 안의 글은 남김. `script`, `style`, `iframe`은 안의 글까지 버림
 *
 * 레거시 글은 `toPlainText(legacyToHtml(c)) == c`여야 함(contracts/legacy-mapping.md)
 */
fun toPlainText(html: String): String {
    if (html.isEmpty()) return ""
    return BodyReader(html).read()
}

internal class BodyReader(private val html: String, private val styles: BodyStyles? = null) {
    private val out = StringBuilder(html.length)
    private var hasBlock = false
    private var hasItem = false
    private var lastBlock = ""

    fun read(lineStarts: MutableMap<Int, IntRange>? = null): String {
        var i = 0
        while (i < html.length) {
            val source = i
            val at = out.length
            val c = html[i]
            when (c) {
                '<' -> i = tag(i)

                '&' -> i = entity(i)

                else -> {
                    hasBlock = true
                    out.append(c)
                    i++
                }
            }
            if (lineStarts != null && c != '<') {
                if (at == 0 || out[at - 1] == '\n') lineStarts[at] = source until i
            }
        }
        return out.toString()
    }

    private fun entity(start: Int): Int {
        val decoded = decodeHtmlEntity(html, start)
        return if (decoded == null) {
            out.append('&')
            start + 1
        } else {
            hasBlock = true
            out.append(decoded.first)
            decoded.second
        }
    }

    private fun tag(start: Int): Int {
        val end = html.indexOf('>', start)
        if (end < 0) {
            out.append(html, start, html.length)
            return html.length
        }
        val inside = html.substring(start + 1, end).trim()
        val body = inside.removePrefix("/").trimStart()
        val name = body.takeWhile { it.isLetterOrDigit() }.lowercase()
        val next = end + 1
        return when {
            inside.startsWith('/') -> {
                styles?.close(name, out.length)
                next
            }

            styles == null && name in SKIP_CONTENT -> skipContent(html, name, next)

            else -> {
                startTag(name, body)
                next
            }
        }
    }

    private fun startTag(name: String, body: String) {
        when (name) {
            "p", "ul" -> {
                if (hasBlock) out.append(blockGap(lastBlock, name))
                hasBlock = true
                lastBlock = name
                if (name == "ul") hasItem = false
            }

            "li" -> {
                if (hasItem) out.append('\n')
                out.append(BULLET_PREFIX)
                hasItem = true
            }

            "br" -> out.append('\n')

            else -> styles?.start(name, body, out.length)
        }
    }
}

internal fun blockGap(previous: String, next: String): String = if (previous == "ul" || next == "ul") "\n" else "\n\n"

internal val SKIP_CONTENT = setOf("script", "style", "iframe")

internal fun skipContent(html: String, name: String, start: Int): Int {
    val close = html.indexOf("</$name", start, ignoreCase = true)
    return if (close < 0) html.length else html.indexOf('>', close).takeIf { it >= 0 }?.plus(1) ?: html.length
}
