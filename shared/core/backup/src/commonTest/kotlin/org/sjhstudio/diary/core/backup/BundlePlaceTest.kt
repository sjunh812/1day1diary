package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.platform.SaveTarget
import org.sjhstudio.diary.core.testing.FakeDrive

/** 파일로 백업하기에서 고른 자리. 이미 있는 백업과 저장 창이 뜬 채 꺼진 앱 */
class BundlePlaceTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var a: TestPhone
    private lateinit var controller: RestoreController

    @BeforeTest
    fun setUp() {
        dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "bundle-place-${Random.nextLong()}"
        a = TestPhone(dir / "a", FakeDrive(fs), name = "A")
    }

    @AfterTest
    fun tearDown() {
        a.close()
        fs.deleteRecursively(dir)
    }

    /** 쓰다 멈추거나 앱이 꺼지면 새 백업도 예전 백업도 남지 않음 */
    @Test
    fun an_older_backup_is_never_written_over() = runTest {
        a.write("one")
        val older = dir / "older.zip"
        fs.write(older) { writeUtf8("예전 백업") }
        val controller = a.controller(backgroundScope)
        val target = fs.target(older)

        controller.saveBundle(target) { _, _ -> throw IOException("쓰다 실패") }

        assertTrue(target.occupied)
        assertFalse(target.opened)
        assertTrue(fs.exists(older))
        assertEquals("예전 백업", fs.read(older) { readUtf8() })
        assertNull(controller.takeStoppedBundle())
    }

    /** 저장 창이 방금 만든 빈 파일에는 그대로 씀 */
    @Test
    fun an_empty_file_made_by_the_picker_is_written() = runTest {
        a.write("one")
        val fresh = dir / "fresh.zip"
        fs.write(fresh) {}
        val target = fs.target(fresh)

        a.controller(backgroundScope).saveBundle(target) { _, _ -> }

        assertTrue(target.saved)
        assertEquals(target.written, fs.metadata(fresh).size)
    }

    /** 저장 창이 뜬 채 꺼졌으면 저장했는지 모른다고 한 번 알리고, 앱 안의 파일은 지움 */
    @Test
    fun an_app_closed_with_the_picker_open_asks_to_check_once() = runTest {
        val target = staged()
        var closed: BundleStep? = null

        controller.placeStaged {
            // 이때 꺼진 앱을 다시 켬
            closed = a.controller(backgroundScope).takeStoppedBundle()
            null
        }

        assertEquals(BundleStep.PLACING, closed)
        assertFalse(fs.exists(target.stagedPath!!.toPath()))
    }

    /** 고르지 않았거나 화면이 잠겨 창이 닫혔으면 저장하지 않은 것 */
    @Test
    fun a_picker_closed_without_a_choice_is_not_saved() = runTest {
        staged()
        assertNull(controller.placeStaged { null })
        assertEquals(BundleStep.PREPARING, a.store.current().bundleStep)

        assertFailsWith<CancellationException> { controller.placeStaged { throw CancellationException("잠김") } }
        assertEquals(BundleStep.PREPARING, a.store.current().bundleStep)
    }

    /** 화면을 떠나 버린 파일을 만들다 멈췄다고 하지 않음 */
    @Test
    fun a_file_dropped_with_the_picker_open_is_not_told_as_stopped() = runTest {
        staged()

        controller.placeStaged {
            controller.dropStaged()
            null
        }

        assertNull(a.controller(backgroundScope).takeStoppedBundle())
    }

    /** 저장했다고 보인 뒤 앱을 꺼도 다음에 되묻지 않음 */
    @Test
    fun a_chosen_place_is_written_down_before_it_is_told() = runTest {
        staged()

        assertEquals("b.zip", controller.placeStaged { "b.zip" })

        assertNull(a.store.current().bundleStep)
    }

    /** 표시를 적지 못해도 저장은 된 것 */
    @Test
    fun a_chosen_place_is_told_even_when_it_cannot_be_written_down() = runTest {
        staged()
        a.storeFull = true

        assertEquals("b.zip", controller.placeStaged { "b.zip" })
    }

    private suspend fun TestScope.staged(): SaveTarget {
        a.write("one")
        controller = a.controller(backgroundScope)
        return controller.stagedTarget("a.zip").also { target -> controller.saveBundle(target) { _, _ -> } }
    }
}
