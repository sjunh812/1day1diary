package org.sjhstudio.diary.app.dev

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.ui.stateInSafely

/** 이번 실행에만 쓰는 요금제. 선택 전에는 스토어가 확인한 값만 사용한다. */
internal class PreviewPlans(private val real: PlanRepository, scope: CoroutineScope, initial: Plan?) : PlanRepository {
    // 실행 인자로 시작한 시험과 메뉴에서 고른 무료 미리보기는 광고 허용 조건이 다르다.
    private data class Selection(val plan: Plan?, val launchArgument: Boolean)

    // 기존 iOS 자동화 시험은 실행 인자로 시작하고, 메뉴 선택으로 사진 한도나 내보내기 권한을 바꾸지 않는다.
    override val forDiaryFiles: PlanRepository = if (initial == null) {
        real
    } else {
        object : PlanRepository {
            override val plan = MutableStateFlow<Plan>(initial)
        }
    }

    private val choice = MutableStateFlow(Selection(initial, initial != null))
    private val selected = choice.map { it.plan }
    override val plan = combine(real.plan, selected) { original, forced -> forced ?: original }
        .stateInSafely(scope, SharingStarted.Eagerly, initial ?: real.plan.value)
    override val known = combine(real.known, selected) { known, forced -> forced != null || known }
        .stateInSafely(scope, SharingStarted.Eagerly, initial != null || real.known.value)
    override val confirmed = combine(real.confirmed, selected) { original, forced -> forced ?: original }
    override val confirmedNow get() = choice.value.plan ?: real.confirmedNow
    override val allowsAds = combine(real.allowsAds, choice) { allowed, selection -> selection.allowsAds(allowed) }
    override val allowsAdsNow get() = choice.value.allowsAds(real.allowsAdsNow)

    // 실행 인자로 요금제를 지정한 경우를 제외하면 메뉴와 무관하게 실제 만료를 반영한다.
    override val planForLookReset = if (initial == null) real.planForLookReset else flowOf(null)

    private fun Selection.allowsAds(allowed: Boolean) = (launchArgument || allowed) && plan?.showsAds != false

    fun choose(value: Plan) {
        choice.value = Selection(value, launchArgument = false)
    }
}
