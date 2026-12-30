package org.sjhstudio.diary.core.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.sjhstudio.diary.core.platform.boldFontPath
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

internal actual fun fontFamilyFromFile(path: String): FontFamily = FontFamily(
    listOfNotNull(fileFont(path, FontWeight.Normal), boldFontPath(path)?.let { fileFont(it, FontWeight.Bold) })
)

@OptIn(ExperimentalForeignApi::class)
private fun fileFont(path: String, weight: FontWeight): Font {
    val data = checkNotNull(NSData.dataWithContentsOfFile(path)) { "글꼴 파일을 읽지 못했다" }
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    // 같은 경로면 같은 글꼴로 봄(Skia 글꼴 캐시의 키)
    // 가변 글꼴도 이름 견본과 같은 보통 굵기로 읽음
    val normal = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight))
    return Font(identity = path, data = bytes, weight = weight, variationSettings = normal)
}
