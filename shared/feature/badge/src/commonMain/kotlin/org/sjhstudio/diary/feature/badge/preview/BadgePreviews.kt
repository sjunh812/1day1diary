package org.sjhstudio.diary.feature.badge.preview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import org.sjhstudio.diary.core.designsystem.component.DiaryToastHost
import org.sjhstudio.diary.core.designsystem.component.DiaryToastState
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.BadgeBook
import org.sjhstudio.diary.core.model.badge.BadgeStatus
import org.sjhstudio.diary.core.model.badge.BadgeView
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.ui.badge.BadgeShareStyle
import org.sjhstudio.diary.feature.badge.BadgeChip
import org.sjhstudio.diary.feature.badge.BadgeDetailScreen
import org.sjhstudio.diary.feature.badge.BadgeDetailState
import org.sjhstudio.diary.feature.badge.BadgeReceiveContent
import org.sjhstudio.diary.feature.badge.BadgeShareScreen
import org.sjhstudio.diary.feature.badge.BadgeShareUiState
import org.sjhstudio.diary.feature.badge.BadgeToast
import org.sjhstudio.diary.feature.badge.BadgeToasts
import org.sjhstudio.diary.feature.badge.BadgesScreen
import org.sjhstudio.diary.feature.badge.NearbyBadgeSheet

private val day = LocalDate(2026, 12, 13)

// 매일 쓰기 3단계, 몇 개 받음, 새 배지 하나, 나머지는 진행 중
private val book =
    BadgeBook(
        Badge.entries.map { badge ->
            val achieved =
                when (badge) {
                    Badge.DAILY_STREAK -> listOf(LocalDate(2026, 3, 7), LocalDate(2026, 4, 1), day)
                    Badge.FIRST_ENTRY, Badge.NIGHT, Badge.RAINY, Badge.PHOTO_ENTRIES, Badge.CHATTY_DAY -> listOf(day)
                    else -> emptyList()
                }
            BadgeView(
                BadgeStatus(badge, achieved, progress = 2, goal = badge.tiers.lastOrNull() ?: 1),
                achieved,
                fresh =
                    badge == Badge.NIGHT
            )
        },
        hasNews = true
    )

private val seen = BadgeBook(book.badges.map { it.copy(fresh = false) })

private val empty = BadgeBook(book.badges.map { it.copy(achieved = emptyList(), fresh = false) })

@Composable
private fun Themed(dark: Boolean, content: @Composable () -> Unit) = DiaryTheme(darkTheme = dark) { content() }

