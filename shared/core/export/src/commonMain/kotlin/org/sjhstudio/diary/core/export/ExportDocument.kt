package org.sjhstudio.diary.core.export

import org.sjhstudio.diary.core.model.Entry
import org.sjhstudio.diary.core.model.RichText

/**
 * 내보낼 파일 꼴. [shareType]은 공유할 때 넘기는 꼴
 * 카카오톡 등은 text/plain을 메시지 글로 받아 파일이 가지 않아 텍스트는 일반 파일로 넘김
 */
enum class ExportFormat(val extension: String, val mimeType: String, val shareType: String = mimeType) {
    PDF("pdf", "application/pdf"),
    TEXT("txt", "text/plain", "application/octet-stream")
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
    val photos: List<String>,
    /** 날짜 왼쪽 기분 얼굴(PNG). 꾸민 PDF만 */
    val face: String? = null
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
    val footer: String,
    /** 꾸민 PDF(Plus). null이면 기본 PDF */
    val decorated: PdfDecorated? = null
)

/**
 * 꾸민 PDF 쪽 모양
 * 첫 쪽은 [cover] 한 장, 다음 쪽부터 머리말·테마 색 날짜·쓴 서식·쪽 번호
 */
data class PdfDecorated(
    /** 날짜 머리 색(0xAARRGGBB) */
    val dateColor: Long,
    /** 쪽 전체를 채우는 표지(PNG) */
    val cover: String?,
    /** 고른 글꼴 파일. 없으면 기본 PDF 글꼴 */
    val font: String?,
    /** 고른 글꼴의 굵은 파일. 없으면 획을 덧그림 */
    val boldFont: String? = null
)

/** 쪽에 쓰는 파일. 준비하지 못한 것은 null이고 글꼴은 시스템 글꼴, 아이콘은 빼고 그림 */
data class PdfAssets(
    val regularFont: String? = null,
    val semiBoldFont: String? = null,
    val boldFont: String? = null,
    /** 쪽 꼬리 앱 아이콘(PNG) */
    val icon: String? = null,
    /** 꾸민 PDF의 고른 글꼴. 시스템·Pretendard거나 꺼내지 못하면 null */
    val chosenFont: String? = null,
    /** 고른 글꼴의 굵은 파일. 없는 글꼴이 많음 */
    val chosenBoldFont: String? = null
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

    /** 다 쓰고 닫음. 실패해도 자원은 스스로 풂 */
    fun finish()

    /** [finish] 전에 쓰다 멈춤. 파일은 부르는 쪽이 지움 */
    fun abort()
}

/** 플랫폼 글자 엔진으로 PDF를 그림 */
fun interface PdfRenderer {
    fun open(path: String, style: PdfStyle): PdfWriter
}

/** 기기 지역의 용지. Letter를 쓰는 지역이 아니면 A4 */
fun devicePageSize(): PageSize = pageSizeFor(deviceRegion())

internal fun pageSizeFor(region: String?): PageSize = if (region?.uppercase() in LETTER_REGIONS) PageSize.LETTER else PageSize.A4

/** 기기 지역 코드(US, KR). 모르면 null */
internal expect fun deviceRegion(): String?

private val LETTER_REGIONS = setOf("US", "CA", "MX", "CL", "CO", "VE", "PH", "PR")
