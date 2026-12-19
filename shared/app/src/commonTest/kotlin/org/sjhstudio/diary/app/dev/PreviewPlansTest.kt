package org.sjhstudio.diary.app.dev

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.testing.FakePlanRepository

class PreviewPlansTest {
    @Test
    fun an_unconfirmed_store_and_a_temporary_choice_do_not_reset_settings() = runTest {
        val real = FakePlanRepository(known = false)
        val plans = PreviewPlans(real, backgroundScope, null)
        assertEquals(false, plans.known.value)
        assertNull(plans.confirmed.first())
        real.plan.value = Plan.PLUS
        real.known.value = true
        runCurrent()
        assertEquals(Plan.PLUS, plans.planForLookReset.first())
        plans.choose(Plan.FREE)
        runCurrent()
        assertEquals(Plan.FREE, plans.confirmedNow)
        assertNull(plans.planForLookReset.first())
        assertEquals(Plan.PLUS, real.confirmedNow)
    }
}
