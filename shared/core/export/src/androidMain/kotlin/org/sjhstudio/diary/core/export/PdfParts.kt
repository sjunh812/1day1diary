package org.sjhstudio.diary.core.export

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.os.Build
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 쪽을 묶음마다 따로 써 두고 끝에 한 파일로 이어 붙임
 * `PdfDocument`는 저장할 때까지 닫은 쪽과 그 안의 그림을 모두 메모리에 둠(AOSP `PdfDocument.cpp`)
 */
internal class PdfParts(private val target: File) {
    private val parts = mutableListOf<File>()
    private var heldBytes = 0L
    private var pages = 0

    // 쪽은 그림을 기록만 하고 묶음을 쓸 때 그림. 그때까지 맡은 그림을 살려 둠
    private val drawn = mutableListOf<Bitmap>()

    private var document = PdfDocument()

    /** 지금 그리는 쪽. 쪽 생명주기는 여기서만 바꿔 실패 때도 닫을 것이 하나로 정해짐 */
    var page: PdfDocument.Page? = null
        private set

    /** 이 쪽에만 그린 그림. 묶음을 쓴 뒤 풀어 줌 */
    fun take(bitmap: Bitmap) {
        drawn += bitmap
        heldBytes += bitmap.allocationByteCount
    }

    fun startPage(info: PdfDocument.PageInfo): PdfDocument.Page = document.startPage(info).also { page = it }

    fun finishPage() {
        val open = checkNotNull(page)
        page = null
        document.finishPage(open)
        pages++
        if (heldBytes >= partBytes || pages >= PART_PAGES) writePart()
    }

    /** 실패해도 스스로 닫음 */
    fun finish() {
        try {
            if (pages > 0 || parts.isEmpty()) writePart()
            if (parts.size == 1) {
                if (!parts.single().renameTo(target)) throw IOException("rename failed")
            } else {
                merge()
            }
        } finally {
            close()
        }
    }

    fun close() {
        page?.let(document::finishPage)
        page = null
        document.close()
        recycleDrawn()
        parts.forEach(File::delete)
    }

    private fun writePart() {
        val part = File(target.parentFile, "${target.name}.${parts.size}")
        parts += part
        FileOutputStream(part).use(document::writeTo)
        document.close()
        recycleDrawn()
        document = PdfDocument()
        heldBytes = 0
        pages = 0
    }

    private fun recycleDrawn() {
        drawn.forEach(Bitmap::recycle)
        drawn.clear()
    }

    // 묶음을 하나씩 열어 쪽만 옮기고 닫음. 옮기는 내용은 임시 파일에 둬 메모리가 일정
    private fun merge() {
        PDFMergerUtility().apply {
            setDocumentMergeMode(PDFMergerUtility.DocumentMergeMode.OPTIMIZE_RESOURCES_MODE)
            setDestinationFileName(target.path)
            parts.forEach(::addSource)
        }.mergeDocuments(MemoryUsageSetting.setupTempFileOnly().setTempDir(target.parentFile))
    }

    private companion object {
        // 1,000px 사진 약 40장. 묶음이 많으면 글꼴이 묶음마다 들어가 파일이 커짐
        const val PART_BYTES = 128L * 1024 * 1024
        const val PART_PAGES = 200

        // Android 7 이하는 그림 픽셀이 자바 힙에 있어 힙의 1/4까지만
        const val OLD_HEAP_SHARE = 4

        val partBytes =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) PART_BYTES else Runtime.getRuntime().maxMemory() / OLD_HEAP_SHARE
    }
}
