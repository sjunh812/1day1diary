package org.sjhstudio.diary.core.ui.export

import kotlin.coroutines.cancellation.CancellationException
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.sjhstudio.diary.core.designsystem.resources.Res as DsRes
import org.sjhstudio.diary.core.export.ExportAssets
import org.sjhstudio.diary.core.export.PdfAssets
import org.sjhstudio.diary.core.ui.resources.Res

/**
 * 기본 PDF 글꼴(Pretendard)과 쪽 꼬리 아이콘을 리소스에서 꺼내 [directory]에 씀
 * 공유 폴더 안에 두어 다음 내보내기 때 함께 비움
 */
class ResourcePdfAssets(private val directory: String, private val fileSystem: FileSystem) : ExportAssets {
    override suspend fun prepare(): PdfAssets {
        val target = directory.toPath()
        fileSystem.createDirectories(target)
        return PdfAssets(
            regularFont = copy(DsRes::readBytes, "font/pretendard_regular.otf", target),
            semiBoldFont = copy(DsRes::readBytes, "font/pretendard_semibold.otf", target),
            boldFont = copy(DsRes::readBytes, "font/pretendard_bold.otf", target),
            icon = copy(Res::readBytes, "drawable/share_app_icon.png", target)
        )
    }

    /** 꺼내지 못하면 null. 그 자리는 시스템 글꼴로 그리거나 아이콘을 뺌 */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun copy(read: suspend (String) -> ByteArray, resource: String, directory: Path): String? = try {
        val file = directory / resource.substringAfterLast('/')
        val bytes = read(resource)
        fileSystem.write(file) { write(bytes) }
        file.toString()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
