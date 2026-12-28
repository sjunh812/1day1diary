package org.sjhstudio.diary.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import org.sjhstudio.diary.core.designsystem.theme.DiaryBrand
import org.sjhstudio.diary.core.designsystem.theme.DiaryColors
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.ui.ShownMoodLook
import org.sjhstudio.diary.core.widget.WidgetMark
import org.sjhstudio.diary.core.widget.WidgetMoodCard

/** 라이트·다크 한 쌍씩. 화면 모드가 바뀌면 홈 화면이 바꿔 칠함 */
class WidgetColors(brand: DiaryBrand, private val look: ShownMoodLook) {
    private val light = diaryColors(dark = false, brand)
    private val dark = diaryColors(dark = true, brand)

    val background = pair { surface }
    val text = pair { textPrimary }
    val secondary = pair { textSecondary }
    val secondaryArgb: DayNightArgb = DayNightArgb(light.textSecondary.toArgb(), dark.textSecondary.toArgb())
    val accent = pair { accentText }
    val accentSoft = pair { WidgetMark.circle(this) }
    val empty = pair { sunken }
    val ring = pair { lineStrong }

    fun mood(mood: Mood): ColorProvider = pair { WidgetMoodCard.background(this, look, mood) }

    fun onMood(mood: Mood): ColorProvider = pair { WidgetMoodCard.content(this, look, mood) }

    private fun pair(color: DiaryColors.() -> Color): ColorProvider = ColorProvider(day = light.color(), night = dark.color())
}

/** 손수 만든 `RemoteViews`에 쓰는 색 */
class DayNightArgb(val day: Int, val night: Int)

internal val OnPhoto: ColorProvider = Color.White.fixed()

/** 사진이 카드를 다 덮을 때. 바탕을 두면 둥근 모서리에 비침 */
internal val NoBackground: ColorProvider = Color.Transparent.fixed()

private fun Color.fixed(): ColorProvider = ColorProvider(day = this, night = this)
