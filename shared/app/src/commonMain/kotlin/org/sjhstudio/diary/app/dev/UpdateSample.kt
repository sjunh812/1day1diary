package org.sjhstudio.diary.app.dev

import kotlin.time.Duration
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import org.sjhstudio.diary.core.data.StoreUpdates
import org.sjhstudio.diary.core.model.InstallStep
import org.sjhstudio.diary.core.model.StoreCheck

/** iOS 메뉴에서 고른 업데이트는 이번 예시 안에서만 설치를 마친다. */
internal class UpdateSample(private val presentProduct: (suspend () -> Boolean)? = null) : StoreUpdates {
    override val installed = "0"
    override val checkEvery = Duration.ZERO
    override val installs = emptyFlow<InstallStep>()
    private val events = MutableSharedFlow<InstallStep>(replay = 1)
    override val previewInstalls get() = events

    override suspend fun check(): StoreCheck = if (events.replayCache.isEmpty()) StoreCheck.Available(VERSION) else StoreCheck.None

    override suspend fun start(): Boolean {
        presentProduct?.let { return it() }
        events.emit(InstallStep.Installed)
        return true
    }

    override fun restart() = Unit
    override fun openStorePage() = Unit

    companion object {
        const val VERSION = "99.0"
    }
}
