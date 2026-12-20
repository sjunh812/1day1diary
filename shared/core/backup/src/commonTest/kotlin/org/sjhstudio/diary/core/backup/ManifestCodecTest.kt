package org.sjhstudio.diary.core.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ManifestCodecTest {
    private val manifest =
        Manifest(
            createdAt = 1798720200000,
            timeZone = "Asia/Seoul",
            app = ManifestApp("2.0.0", 37, "android"),
            device = ManifestDevice("2f1c", "Galaxy S24"),
            snapshot = ManifestSnapshot("a.db", 10, "aa", 1),
            counts = ManifestCounts(entries = 3, mediaRows = 2),
            media = listOf(ManifestMedia("3f9a", "jpg", 5, true)),
            settings = ManifestSettings(font = "pretendard", lockEnabled = true)
        )

    @Test
    fun language_fonts_are_optional_and_survive_both_formats() {
        val old = assertNotNull(ManifestCodec.decode("""{"settings":{"font":"gowun_batang"}}"""))
        assertNull(old.settings.fontsByLanguage)
        for (version in listOf(Manifest.bundleFormat(0), Manifest.driveFormat(0), Manifest.FORMAT_VERSION)) {
            val choices = mapOf("ko" to "hakgyoansim_geurimilgi", "ja" to "klee_one", "fr" to "system")
            val backup = manifest.copy(formatVersion = version, settings = manifest.settings.copy(fontsByLanguage = choices))
            assertEquals(backup, ManifestCodec.decode(ManifestCodec.encode(backup)))
        }
    }

    @Test
    fun round_trip() = assertEquals(manifest, ManifestCodec.decode(ManifestCodec.encode(manifest)))

    @Test
    fun unknown_keys_are_ignored_and_missing_keys_use_defaults() {
        val read = assertNotNull(ManifestCodec.decode("""{"format":"org.sjhstudio.diary.backup","formatVersion":2,"future":{"a":1}}"""))
        assertEquals(0, read.counts.entries)
        assertEquals(emptyList(), read.media)
    }

    @Test
    fun broken_file_reads_as_null() {
        assertNull(ManifestCodec.decode("{not json"))
        assertNull(ManifestCodec.decode("""{"format":"other"}"""))
        assertEquals(ManifestCheck.BROKEN, ManifestCodec.check(null))
    }

    @Test
    fun newer_format_or_database_needs_newer_app() {
        assertEquals(ManifestCheck.OK, ManifestCodec.check(manifest))
        assertEquals(ManifestCheck.OK, ManifestCodec.check(manifest.copy(formatVersion = 3)))
        assertEquals(ManifestCheck.OK, ManifestCodec.check(manifest.copy(formatVersion = 4)))
        assertEquals(ManifestCheck.NEEDS_NEWER_APP, ManifestCodec.check(manifest.copy(formatVersion = 5)))
        assertEquals(ManifestCheck.NEEDS_NEWER_APP, ManifestCodec.check(manifest.copy(snapshot = manifest.snapshot.copy(dbVersion = 3))))
    }

    @Test
    fun no_diary_content_fields_exist() {
        val text = ManifestCodec.encode(manifest)
        for (key in listOf("body", "plainText", "place", "mood", "path", "pin")) assertFalse("\"$key" in text, key)
    }

    /** 목록 설정 칸은 있어도 그만. 옛 백업은 null, 새 백업은 그대로 읽힘 */
    @Test
    fun list_preview_settings_are_optional() {
        val old =
            assertNotNull(
                ManifestCodec.decode("""{"format":"org.sjhstudio.diary.backup","formatVersion":2,"settings":{"listStyle":"card"}}""")
            )
        assertNull(old.settings.previewLength)
        assertNull(old.settings.showListFormatting)
        val withList = manifest.copy(settings = manifest.settings.copy(previewLength = "full", showListFormatting = true))
        assertEquals(withList, ManifestCodec.decode(ManifestCodec.encode(withList)))
        // 형식 버전은 그대로라 옛 앱도 읽음
        assertEquals(ManifestCheck.OK, ManifestCodec.check(withList))
    }

    /** 배지 칸도 있어도 그만. 옛 백업은 null, 모르는 진행 칸은 건너뜀 */
    @Test
    fun badges_are_optional_and_round_trip() {
        val old = assertNotNull(ManifestCodec.decode("""{"format":"org.sjhstudio.diary.backup","formatVersion":3,"settings":{}}"""))
        assertNull(old.settings.badges)
        val badges =
            ManifestBadges(
                earned = listOf(ManifestBadge("daily_streak", listOf("2026-01-07", "2026-01-30"))),
                progress = ManifestBadgeProgress(
                    searchOpenDays = listOf("2026-02-01"),
                    editSaves = 3,
                    abroad = true,
                    used = listOf("exported")
                )
            )
        val withBadges = manifest.copy(settings = manifest.settings.copy(badges = badges))
        assertEquals(withBadges, ManifestCodec.decode(ManifestCodec.encode(withBadges)))
        assertEquals(ManifestCheck.OK, ManifestCodec.check(withBadges))
        val future =
            assertNotNull(
                ManifestCodec.decode(
                    """{"format":"org.sjhstudio.diary.backup","formatVersion":3,"settings":{"badges":{"progress":{"later":1}}}}"""
                )
            )
        assertEquals(ManifestBadges(), future.settings.badges)
    }

    /**
     * 새 기분이 든 백업만 형식 4로 올려 옛 앱(2.2.x는 2까지, 다음 판은 3까지)이 막게 함
     * 새 기분이 없으면 지금 번호라 옛 앱에서도 복원됨
     */
    @Test
    fun format_version_follows_new_moods() {
        assertEquals(3, Manifest.driveFormat(newMoods = 0))
        assertEquals(4, Manifest.driveFormat(newMoods = 1))
        assertEquals(2, Manifest.bundleFormat(newMoods = 0))
        assertEquals(4, Manifest.bundleFormat(newMoods = 3))
    }
}
