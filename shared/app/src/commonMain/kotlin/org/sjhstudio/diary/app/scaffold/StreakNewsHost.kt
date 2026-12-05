package org.sjhstudio.diary.app.scaffold

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.app.resources.Res
import org.sjhstudio.diary.app.resources.streak_toast
import org.sjhstudio.diary.app.resources.streak_toast_action
import org.sjhstudio.diary.app.resources.streak_toast_three
import org.sjhstudio.diary.app.resources.streak_toast_two
import org.sjhstudio.diary.app.resources.write_saved
import org.sjhstudio.diary.core.designsystem.component.DiaryToastResult
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.ui.grouped
import org.sjhstudio.diary.core.ui.rememberNotificationAccess

/**
 * 저장 뒤 소식(스펙 016 FR-004). 저장 토스트나 연속 토스트 하나, 그 뒤 알림 허용 묻기
 * 연속 토스트의 [기록 보기]는 기록 시트를 엶
 */
@Composable
internal fun StreakNewsHost(streakNews: StreakNews, toast: DiaryToastState) {
    val notifications = rememberNotificationAccess()
    val shown by streakNews.news.collectAsStateWithLifecycle()
    LaunchedEffect(shown, toast, notifications) {
        val current = shown ?: return@LaunchedEffect
        when (val news = current.news) {
            SaveNews.Saved -> toast.show(getString(Res.string.write_saved))

            is SaveNews.Streak -> {
                val text =
                    when (news.days) {
                        2 -> getString(Res.string.streak_toast_two)
                        3 -> getString(Res.string.streak_toast_three)
                        else -> getPluralString(Res.plurals.streak_toast, news.days, news.days.grouped())
                    }
                // 시트를 먼저 열어 알림 허용 묻기가 시트가 닫힐 때까지 기다리게 함
                if (toast.show(text, getString(Res.string.streak_toast_action)) == DiaryToastResult.ActionPerformed) streakNews.openSheet()
            }

            SaveNews.AskNotification -> notifications.askInContext()
        }
        streakNews.newsClosed(current.id)
    }
}
