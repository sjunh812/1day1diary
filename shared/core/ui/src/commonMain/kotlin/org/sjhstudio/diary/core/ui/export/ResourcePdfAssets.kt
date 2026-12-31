package org.sjhstudio.diary.core.ui.export

import kotlin.coroutines.cancellation.CancellationException
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.designsystem.resources.Res as DsRes
import org.sjhstudio.diary.core.export.ExportAssets
import org.sjhstudio.diary.core.export.PdfAssets
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.platform.boldFontPath
import org.sjhstudio.diary.core.ui.BUNDLED_FONT_FILES
import org.sjhstudio.diary.core.ui.resources.Res

/** 기본 PDF 글꼴(Pretendard)과 쪽 꼬리 아이콘, 고른 글꼴을 내보내기 폴더에 씀. 그 폴더와 함께 지워짐 */
class ResourcePdfAssets(private val fileSystem: FileSystem, private val fonts: FontInstaller) : ExportAssets {
    override suspend fun prepare(directory: String, chosen: DiaryFont?): PdfAssets {
        val target = directory.toPath()
        fileSystem.createDirectories(target)
        val chosenFont = chosen?.let { fontFile(it, target) }
        return PdfAssets(
            regularFont = fileSystem.copyResource(DsRes::readBytes, "font/pretendard_regular.ttf", target),
            semiBoldFont = fileSystem.copyResource(DsRes::readBytes, "font/pretendard_semibold.ttf", target),
            boldFont = fileSystem.copyResource(DsRes::readBytes, "font/pretendard_bold.ttf", target),
            icon = fileSystem.copyResource(Res::readBytes, "drawable/share_app_icon.png", target),
            chosenFont = chosenFont,
            chosenBoldFont = chosenFont?.let(::boldFontPath)
        )
    }

    // 앱에 넣은 글꼴은 리소스라 꺼내 쓰고, 받은 글꼴은 설치한 파일. 시스템·Pretendard는 null
    private suspend fun fontFile(font: DiaryFont, target: Path): String? =
        BUNDLED_FONT_FILES[font]?.let { fileSystem.copyResource(DsRes::readBytes, "font/$it", target) } ?: fonts.installedPath(font.id)
}

/** 꺼내지 못하면 null. 그 자리는 시스템 글꼴로 그리거나 아이콘을 뺌 */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
private suspend fun FileSystem.copyResource(read: suspend (String) -> ByteArray, resource: String, directory: Path): String? = try {
    val file = directory / resource.substringAfterLast('/')
    val bytes = read(resource)
    write(file) { write(bytes) }
    file.toString()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}
