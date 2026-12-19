package org.sjhstudio.diary.app.font

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.FontInstallState
import org.sjhstudio.diary.core.platform.FontInstaller
import org.sjhstudio.diary.core.testing.FakeSettingsRepository

// 고른 글꼴이 받는 글꼴인데 없을 때만 받음
class ChosenFontDownloadTest {
    private fun repository(app: AppSettings) = FakeSettingsRepository(app).apply { fontPreferences.language.value = "ko" }

    @Test
    fun restored_new_fonts_wait_for_explicit_download() = runTest {
        val installer = RecordingInstaller()
        val settings = repository(AppSettings().withFont("ko", DiaryFont.HAKGYOANSIM_GEURIMILGI).withFont("ja", DiaryFont.KLEE_ONE))
        ChosenFontDownload(settings, installer, backgroundScope).start()
        testScheduler.runCurrent()
        settings.fontPreferences.language.value = "ja"
        testScheduler.runCurrent()
        assertTrue(installer.requested.isEmpty())
    }

    private class RecordingInstaller(private val installed: Set<String> = emptySet()) : FontInstaller {
        val requested = mutableListOf<String>()
        var kept: Set<String>? = null

        override fun installedPath(id: String): String? = if (id in installed) "/fonts/$id.ttf" else null

        override fun install(id: String): Flow<FontInstallState> {
            requested += id
            return flowOf(FontInstallState.Downloading(0.5f), FontInstallState.Installed("/fonts/$id.ttf"))
        }

        override fun removeExcept(ids: Set<String>) {
            kept = ids
        }
    }

    @Test
    fun downloads_a_chosen_font_that_is_not_installed() = runTest {
        val installer = RecordingInstaller()
        ChosenFontDownload(repository(AppSettings(font = DiaryFont.SEJONG_GEULGGOT)), installer, backgroundScope).start()
        testScheduler.runCurrent()
        assertEquals(listOf("sejong_geulggot"), installer.requested)
    }

    @Test
    fun skips_bundled_and_installed_fonts() = runTest {
        val installer = RecordingInstaller(installed = setOf("gowun_batang"))
        ChosenFontDownload(repository(AppSettings(font = DiaryFont.NANUM_CHEER)), installer, backgroundScope).start()
        ChosenFontDownload(repository(AppSettings(font = DiaryFont.GOWUN_BATANG)), installer, backgroundScope).start()
        testScheduler.runCurrent()
        assertEquals(emptyList(), installer.requested)
    }

    @Test
    fun removes_files_of_fonts_taken_out_of_the_app() = runTest {
        val installer = RecordingInstaller()
        ChosenFontDownload(repository(AppSettings()), installer, backgroundScope).start()
        testScheduler.runCurrent()
        val kept = checkNotNull(installer.kept)
        assertTrue("sejong_geulggot" in kept && "gowun_batang" in kept)
        assertFalse("gamja_flower" in kept || "hi_melody" in kept || "gowun_dodum" in kept || "kimjungchul_myungjo" in kept)
    }

    /** 앱을 켠 채 다른 기기의 백업을 복원해 받는 글꼴로 바뀌면 다시 열지 않아도 받음 */
    @Test
    fun downloads_when_a_restore_changes_the_font_while_open() = runTest {
        val installer = RecordingInstaller()
        val settings = repository(AppSettings())
        ChosenFontDownload(settings, installer, backgroundScope).start()
        testScheduler.runCurrent()
        assertEquals(emptyList(), installer.requested)

        settings.setFont(DiaryFont.SEJONG_GEULGGOT)
        testScheduler.runCurrent()
        assertEquals(listOf("sejong_geulggot"), installer.requested)
    }
}
