package org.sjhstudio.diary.core.export

/**
 * PDF 쪽 값(pt). 두 플랫폼이 같은 쪽을 그림
 * 근거는 `specs/017-diary-export/design-review.md` "PDF 쪽", `docs/design.md` 내보내기
 */
object PdfMetrics {
    const val MARGIN = 48f
    const val MARGIN_BOTTOM = 56f

    const val TITLE_SIZE = 18f
    const val TITLE_LINE = 24f
    const val COUNT_GAP = 2f
    const val RULE = 0.5f
    const val AFTER_RULE = 18f

    const val HEADING_SIZE = 15f
    const val HEADING_LINE = 20f
    const val AFTER_HEADING = 3f

    const val DETAILS_SIZE = 9f
    const val DETAILS_LINE = 13f
    const val AFTER_DETAILS = 8f

    const val BODY_SIZE = 11f
    const val BODY_LINE = 17.6f

    const val PHOTO_GAP = 12f

    /** 사진 칸 높이/폭. 두 장씩 같은 높이로 놓음 */
    const val PHOTO_RATIO = 0.75f
    const val PHOTOS_PER_ROW = 2

    /** 일기 사이. 본문 두 줄 남짓이라 날짜 머리가 앞 일기와 붙어 보이지 않음 */
    const val ENTRY_GAP = 36f

    const val FOOTER_SIZE = 8f
    const val FOOTER_ICON = 9.6f
    const val FOOTER_ICON_GAP = 4f

    /** 쪽 아래 끝에서 앱 이름 글줄 아래까지 */
    const val FOOTER_BOTTOM = 28f

    /** 일기를 새로 시작할 때 날짜와 함께 둘 본문 줄 수. 날짜만 쪽 끝에 남지 않게 */
    const val KEEP_WITH_HEADING = 2

    // 흰 종이에 인쇄해도 읽히는 회색 단계(0xAARRGGBB)
    const val INK = 0xFF1F2328
    const val INK_SECONDARY = 0xFF5F6670
    const val INK_RULE = 0xFFD9DCE0

    // 꾸민 PDF. 머리말은 위 여백 안, 쪽 번호는 앱 이름 자리
    const val HEADER_TOP = 22f
    const val HEADER_SIZE = 8f
    const val HEADER_LINE = 12f
    const val HEADER_RULE = 40f
    const val DECORATED_TOP = 60f

    /** 날짜 왼쪽 기분 얼굴과 사이 */
    const val FACE = 18f
    const val FACE_GAP = 6f

    /** 얼굴이 날짜 글자보다 아래로 내려와 [AFTER_HEADING]보다 넓게 띄움 */
    const val AFTER_FACE_HEADING = 6f

    /** 꾸민 PDF 서식 굵게. iOS는 글자 테두리로 굵게 그림(글자 크기의 %) */
    const val FAUX_BOLD = -3.0

    /** 사진 줄이기: 쪽 너비 반쯤에 2배 밀도 */
    const val PHOTO_MAX_SIDE = 1000

    fun headingIndent(hasFace: Boolean): Float = if (hasFace) FACE + FACE_GAP else 0f

    fun afterHeading(hasFace: Boolean): Float = if (hasFace) AFTER_FACE_HEADING else AFTER_HEADING
}
