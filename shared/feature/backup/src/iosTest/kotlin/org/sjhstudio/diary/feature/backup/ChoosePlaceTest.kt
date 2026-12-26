package org.sjhstudio.diary.feature.backup

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import platform.UIKit.UIViewController

class ChoosePlaceTest {
    /** 시스템은 창을 띄우지 못해도 알리지 않음. 기다리면 저장할 곳 고르기 버튼이 먹통이 됨 */
    @Test
    fun a_picker_that_cannot_open_ends_without_a_place() = runTest(timeout = 5.seconds) {
        val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "choose-place-${Random.nextLong()}.zip"
        FileSystem.SYSTEM.write(file) { writeUtf8("백업") }

        assertNull(UIViewController().choosePlace(file.toString()))

        FileSystem.SYSTEM.delete(file)
    }
}
