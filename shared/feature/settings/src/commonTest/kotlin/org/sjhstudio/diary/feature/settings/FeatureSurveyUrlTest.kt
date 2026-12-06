package org.sjhstudio.diary.feature.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeatureSurveyUrlTest {
    private val appLanguages = listOf("ko", "en", "ja", "zh-Hant", "zh-Hans", "es", "pt", "de", "fr")

    @Test
    fun each_app_language_opens_its_own_form() {
        val urls = appLanguages.map(::featureSurveyUrl)
        assertEquals(appLanguages.size, urls.toSet().size)
        urls.forEach { assertTrue(it.startsWith("https://docs.google.com/forms/d/e/") && it.endsWith("/viewform"), it) }
    }

    @Test
    fun language_without_a_form_opens_the_english_form() {
        // 앱도 맞는 언어가 없으면 영어로 보임
        val english = featureSurveyUrl("en")
        listOf("it", "ru", "").forEach { assertEquals(english, featureSurveyUrl(it)) }
    }
}
