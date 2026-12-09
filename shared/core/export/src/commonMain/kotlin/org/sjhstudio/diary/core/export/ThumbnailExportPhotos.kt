package org.sjhstudio.diary.core.export

import org.sjhstudio.diary.core.platform.ImageDecoder

/** 썸네일과 같은 플랫폼 인코더로 줄임. 방향(EXIF)을 반영하고 투명한 곳은 흰 바탕 */
class ThumbnailExportPhotos(override val mediaDirectory: String) : ExportPhotos {
    override fun shrink(source: String, target: String, maxSide: Int): String? =
        target.takeIf { ImageDecoder.writeThumbnail(source, target, maxSide, QUALITY) }

    private companion object {
        const val QUALITY = 85
    }
}
