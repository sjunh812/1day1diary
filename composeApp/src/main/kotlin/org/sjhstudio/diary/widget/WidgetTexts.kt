package org.sjhstudio.diary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.LocalContext
import androidx.glance.unit.ColorProvider

internal val TITLE_GAP = 2.dp

/** 제목과 그 아래 날짜. 높이가 모자라면 날짜를 뺌 */
@Composable
internal fun Texts(
    title: String,
    caption: String,
    shortCaption: String,
    width: Dp,
    height: Dp,
    color: ColorProvider,
    captionColor: ColorProvider = color
) {
    val context = LocalContext.current
    Title(title, width, color, height)
    if (textsHeight(context, title, caption, shortCaption, width) > height) return
    Gap(TITLE_GAP)
    Caption(caption, width, captionColor, shortCaption)
}

/** 카드 제목과 그 아래 [Caption]의 높이 */
internal fun textsHeight(context: Context, title: String, caption: String, shortCaption: String, width: Dp): Dp {
    val shown = shownCaption(context, caption, shortCaption, width)
    return textHeight(context, title, titleType(context, title, width), width, maxLines = 2) + TITLE_GAP +
        textHeight(context, shown.text, shown.type, width, shown.lines)
}
