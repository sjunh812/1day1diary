package org.sjhstudio.diary.core.export

import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.RichText

/** 내보낼 파일 꼴 */
enum class ExportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    TEXT("txt", "text/plain")
}

/**
 * 쪽에 그릴 일기 한 편
 * 일기 내용이라 [toString]에 담지 않음
 */
class ExportEntry(
    /** 날짜 줄 */
    val heading: String,
    /** 시각·기분·날씨·장소 한 줄 */
    val details: String,
    val body: RichText,
    /** 쪽 너비에 맞게 줄인 사진 파일 */
    val photos: List<String>
) {
    override fun toString(): String = "ExportEntry"
}

/** 쪽 크기(pt) */
enum class PageSize(val width: Float, val height: Float) {
    A4(A4_WIDTH, A4_HEIGHT),
    LETTER(LETTER_WIDTH, LETTER_HEIGHT)
}

// ISO 216 A4(210×297mm), US Letter(8.5×11in)를 pt로
private const val A4_WIDTH = 595f
private const val A4_HEIGHT = 842f
private const val LETTER_WIDTH = 612f
private const val LETTER_HEIGHT = 792f

/** 쪽 모양. 값은 `specs/017-diary-export/design-review.md` "PDF 쪽" */
data class PdfStyle(
    val page: PageSize,
    val assets: PdfAssets,
    /** 쪽 아래 가운데 앱 이름 */
    val footer: String
)

/** 쪽에 쓰는 파일. 준비하지 못한 것은 null이고 글꼴은 시스템 글꼴, 아이콘은 빼고 그림 */
data class PdfAssets(
    val regularFont: String? = null,
    val semiBoldFont: String? = null,
    val boldFont: String? = null,
    /** 쪽 꼬리 앱 아이콘(PNG) */
    val icon: String? = null
)

/**
 * 화면 말로 된 글. 문자열 리소스와 날짜 형식은 화면 모듈에 있어 화면이 넘김
 * 문구는 여러 언어라 저장소가 조립하지 않음
 */
interface ExportText {
    /** 쪽 머리. 기간이나 한 편의 날짜 */
    fun title(range: ExportRange, period: ExportPeriod): String

    /** 쪽 머리 아래 편 수. 개수 문구는 리소스를 읽어야 해 멈출 수 있음 */
    suspend fun count(count: Int): String

    fun heading(entry: Entry): String

    /** 시각·기분·날씨·장소 */
    fun details(entry: Entry): String

    /** 텍스트 파일에 넣을 한 편(글 공유와 같은 글) */
    fun plain(entry: Entry): String

    /** 파일 이름 앞머리(스토어 이름) */
    val filePrefix: String

    val footer: String
}

/** 열어 둔 PDF 한 벌. 쪽을 닫을 때마다 파일에 써 일기 수와 상관없이 메모리가 일정 */
interface PdfWriter {
    fun title(title: String, count: String)

    fun entry(entry: ExportEntry)

    /** 다 쓰고 닫음 */
    fun finish()

    /** 쓰다 멈춤. 파일은 부르는 쪽이 지움 */
    fun abort()
}

/** 플랫폼 글자 엔진으로 PDF를 그림(조사 R1) */
fun interface PdfRenderer {
    fun open(path: String, style: PdfStyle): PdfWriter
}

/** 기기 지역의 용지. Letter를 쓰는 지역이 아니면 A4(조사 R2) */
fun devicePageSize(): PageSize = pageSizeFor(deviceRegion())

internal fun pageSizeFor(region: String?): PageSize = if (region?.uppercase() in LETTER_REGIONS) PageSize.LETTER else PageSize.A4

/** 기기 지역 코드(US, KR). 모르면 null */
internal expect fun deviceRegion(): String?

private val LETTER_REGIONS = setOf("US", "CA", "MX", "CL", "CO", "VE", "PH", "PR")
