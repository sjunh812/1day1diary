package org.sjhstudio.diary.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.cValue
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSProcessInfo
import platform.Foundation.create
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIColor
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIControlStateSelected
import platform.UIKit.UIFont
import platform.UIKit.UIImage
import platform.UIKit.UIImageRenderingMode
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
import platform.UIKit.setAccessibilityLabel
import platform.darwin.NSObject

private val SystemTabBar = 49.dp

/**
 * iOS 26부터 떠 있는 유리 바. 폭을 다 쓰면 고른 칸의 알약이 길어 좁힘(양옆 시스템 여백 21을 더한 값)
 * 그 전 버전은 화면 끝까지 붙는 바라 그대로 둠
 */
private val FloatingBarWidth = 330.dp + 21.dp * 2
private val barMaxWidth: Dp = if (hasFloatingBar()) FloatingBarWidth else Dp.Unspecified

// 홈 버튼이 있는 iPhone은 아래 안전 영역이 0이라 49pt에서는 유리 바가 잘림
@OptIn(ExperimentalForeignApi::class)
private val floatingBarHeight by lazy {
    UITabBar().sizeThatFits(CGSizeMake(FloatingBarWidth.value.toDouble(), 0.0)).useContents { height.dp }
}

private const val FIRST_GLASS_IOS = 26L

@OptIn(ExperimentalForeignApi::class)
private fun hasFloatingBar(): Boolean = NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(
    cValue {
        majorVersion = FIRST_GLASS_IOS
        minorVersion = 0
        patchVersion = 0
    }
)
private const val ICON_POINTS = 24
private const val ICON_SCALE = 3
private const val DOT = "●"
private const val DOT_POINTS = 8.0

@Composable
actual fun diaryNavigationBarHeight(): Dp {
    val height = SystemTabBar + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return if (hasFloatingBar()) maxOf(height, floatingBarHeight) else height
}

actual val DiaryNavigationBarFloatsAbove: Boolean = true

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun DiaryNavigationBar(
    items: List<DiaryNavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    reduceMotion: Boolean
) {
    val colors = DiaryTheme.colors
    val pick by rememberUpdatedState(onSelect)
    val icons = items.map { tabImage(it.icon) to tabImage(it.selectedIcon) }
    // 탭을 새로 넣거나 내용을 다시 채우면 고르는 움직임이 끊겨, 내용이 바뀔 때만 새로 만듦
    val typeface = DiaryTheme.typography.typeface
    val font = remember(typeface.file) { tabLabelFont(typeface) }
    val tabs = remember(items, icons, colors.accentOnGlass, font) {
        items.mapIndexed { index, item -> tabBarItem(item, index, icons[index], colors.accentOnGlass, font) }
    }
    // UITabBar는 delegate를 약하게 잡아 여기서 붙들고 있음
    val taps = remember { TabTaps { index -> pick(index) } }
    val bar = remember { UITabBar().apply { delegate = taps } }
    // 전환 때 화면 오른쪽 끝부터 덮이게 자리는 폭을 다 씀
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        UIKitView(
            factory = { bar },
            modifier =
                Modifier
                    .widthIn(max = barMaxWidth)
                    .fillMaxWidth()
                    .height(diaryNavigationBarHeight())
                    // 위에 얹은 뷰는 Compose가 자르지 않음. 다 보일 때는 누른 유리가 바 밖으로 부풀게 그대로 둠
                    .onGloballyPositioned { bar.clippingFrame?.clipsToBounds = it.boundsInRoot().width < it.size.width },
            update = { view ->
                view.tintColor = colors.accentOnGlass.toUiColor()
                view.overrideUserInterfaceStyle =
                    if (colors.canvas.luminance() < HALF_LUMINANCE) {
                        UIUserInterfaceStyle.UIUserInterfaceStyleDark
                    } else {
                        UIUserInterfaceStyle.UIUserInterfaceStyleLight
                    }
                if (view.items != tabs) {
                    view.setItems(tabs, animated = false)
                    // 막대에 넣기 전에 붙인 화면 읽기 이름은 사라짐
                    items.forEachIndexed { index, item -> tabs[index].setAccessibilityLabel(item.spokenLabel) }
                }
                if (view.selectedItem != tabs[selected]) view.selectedItem = tabs[selected]
            },
            properties =
                UIKitInteropProperties(
                    interactionMode = UIKitInteropInteractionMode.NonCooperative,
                    isNativeAccessibilityEnabled = true,
                    placedAsOverlay = true
                )
        )
    }
}

private const val HALF_LUMINANCE = 0.5f

/** 보이는 만큼으로 크기가 줄어드는 틀. 바로 위 뷰는 원래 크기 그대로라 한 겹 더 바깥 */
private val UITabBar.clippingFrame: UIView? get() = superview?.superview

private fun tabBarItem(item: DiaryNavItem, index: Int, icons: Pair<UIImage, UIImage>, accent: Color, font: UIFont) = UITabBarItem().apply {
    title = item.label
    image = icons.first
    selectedImage = icons.second
    tag = index.toLong()
    // 시스템 배지는 글자 없이도 커서, 바탕을 비우고 작은 점 글자를 넣음
    badgeValue = if (item.dot == null) null else DOT
    badgeColor = UIColor.clearColor
    val dot = mapOf<Any?, Any?>(
        NSForegroundColorAttributeName to accent.toUiColor(),
        NSFontAttributeName to UIFont.systemFontOfSize(DOT_POINTS)
    )
    listOf(UIControlStateNormal, UIControlStateSelected).forEach {
        setTitleTextAttributes(mapOf(NSFontAttributeName to font), forState = it)
        setBadgeTextAttributes(dot, forState = it)
    }
}

private val DiaryNavItem.spokenLabel get() = dot?.let { "$label, $it" } ?: label

private class TabTaps(val onTap: (Int) -> Unit) :
    NSObject(),
    UITabBarDelegateProtocol {
    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) = onTap(didSelectItem.tag.toInt())
}

private fun Color.toUiColor() = UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())

/** 우리 아이콘을 탭 바가 색을 입히는 그림으로. 아이콘마다 한 번만 그림 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
@Composable
private fun tabImage(icon: ImageVector): UIImage {
    val painter = rememberVectorPainter(icon)
    return remember(icon) {
        val pixels = ICON_POINTS * ICON_SCALE
        val bitmap = ImageBitmap(pixels, pixels)
        val size = Size(pixels.toFloat(), pixels.toFloat())
        CanvasDrawScope().draw(Density(ICON_SCALE.toFloat()), LayoutDirection.Ltr, Canvas(bitmap), size) {
            with(painter) { draw(size, colorFilter = ColorFilter.tint(Color.Black)) }
        }
        val png = requireNotNull(Image.makeFromBitmap(bitmap.asSkiaBitmap()).encodeToData()).bytes
        val data = png.usePinned { NSData.create(bytes = it.addressOf(0), length = png.size.toULong()) }
        UIImage(data = data, scale = ICON_SCALE.toDouble())
            .imageWithRenderingMode(UIImageRenderingMode.UIImageRenderingModeAlwaysTemplate)
    }
}
