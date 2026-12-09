package org.sjhstudio.diary.core.ui.export

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.share_app_icon
import org.sjhstudio.diary.core.ui.resources.share_app_name

/** 내보낸 쪽 아래의 앱 이름. 공유 그림과 같은 말 */
@Composable
fun exportFooterName(): String = stringResource(Res.string.share_app_name)

/** 쪽 견본 아래의 앱 아이콘 */
@Composable
fun exportFooterIcon(): Painter = painterResource(Res.drawable.share_app_icon)
