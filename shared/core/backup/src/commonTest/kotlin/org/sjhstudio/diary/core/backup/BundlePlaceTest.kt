package org.sjhstudio.diary.core.backup

import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.sjhstudio.diary.core.model.BundleStep
import org.sjhstudio.diary.core.testing.FakeDrive

/** 파일로 백업하기에서 고른 자리. 이미 있는 백업과 저장 창이 뜬 채 꺼진 앱 */
class BundlePlaceTest {
    private val fs = FileSystem.SYSTEM
    private lateinit var dir: Path
    private lateinit var a: TestPhone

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
        a.write("one")
        val controller = a.controller(backgroundScope)
        val target = controller.stagedTarget("a.zip")
        controller.saveBundle(target) { _, _ -> }
        controller.markBundle(BundleStep.PLACING)
        val next = a.controller(backgroundScope)

        assertEquals(BundleStep.PLACING, next.takeStoppedBundle())

        assertNull(next.takeStoppedBundle())
        assertFalse(fs.exists(target.stagedPath!!.toPath()))
    }
}
