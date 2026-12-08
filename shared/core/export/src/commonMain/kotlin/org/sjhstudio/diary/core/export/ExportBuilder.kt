package org.sjhstudio.diary.core.export

import org.sjhstudio.diary.core.model.Checklist
import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.Media
import org.sjhstudio.diary.core.model.MediaStatus
import org.sjhstudio.diary.core.model.RichText
import org.sjhstudio.diary.core.model.parseRichText

/** 일기를 쪽에 그릴 값으로 바꿈 */
internal object ExportBuilder {
    /**
     * 본문. 기본 PDF는 서식을 빼고 목록·체크리스트만 남김(FR-004)
     * 체크 표시는 ✓/☐. `☑`이 iOS에서 그림 문자로 그려짐
     */
    fun body(entry: Entry, keepStyles: Boolean): RichText {
        val rich = if (entry.bodyHtml.isBlank()) RichText(entry.plainText, emptyList()) else parseRichText(entry.bodyHtml)
        val text = Checklist.forPreview(rich.text).trimEnd()
        val spans = if (keepStyles) {
            rich.spans.mapNotNull { span ->
                span.copy(end = minOf(span.end, text.length)).takeIf { it.end > it.start }
            }
        } else {
            emptyList()
        }
        return RichText(text, spans)
    }

    /** 그릴 사진 원본. 찾을 수 없거나 아직 받지 않은 사진은 빈 자리 없이 건너뜀(FR-005) */
    fun photoSources(media: List<Media>, mediaDirectory: String, exists: (String) -> Boolean): List<String> = media
        .sortedBy { it.sortOrder }
        .filter { it.status == MediaStatus.NORMAL }
        .mapNotNull { it.fileName?.let { name -> "$mediaDirectory/$name" } }
        .filter(exists)
}
