package org.sjhstudio.diary.core.widget

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import okio.FileSystem
import okio.IOException
import okio.Path
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.impl.use
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.MoodFaceBitmaps
import org.sjhstudio.diary.core.ui.ShownMoodLook

/**
 * 폴더는 `light`, `dark`, `line`(색조·투명 모드의 흰 선)
 * `<기분>-<크기>.png`는 칸을 채운 얼굴, `card-light`와 `card-dark`의 `<기분>-<small·medium>.png`는 기분 색 바탕 위의 큰 표정, `card-line`은 바탕이 없을 때의 흰 선
 */
internal class IosWidgetFaces(private val fileSystem: FileSystem) : WidgetFaceWriter {
    override suspend fun write(look: ShownMoodLook, directory: Path) {
        val light = faces(look, dark = false)
        val dark = faces(look, dark = true)
        for (mood in Mood.entries) {
            for ((name, set) in listOf("light" to light, "dark" to dark)) {
                for (size in WidgetFaceSize.all) save(set.face(mood, size), directory / name / mood.file(size))
                for (portrait in WidgetPortrait.entries) save(set.portrait(mood, portrait), directory / "card-$name" / mood.file(portrait))
            }
            for (size in WidgetFaceSize.all) save(light.line(mood, size), directory / "line" / mood.file(size))
            for (portrait in WidgetPortrait.entries) {
                save(
                    light.portraitLine(mood, portrait.face),
                    directory / "card-line" / mood.file(portrait)
                )
            }
        }
    }

    private fun faces(look: ShownMoodLook, dark: Boolean) = MoodFaceBitmaps(look, diaryColors(dark).mood, dark, Density(SCALE))

    private fun Mood.file(size: Dp) = "$id-${size.value.toInt()}.png"

    private fun Mood.file(portrait: WidgetPortrait) = "$id-${portrait.name.lowercase()}.png"

    private fun save(image: ImageBitmap, path: Path) {
        fileSystem.createDirectories(checkNotNull(path.parent))
        val bytes =
            Image.makeFromBitmap(image.asSkiaBitmap()).use { it.encodeToData(EncodedImageFormat.PNG)?.use { data -> data.bytes } }
                ?: throw IOException("얼굴 그림을 만들지 못함")
        fileSystem.write(path) { write(bytes) }
    }

    private companion object {
        /** 가장 촘촘한 아이폰 화면 배율 */
        const val SCALE = 3f
    }
}
