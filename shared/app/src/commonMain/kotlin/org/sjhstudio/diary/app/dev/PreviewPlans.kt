package org.sjhstudio.diary.app.dev

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.ui.stateInSafely

private class LaunchPlan(value: Plan) : PlanRepository {
    override val plan = MutableStateFlow(value)
}

/** 기본 권한은 스토어 또는 기존 자동화 시험 인자에서만 읽는다. 메뉴 선택은 미리보기용으로 분리한다. */
internal class PreviewPlans(private val real: PlanRepository, scope: CoroutineScope, initial: Plan?) :
    PlanRepository by (initial?.let(::LaunchPlan) ?: real) {
    private data class Selection(val plan: Plan?, val launchArgument: Boolean)

    private val launchAllowsAds = initial?.showsAds != false
    private val choice = MutableStateFlow(Selection(initial, initial != null))
    private val selected = choice.map { it.plan }

    override val forPreview = object : PlanRepository {
        override val plan = combine(real.plan, selected) { original, forced -> forced ?: original }
            .stateInSafely(scope, SharingStarted.Eagerly, initial ?: real.plan.value)
        override val known = combine(real.known, selected) { known, forced -> forced != null || known }
            .stateInSafely(scope, SharingStarted.Eagerly, initial != null || real.known.value)
        override val confirmed = combine(real.confirmed, selected) { original, forced -> forced ?: original }
        override val confirmedNow get() = choice.value.plan ?: real.confirmedNow
    }

    override val allowsAds = combine(real.allowsAds, choice) { allowed, selection -> selection.allowsAds(allowed) }
    override val allowsAdsNow get() = choice.value.allowsAds(real.allowsAdsNow)

    private fun Selection.allowsAds(allowed: Boolean) = launchAllowsAds && (launchArgument || allowed) && plan?.showsAds != false

    fun choose(value: Plan) {
        choice.value = Selection(value, launchArgument = false)
    }
}
