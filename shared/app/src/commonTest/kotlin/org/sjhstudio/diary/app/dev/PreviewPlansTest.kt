package org.sjhstudio.diary.app.dev

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.data.AdPlayer
import org.sjhstudio.diary.core.data.AdRepository
import org.sjhstudio.diary.core.data.NoAdPlayer
import org.sjhstudio.diary.core.datastore.AdStore
import org.sjhstudio.diary.core.model.Plan
import org.sjhstudio.diary.core.testing.FakePlanRepository
import org.sjhstudio.diary.core.testing.InMemoryDataStore

class PreviewPlansTest {
    @Test
    fun free_preview_cannot_enable_ads_for_paid_or_unknown_accounts() = runTest {
        val real = FakePlanRepository(Plan.PLUS)
        val plans = PreviewPlans(real, backgroundScope, null)
        val player = object : AdPlayer by NoAdPlayer {
            override val available = true
            override fun askTracking() = error("추적 허용 요청")
            var prepared = false
            override fun prepareInterstitial() {
                prepared = true
            }
        }
        val ads = AdRepository(plans, AdStore(InMemoryDataStore(emptyPreferences())), player)
        plans.choose(Plan.FREE)
        assertEquals(false, ads.showAds.first())
        ads.askTracking()
        ads.prepareAfterSave()
        assertEquals(false, player.prepared)
        real.plan.value = Plan.AD_FREE
        assertEquals(false, ads.showAds.first())
        real.known.value = false
        real.plan.value = Plan.FREE
        assertEquals(false, ads.showAds.first())
        real.known.value = true
        assertEquals(true, ads.showAds.first())
        plans.choose(Plan.PLUS)
        assertEquals(false, ads.showAds.first())
    }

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
