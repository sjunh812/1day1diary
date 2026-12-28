package org.sjhstudio.diary.core.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme
import org.sjhstudio.diary.core.ui.ShownMoodLook

class WidgetSnapshotWriterTest {
    private val disk = FakeFileSystem().apply {
        createDirectories("/media".toPath())
        write("/media/a.jpg".toPath()) { writeUtf8("a") }
        write("/media/b.jpg".toPath()) { writeUtf8("b") }
    }
    private val root = "/group/widget".toPath()
    private var full = false

    /** 요약을 쓸 때 공간이 모자람 */
    private val fileSystem =
        object : ForwardingFileSystem(disk) {
            override fun onPathParameter(path: Path, functionName: String, parameterName: String): Path {
                if (full && functionName == "sink" && path.name.endsWith(".json.tmp")) throw IOException("ENOSPC")
                return path
            }
        }
    private var drawn = 0
    private val sides = mutableListOf<Int>()
    private var readable = true
    private val writer =
        WidgetSnapshotWriter(
            fileSystem,
            root,
            faces = { _, folder ->
                drawn++
                disk.write(folder / "good.png") { writeUtf8("face") }
            },
            shrink = { source, target, maxSide, _ ->
                sides += maxSide
                if (readable) disk.copy(source.toPath(), target.toPath())
                readable
            },
            samplePhoto = { "sample".encodeToByteArray() }
        )

    private suspend fun content(photo: String, locked: Boolean = false, look: ShownMoodLook = ShownMoodLook()) = contentOf(
        diaryOf(
            "2026-12-28" to listOf(Mood.GOOD),
            "2025-12-28" to listOf(Mood.GOOD),
            details = mapOf("2025-12-28" to WidgetEntry("글", "/media/$photo"))
        ),
        "2026-12-28",
        "2026-12-29",
        setup = setup(locked, look)
    )

    private suspend fun WidgetSnapshotWriter.write(content: WidgetContent) = write(content.setup.locked) { content }

    private fun summary(): JsonObject = SnapshotJson.parseToJsonElement(disk.read(root / "snapshot.json") { readUtf8() }).jsonObject

    private fun names(folder: String) = disk.listOrNull(root / folder).orEmpty().map { it.name }.toSet()

    @Test
    fun summary_points_to_files_that_exist() = runTest {
        writer.write(content("a.jpg"))
        val summary = summary()
        val memory = summary.getValue("days").jsonArray.first().jsonObject.getValue("memory").jsonObject
        assertEquals("entry", memory.getValue("kind").jsonPrimitive.content)
        assertTrue(disk.exists(root / memory.getValue("photo").jsonPrimitive.content))
        assertTrue(disk.exists(root / summary.getValue("faces").jsonPrimitive.content / "good.png"))
        assertEquals(2, summary.getValue("days").jsonArray.size)
    }

    @Test
    fun old_photo_is_removed_and_faces_are_drawn_once_for_a_theme() = runTest {
        writer.write(content("a.jpg"))
        writer.write(content("b.jpg"))
        assertEquals(setOf("b.jpg", "sample.jpg"), names("photos"))
        assertEquals(1, drawn)
        writer.write(content("b.jpg", look = ShownMoodLook(MoodTheme.DOT)))
        assertEquals(2, drawn)
        assertEquals(1, names("faces").size)
    }

    @Test
    fun stopping_midway_keeps_the_summary_and_the_photo_it_points_to() = runTest {
        writer.write(content("a.jpg"))
        full = true
        assertFailsWith<IOException> { writer.write(content("b.jpg")) }
        assertTrue(disk.exists(root / "photos/a.jpg"))
        assertTrue("photos/a.jpg" in summary().toString())
    }

    @Test
    fun turning_the_lock_on_removes_mood_text_and_photo() = runTest {
        writer.write(content("a.jpg"))
        writer.write(content("a.jpg", locked = true))
        assertEquals(setOf("sample.jpg"), names("photos"))
        assertEquals("true", summary().getValue("locked").jsonPrimitive.content)
        assertFalse("글" in summary().getValue("days").toString().replace("글자", ""))
    }

    @Test
    fun everything_goes_when_the_locked_summary_cannot_be_written() = runTest {
        writer.write(content("a.jpg"))
        full = true
        assertFailsWith<IOException> { writer.write(content("a.jpg", locked = true)) }
        assertFalse(disk.exists(root))
    }

    @Test
    fun unreadable_diary_clears_old_text_only_when_locked() = runTest {
        writer.write(content("a.jpg"))
        assertFailsWith<IllegalStateException> { writer.write(locked = false) { error("일기 DB") } }
        assertTrue(disk.exists(root / "snapshot.json"))
        assertFailsWith<IllegalStateException> { writer.write(locked = true) { error("일기 DB") } }
        assertFalse(disk.exists(root))
    }

    @Test
    fun a_missing_photo_does_not_stop_the_rest() = runTest {
        writer.write(content("gone.jpg"))
        assertEquals(setOf("sample.jpg"), names("photos"))
        assertTrue("\"text\":\"글\"" in summary().toString())
    }

    // 목록용 썸네일을 넘기면 위젯에서 흐리게 늘어남
    @Test
    fun photo_is_shrunk_to_the_widget_size_once() = runTest {
        writer.write(content("a.jpg"))
        writer.write(content("a.jpg"))
        assertEquals(listOf(WIDGET_PHOTO_SIDE), sides)
    }

    @Test
    fun a_photo_that_cannot_be_read_leaves_nothing_behind() = runTest {
        readable = false
        writer.write(content("a.jpg"))
        assertEquals(setOf("sample.jpg"), names("photos"))
        assertFalse("photos/a.jpg" in summary().toString())
    }

    // 테마 그림은 카드와 같은 색이면 모양이 묻힘
    @Test
    fun card_under_a_theme_picture_is_paler_than_the_mood_color() = runTest {
        suspend fun card(look: ShownMoodLook, mode: String): String {
            writer.write(content("a.jpg", look = look))
            val moods = summary().getValue(mode).jsonObject.getValue("moods").jsonObject
            return moods.getValue(Mood.GOOD.id).jsonObject.getValue("background").jsonPrimitive.content
        }
        val basic = ShownMoodLook()
        assertEquals("#FBD4B6", card(basic, "light"))
        assertEquals("#FBD4B6", card(basic, "dark"))
        for (theme in MoodTheme.entries - MoodTheme.BASIC) {
            val look = ShownMoodLook(theme)
            assertEquals("#FDEEE2", card(look, "light"), "$theme")
            assertTrue(card(look, "dark") !in setOf("#FBD4B6", "#FDEEE2"), "$theme")
        }
    }
}
