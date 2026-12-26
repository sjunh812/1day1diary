package org.sjhstudio.diary.feature.badge

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.model.badge.NewBadge
import org.sjhstudio.diary.core.ui.badge.badgeName
import org.sjhstudio.diary.feature.badge.resources.Res
import org.sjhstudio.diary.feature.badge.resources.badge_receive_confirm
import org.sjhstudio.diary.feature.badge.resources.badge_receive_go
import org.sjhstudio.diary.feature.badge.resources.badge_receive_many
import org.sjhstudio.diary.feature.badge.resources.badge_receive_one
import org.sjhstudio.diary.feature.badge.resources.badge_receive_one_go
import org.sjhstudio.diary.feature.badge.resources.badge_share

// 배지 받는 카드를 실제 대화상자째 띄워 제목과 버튼이 나오는지
@OptIn(ExperimentalTestApi::class)
class BadgeReceiveCardUiTest {
    @Test
    fun one_badge_has_open_and_confirm_actions() = runComposeUiTest {
        var opens = 0
        var go = ""
        var confirms = 0
        var title = ""
        var share = ""
        var confirm = ""
        setContent {
            title = stringResource(Res.string.badge_receive_one, badgeName(Badge.NIGHT))
            share = stringResource(Res.string.badge_share)
            go = stringResource(Res.string.badge_receive_one_go)
            confirm = stringResource(Res.string.badge_receive_confirm)
            DiaryTheme(darkTheme = false) {
                BadgeReceiveCard(badges(Badge.NIGHT), onOpen = { opens++ }, onDismiss = { confirms++ })
            }
        }
        onNode(hasText(title)).assertExists()
        onNode(hasText(share)).assertDoesNotExist()
        onNode(medals).performScrollTo().performClick()
        assertEquals(1, opens)
        onNode(hasText(go)).performScrollTo().performClick()
        onNode(hasText(confirm)).performScrollTo().performClick()
        assertEquals(2, opens)
        assertEquals(1, confirms)
    }

    @Test
    fun many_badges_open_in_the_dialog_without_share() = runComposeUiTest {
        var opens = 0
        var title = ""
        var share = ""
        var go = ""
        val many = badges(Badge.NIGHT, Badge.RAINY, Badge.PHOTO_ENTRIES, Badge.FIRST_ENTRY)
        setContent {
            title = stringResource(Res.string.badge_receive_many, many.size)
            share = stringResource(Res.string.badge_share)
            go = stringResource(Res.string.badge_receive_go)
            DiaryTheme(darkTheme = false) {
                BadgeReceiveCard(many, onOpen = { opens++ }, onDismiss = {})
            }
        }
        onNode(hasText(title)).assertExists()
        onNode(hasText(share)).assertDoesNotExist()
        onNode(medals).performScrollTo().performClick()
        assertEquals(1, opens)
        onNode(hasText(go)).performScrollTo().performClick()
        assertEquals(2, opens)
    }

    /** 제목과 버튼이 이름과 가는 곳을 말해 화면 읽기에서는 뺀 메달 */
    private val medals = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)

    private fun badges(vararg badges: Badge) = badges.map { NewBadge(it, 1, LocalDate(2026, 12, 15)) }
}