@Preview(name = "배지 모음 · 라이트", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun CollectionLight() = Themed(false) { BadgesScreen(book, onBack = {}, onOpen = {}) }

@Preview(name = "배지 모음 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun CollectionDark() = Themed(true) { BadgesScreen(book, onBack = {}, onOpen = {}) }

@Preview(name = "배지 모음 · 태블릿", locale = "ko", widthDp = 1024, heightDp = 720)
@Composable
private fun CollectionTablet() = Themed(false) { BadgesScreen(book, onBack = {}, onOpen = {}) }

private val nearbyBook =
    BadgeBook(
        book.badges.map { view ->
            when (view.badge) {
                Badge.PHOTO_ENTRIES -> BadgeView(BadgeStatus(view.badge, emptyList(), 9, 10), emptyList(), false)
                Badge.ENTRY_COUNT -> BadgeView(BadgeStatus(view.badge, listOf(day), 49, 50), listOf(day), false)
                Badge.FAVORITES -> BadgeView(BadgeStatus(view.badge, emptyList(), 8, 10), emptyList(), false)
                else -> view.copy(fresh = false)
            }
        }
    )

@Preview(name = "다음 배지 · 카드", locale = "ko", widthDp = 390, heightDp = 844)
@Preview(name = "다음 배지 · 카드 · 큰 글자", locale = "ko", widthDp = 320, heightDp = 720, fontScale = 2f)
@Composable
private fun NearbyCardPreview() = Themed(false) { BadgesScreen(nearbyBook, onBack = {}, onOpen = {}) }

@Preview(name = "다음 배지 · 시트", locale = "ko", widthDp = 390, heightDp = 844)
@Preview(name = "다음 배지 · 시트 · 태블릿", locale = "ko", widthDp = 1024, heightDp = 720)
@Composable
private fun NearbySheetPreview() = Themed(false) {
    BadgesScreen(nearbyBook, onBack = {}, onOpen = {})
    NearbyBadgeSheet(nearbyBook.nearby, onDismiss = {}, onOpen = {})
}

@Preview(name = "다음 배지 · 시트 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun NearbySheetDarkPreview() = Themed(true) {
    BadgesScreen(nearbyBook, onBack = {}, onOpen = {})
    NearbyBadgeSheet(nearbyBook.nearby, onDismiss = {}, onOpen = {})
}

@Composable
private fun Detail(badge: Badge, dark: Boolean = false) = Themed(dark) {
    BadgeDetailScreen(BadgeDetailState(book, badge, lastYear = null), onBack = {}, onOpen = {}, onOpenEntry = {}, onShare = {})
}

@Preview(name = "배지 상세 · 단계 배지", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailTiered() = Detail(Badge.DAILY_STREAK)

@Preview(name = "배지 상세 · 단계 배지 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailTieredDark() = Detail(Badge.DAILY_STREAK, dark = true)

@Preview(name = "배지 상세 · 받은 배지", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailEarned() = Detail(Badge.NIGHT)

@Preview(name = "배지 상세 · 받은 배지 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailEarnedDark() = Detail(Badge.NIGHT, dark = true)

@Preview(name = "배지 상세 · 못 받음", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailLocked() = Detail(Badge.MORNING)

@Preview(name = "배지 상세 · 못 받음 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailLockedDark() = Detail(Badge.MORNING, dark = true)

@Preview(name = "배지 상세 · 숨은 배지", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailHidden() = Detail(Badge.SAME_TIME)

@Preview(name = "배지 상세 · 숨은 배지 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun DetailHiddenDark() = Detail(Badge.SAME_TIME, dark = true)

@Preview(name = "돌아보기 배지 칩 · 라이트", locale = "ko", widthDp = 390)
@Composable
private fun ChipLight() = Themed(false) { BadgeChip(book, onOpen = {}) }

@Preview(name = "돌아보기 배지 칩 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun ChipDark() = Themed(true) { BadgeChip(book, onOpen = {}) }

@Preview(name = "돌아보기 배지 칩 · 새 배지 없음", locale = "ko", widthDp = 390)
@Composable
private fun ChipSeen() = Themed(false) { BadgeChip(seen, onOpen = {}) }

@Preview(name = "돌아보기 배지 칩 · 새 배지 없음 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun ChipSeenDark() = Themed(true) { BadgeChip(seen, onOpen = {}) }

@Preview(name = "돌아보기 배지 칩 · 없음", locale = "ko", widthDp = 390)
@Composable
private fun ChipEmpty() = Themed(false) { BadgeChip(empty, onOpen = {}) }

@Preview(name = "돌아보기 배지 칩 · 없음 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun ChipEmptyDark() = Themed(true) { BadgeChip(empty, onOpen = {}) }

private val one = listOf(NewBadge(Badge.NIGHT, 1, day))
private val many = listOf(Badge.NIGHT, Badge.RAINY, Badge.PHOTO_ENTRIES, Badge.FIRST_ENTRY, Badge.CHATTY_DAY).map { NewBadge(it, 1, day) }

@Preview(name = "받는 카드 · 하나", locale = "ko", widthDp = 320)
@Composable
private fun ReceiveOne() = Themed(false) { BadgeReceiveContent(one, onOpen = {}, onConfirm = {}) }

@Preview(name = "받는 카드 · 하나 · 다크", locale = "ko", widthDp = 320)
@Composable
private fun ReceiveOneDark() = Themed(true) { BadgeReceiveContent(one, onOpen = {}, onConfirm = {}) }

@Preview(name = "받는 카드 · 여럿", locale = "ko", widthDp = 320)
@Composable
private fun ReceiveMany() = Themed(false) { BadgeReceiveContent(many, onOpen = {}, onConfirm = {}) }

@Preview(name = "받는 카드 · 여럿 · 다크", locale = "ko", widthDp = 320)
@Composable
private fun ReceiveManyDark() = Themed(true) { BadgeReceiveContent(many, onOpen = {}, onConfirm = {}) }

@Composable
private fun Share(style: BadgeShareStyle, dark: Boolean = false) = Themed(dark) {
    BadgeShareScreen(
        BadgeShareUiState(book[Badge.NIGHT], style),
        busy = false,
        layer = rememberGraphicsLayer(),
        onBack = {},
        onStyle = {},
        onShare = {}
    )
}

@Preview(name = "배지 공유 · 카드", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ShareCard() = Share(BadgeShareStyle.Card)

@Preview(name = "배지 공유 · 카드 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ShareCardDark() = Share(BadgeShareStyle.Card, dark = true)

@Preview(name = "배지 공유 · 스티커", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ShareSticker() = Share(BadgeShareStyle.Sticker)

@Preview(name = "배지 공유 · 스티커 · 다크", locale = "ko", widthDp = 390, heightDp = 844)
@Composable
private fun ShareStickerDark() = Share(BadgeShareStyle.Sticker, dark = true)

// 긴 언어·큰 글자: 이름 줄바꿈과 글자 줄임
@Preview(name = "배지 모음 · 스페인어 큰 글자", locale = "es", fontScale = 2f, widthDp = 360, heightDp = 844)
@Composable
private fun CollectionLongLarge() = Themed(false) { BadgesScreen(book, onBack = {}, onOpen = {}) }

@Preview(name = "배지 상세 · 단계 · 스페인어 큰 글자", locale = "es", fontScale = 2f, widthDp = 360, heightDp = 844)
@Composable
private fun DetailTieredLongLarge() = Detail(Badge.DAILY_STREAK)

@Preview(name = "배지 공유 · 스티커 · 스페인어", locale = "es", widthDp = 390, heightDp = 844)
@Composable
private fun ShareStickerLong() = Share(BadgeShareStyle.Sticker)

// 인터랙티브 미리보기에서 뜸
@Composable
private fun Toast(badges: List<NewBadge>, dark: Boolean) = Themed(dark) {
    val toast = remember { DiaryToastState() }
    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.BottomCenter) {
        BadgeToasts(BadgeToast(1, badges), toast, quiet = false, onDone = {}, onOpen = {})
        DiaryToastHost(toast)
    }
}

@Preview(name = "배지 토스트 · 하나", locale = "ko", widthDp = 390)
@Composable
private fun ToastOne() = Toast(one, dark = false)

@Preview(name = "배지 토스트 · 여럿 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun ToastManyDark() = Toast(many, dark = true)

@Preview(name = "배지 토스트 · 하나 · 다크", locale = "ko", widthDp = 390)
@Composable
private fun ToastOneDark() = Toast(one, dark = true)

@Preview(name = "배지 토스트 · 여럿", locale = "ko", widthDp = 390)
@Composable
private fun ToastMany() = Toast(many, dark = false)
