package org.sjhstudio.diary.core.designsystem.component

import kotlinx.cinterop.ExperimentalForeignApi
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.sizeScale
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFURLRef
import platform.CoreText.CTFontManagerCreateFontDescriptorsFromURL
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSURL
import platform.UIKit.UIFont
import platform.UIKit.UIFontDescriptor
import platform.UIKit.UIFontDescriptorTraitsAttribute
import platform.UIKit.UIFontWeightMedium
import platform.UIKit.UIFontWeightRegular
import platform.UIKit.UIFontWeightTrait

/** 시스템 탭 바의 이름 크기 */
private const val LABEL_POINTS = 10.0

/**
 * 탭 바 이름에 쓰는 고른 글꼴. 크기는 앱의 다른 글자처럼 글꼴 메트릭에 맞춤
 * 시스템 글꼴이거나 파일을 읽지 못하면 시스템 글꼴
 */
internal fun tabLabelFont(typeface: DiaryTypeface): UIFont {
    val descriptor = typeface.file?.let(::fontDescriptor) ?: return UIFont.systemFontOfSize(LABEL_POINTS, UIFontWeightMedium)
    val points = LABEL_POINTS * (typeface.metrics?.sizeScale ?: 1f)
    return UIFont.fontWithDescriptor(descriptor, points)
}

/**
 * 앱에 등록하지 않고 파일에서 바로 읽음. 이름이 같은 다른 글꼴과 섞이지 않게
 * 가변 글꼴은 가장 가는 굵기부터 들어 있어, 앱의 다른 글자처럼 보통 굵기를 고름
 */
@OptIn(ExperimentalForeignApi::class)
private fun fontDescriptor(file: String): UIFontDescriptor? {
    val url = if (file.startsWith("/")) NSURL.fileURLWithPath(file) else NSURL.URLWithString(Res.getUri("font/$file"))
    val source = CFBridgingRetain(url) ?: return null

    @Suppress("UNCHECKED_CAST")
    val found = CFBridgingRelease(CTFontManagerCreateFontDescriptorsFromURL(source as CFURLRef)) as? List<*>
    CFRelease(source)
    val styles = found.orEmpty().filterIsInstance<UIFontDescriptor>()
    return styles.firstOrNull { it.weight == UIFontWeightRegular } ?: styles.firstOrNull()
}

private val UIFontDescriptor.weight: Double?
    get() = (objectForKey(UIFontDescriptorTraitsAttribute) as? Map<*, *>)?.get(UIFontWeightTrait) as? Double
