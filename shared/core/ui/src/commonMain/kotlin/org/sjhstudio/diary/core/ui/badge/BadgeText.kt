package org.sjhstudio.diary.core.ui.badge

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.model.badge.Badge
import org.sjhstudio.diary.core.ui.rememberDiaryCountFormat
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.allStringResources

/** 배지 이름 */
@Composable
fun badgeName(badge: Badge): String = stringResource(badgeText(badge, "name"))

/** 배지 이름. 화면 밖(토스트 글)에서 */
suspend fun badgeNameText(badge: Badge): String = getString(badgeText(badge, "name"))

/** 받는 조건 한 줄. 단계 배지는 [tier] 단계(못 받았으면 첫 단계)의 문턱 */
@Composable
fun badgeCondition(badge: Badge, tier: Int): String {
    val condition = badgeText(badge, "condition")
    if (!badge.tiered) return stringResource(condition)
    val goal = badge.tiers[tier.coerceIn(1, badge.tiers.size) - 1]
    return stringResource(condition, rememberDiaryCountFormat().format(goal))
}

/** 숨은 배지 힌트. 받기 전에도 보임 */
@Composable
fun badgeHint(badge: Badge): String = stringResource(badgeText(badge, "hint"))

internal fun badgeText(badge: Badge, kind: String): StringResource {
    val name = "badge_${badge.id}_$kind"
    return checkNotNull(Res.allStringResources[name]) { name }
}
