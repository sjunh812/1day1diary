package org.sjhstudio.diary.feature.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.core.designsystem.component.DiaryToastResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryBadgeSize
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.ui.badge.badgeNameText
import org.sjhstudio.diary.core.ui.badge.rememberBadgePainter
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_receive_many
import org.sjhstudio.diary.feature.badge.resources.badge_receive_one
import org.sjhstudio.diary.feature.badge.resources.badge_toast_view

/**
 * 저장 밖에서 받은 배지를 토스트로 알림(`docs/design.md` 토스트)
 * 앞에 첫 배지 그림 28. 여럿이면 "배지 N개를 받았어요" 하나만
 * [보기]를 누르면 [onOpen]
 * [quiet]면 쓰기·결제처럼 전체 화면이 닫힐 때까지 기다림
 * 다 띄운 뒤에 [onDone]. 도중에 전체 화면이 열리거나 잠기면 닫혔다 나중에 다시 뜸
 */
@Composable
fun BadgeToasts(next: BadgeToast?, toast: DiaryToastState, quiet: Boolean, onDone: (BadgeToast) -> Unit, onOpen: (List<NewBadge>) -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val done by rememberUpdatedState(onDone)
    if (next == null || quiet) return
    LaunchedEffect(next, toast) {
        val badges = next.badges
        val first = badges.first()
        val text =
            if (badges.size == 1) {
                getString(Res.string.badge_receive_one, badgeNameText(first.badge))
            } else {
                getString(Res.string.badge_receive_many, badges.size)
            }
        val result = toast.show(text, getString(Res.string.badge_toast_view)) { ToastArt(first) }
        done(next)
        if (result == DiaryToastResult.ActionPerformed) open(badges)
    }
}

@Composable
private fun ToastArt(badge: NewBadge, modifier: Modifier = Modifier) {
    Image(
        rememberBadgePainter(badge.badge, badge.tier, number = badge.artNumber, size = DiaryBadgeSize.toast),
        contentDescription = null,
        modifier = modifier.size(DiaryBadgeSize.toast)
    )
}
