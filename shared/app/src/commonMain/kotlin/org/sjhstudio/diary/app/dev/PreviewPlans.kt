package org.sjhstudio.diary.app.dev

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import org.sjhstudio.diary.core.data.PlanRepository
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.ui.stateInSafely

/** 이번 실행에만 쓰는 요금제. 선택 전에는 스토어가 확인한 값만 사용한다. */
internal class PreviewPlans(private val real: PlanRepository, scope: CoroutineScope, initial: Plan?) : PlanRepository {
    private val selected = MutableStateFlow(initial)
    override val plan = combine(real.plan, selected) { original, forced -> forced ?: original }
        .stateInSafely(scope, SharingStarted.Eagerly, initial ?: real.plan.value)
    override val known = combine(real.known, selected) { known, forced -> forced != null || known }
        .stateInSafely(scope, SharingStarted.Eagerly, initial != null || real.known.value)
    override val confirmed = combine(real.confirmed, selected) { original, forced -> forced ?: original }
    override val confirmedNow get() = selected.value ?: real.confirmedNow
    override val allowsAds = combine(real.allowsAds, selected) { allowed, forced -> allowed && forced?.showsAds != false }
    override val allowsAdsNow get() = real.allowsAdsNow && selected.value?.showsAds != false
    override val planForLookReset = combine(real.planForLookReset, selected) { original, forced -> original.takeIf { forced == null } }

    fun choose(value: Plan) {
        selected.value = value
    }
}
