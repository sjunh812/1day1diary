package org.sjhstudio.diary.app

import kotlin.time.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.sjhstudio.diary.app.dev.DevUpdate
import org.sjhstudio.diary.core.data.AppUpdateRepository
import org.sjhstudio.diary.core.data.RemoteValues
import org.sjhstudio.diary.core.data.StoreUpdates
import org.sjhstudio.diary.core.model.InstallStep
import org.sjhstudio.diary.core.model.StoreCheck
import platform.Foundation.NSUserDefaults

private const val UPDATE_ARGUMENT = "diaryUpdate"
private const val FAKE_VERSION = "99.0"

internal class IosDebugUpdate(private val real: StoreUpdates) : StoreUpdates by real {
    val mode = MutableStateFlow(
        when (NSUserDefaults.standardUserDefaults.stringForKey(UPDATE_ARGUMENT)) {
            "available" -> DevUpdate.AVAILABLE
            "note" -> DevUpdate.NOTE
            "required" -> DevUpdate.REQUIRED
            else -> DevUpdate.REAL
        }
    )
    override val previewInstalls get() = if (mode.value == DevUpdate.REAL) null else emptyFlow<InstallStep>()
    override val installed get() = if (mode.value == DevUpdate.REAL) real.installed else "0"
    override val checkEvery get() = if (mode.value == DevUpdate.REAL) real.checkEvery else Duration.ZERO
    override suspend fun check() = if (mode.value == DevUpdate.REAL) real.check() else StoreCheck.Available(FAKE_VERSION)
    val values = RemoteValues { key ->
        when {
            mode.value == DevUpdate.REQUIRED && key == AppUpdateRepository.KEY_MIN_VERSION -> FAKE_VERSION
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_VERSION -> FAKE_VERSION
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_PREFIX + "ko" -> "결제 뒤에도 광고가 보이던 문제를 고쳤어요."
            mode.value == DevUpdate.NOTE && key == AppUpdateRepository.KEY_NOTE_PREFIX + "en" -> "Fixed ads showing after purchase."
            else -> IosUpdate.remote.string(key)
        }
    }
}
