package org.sjhstudio.diary.core.ui.share

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import org.sjhstudio.diary.core.designsystem.theme.DiaryStreakSize

/**
 * 공유 이미지 미리보기. [frame] 폭으로 놓은 [content]를 주어진 폭에 맞춰 줄여 보이고
 * 같은 그림을 [layer]에 저장 폭(1080px)으로 담아 둠. 미리보기와 보낼 이미지가 늘 같음
 * 큰 글자 설정과 상관없이 같은 배치
 */
@Composable
fun ShareCanvas(
    frame: Dp,
    heightPerWidth: Float,
    layer: GraphicsLayer,
    description: String,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(
        modifier
            .aspectRatio(1f / heightPerWidth)
            .clip(shape)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        val pixels = DiaryStreakSize.SHARE_PIXELS.toFloat()
        val preview = constraints.maxWidth / pixels
        CompositionLocalProvider(LocalDensity provides Density(pixels / frame.value, fontScale = 1f)) {
            Box(
                Modifier
                    .wrapContentSize(unbounded = true)
                    .graphicsLayer {
                        scaleX = preview
                        scaleY = preview
                    }.drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
            ) {
                content()
            }
        }
    }
}
