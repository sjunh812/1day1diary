package org.sjhstudio.diary.app.dev

import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

@OptIn(ExperimentalCoroutinesApi::class)
class PreviewPlansTest {
    @Test
    fun menu_selection_does_not_grant_or_remove_pdf_access() = runTest {
        val real = FakePlanRepository(Plan.FREE)
        val plans = PreviewPlans(real, backgroundScope, null)
        plans.choose(Plan.PLUS)
        assertEquals(Plan.PLUS, plans.forPreview.confirmedNow)
        assertEquals(Plan.FREE, plans.awaitConfirmed())
        real.plan.value = Plan.PLUS
        plans.choose(Plan.FREE)
        assertEquals(Plan.PLUS, plans.confirmed.first())
        assertEquals(Plan.PLUS, plans.confirmedNow)
    }

    @Test
    fun menu_preview_cannot_increase_the_draft_photo_limit() = runTest {
        val real = FakePlanRepository(Plan.FREE)
        val plans = PreviewPlans(real, backgroundScope, null)
        plans.choose(Plan.PLUS)
        assertEquals(Plan.FREE.photoLimit, plans.awaitConfirmed().photoLimit)
        real.plan.value = Plan.PLUS
        assertEquals(Plan.PLUS.photoLimit, plans.awaitConfirmed().photoLimit)
    }

    @Test
    fun explicit_free_launch_still_resets_paid_settings() = runTest {
        val plans = PreviewPlans(FakePlanRepository(Plan.PLUS), backgroundScope, Plan.FREE)
        plans.choose(Plan.PLUS)
        assertEquals(Plan.PLUS, plans.forPreview.confirmedNow)
        assertEquals(Plan.FREE, plans.confirmed.first())
        assertEquals(Plan.FREE, plans.confirmedNow)
        assertEquals(Plan.FREE, plans.awaitConfirmed())
    }

    @Test
    fun explicit_export_test_plan_survives_menu_changes() = runTest {
        val plans = PreviewPlans(FakePlanRepository(Plan.FREE), backgroundScope, Plan.PLUS)
        plans.choose(Plan.FREE)
        assertEquals(Plan.PLUS, plans.awaitConfirmed())
    }

    @Test
    fun paid_launch_keeps_ads_off_after_free_menu_selection() = runTest {
        for (plan in listOf(Plan.PLUS, Plan.AD_FREE)) {
            val plans = PreviewPlans(FakePlanRepository(Plan.FREE), backgroundScope, plan)
            assertEquals(false, plans.allowsAdsNow)
            plans.choose(Plan.FREE)
            assertEquals(false, plans.allowsAds.first())
            assertEquals(false, plans.allowsAdsNow)
        }
    }

    @Test
    fun explicit_free_launch_argument_allows_test_ads_only_until_a_menu_choice() = runTest {
        val real = FakePlanRepository(Plan.PLUS, known = false)
        val plans = PreviewPlans(real, backgroundScope, Plan.FREE)
        assertEquals(true, plans.allowsAds.first())
        real.known.value = true
        assertEquals(true, plans.allowsAdsNow)
        plans.choose(Plan.FREE)
        assertEquals(false, plans.allowsAds.first())
        assertEquals(false, plans.allowsAdsNow)
    }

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
    fun look_reset_follows_store_expiry_even_during_a_menu_preview() = runTest {
        val real = FakePlanRepository(known = false)
        val plans = PreviewPlans(real, backgroundScope, null)
        assertEquals(false, plans.known.value)
        assertNull(plans.confirmed.first())
        real.plan.value = Plan.PLUS
        real.known.value = true
        runCurrent()
        assertEquals(Plan.PLUS, plans.confirmed.first())
        plans.choose(Plan.FREE)
        runCurrent()
        assertEquals(Plan.FREE, plans.forPreview.confirmedNow)
        assertEquals(Plan.PLUS, plans.confirmed.first())
        plans.choose(Plan.PLUS)
        real.plan.value = Plan.FREE
        assertEquals(Plan.FREE, plans.confirmed.first())
    }
}
