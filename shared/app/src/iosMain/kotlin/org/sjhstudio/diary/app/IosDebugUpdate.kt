package org.sjhstudio.diary.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.sjhstudio.diary.app.dev.DevUpdate
import org.sjhstudio.diary.app.dev.UpdateSample
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.data.RemoteValues
import org.sjhstudio.diary.core.data.StoreUpdates
import platform.Foundation.NSUserDefaults

private const val UPDATE_ARGUMENT = "diaryUpdate"

internal class IosDebugUpdate(private val real: StoreUpdates) : StoreUpdates by real {
    private val selection = MutableStateFlow(
        when (NSUserDefaults.standardUserDefaults.stringForKey(UPDATE_ARGUMENT)) {
            "available" -> DevUpdate.AVAILABLE
            "note" -> DevUpdate.NOTE
            "required" -> DevUpdate.REQUIRED
            else -> DevUpdate.REAL
        }
    )
    val mode = selection.asStateFlow()

    // 실행 인자를 쓰는 상품 화면 시험에만 실제 App Store를 여는 동작을 전달한다.
    private var source = if (mode.value == DevUpdate.REAL) real else UpdateSample(real::start)

    fun choose(value: DevUpdate): Boolean {
        source = if (value == DevUpdate.REAL) real else UpdateSample()
        selection.value = value
        return true
    }

    override val previewInstalls get() = source.previewInstalls
    override val installed get() = source.installed
    override val checkEvery get() = source.checkEvery
    override suspend fun check() = source.check()
    override suspend fun start() = source.start()

    val values = RemoteValues { key ->
        when {
            mode.value == DevUpdate.REQUIRED && key == AppUpdateRepository.KEY_MIN_VERSION -> UpdateSample.VERSION
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_VERSION -> UpdateSample.VERSION
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_PREFIX + "ko" -> "결제 뒤에도 광고가 보이던 문제를 고쳤어요."
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_PREFIX + "en" -> "Fixed ads showing after purchase."
            mode.value == DevUpdate.REAL -> IosUpdate.remote.string(key)
            else -> ""
        }
    }
}
