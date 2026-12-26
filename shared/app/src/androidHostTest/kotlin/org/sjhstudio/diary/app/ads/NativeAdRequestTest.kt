package org.sjhstudio.diary.app.ads

import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.fail
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

class NativeAdRequestTest {
    @Test
    fun onlyTheLoaderIsBuiltOnTheWorkerThread() = runTest {
        val caller = Thread.currentThread()
        val loader = Any()
        val steps = mutableListOf<String>()
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { io ->
            loadNativeAd(
                io = io,
                build = {
                    assertNotSame(caller, Thread.currentThread())
                    steps += "build"
                    loader
                },
                canRequest = {
                    assertSame(caller, Thread.currentThread())
                    steps += "consent"
                    true
                },
                load = {
                    assertSame(caller, Thread.currentThread())
                    assertSame(loader, it)
                    steps += "load"
                },
                onSkipped = { fail("광고를 요청해야 함") }
            )
        }
        assertEquals(listOf("build", "consent", "load"), steps)
    }

    @Test
    fun withdrawingConsentDuringBuildReleasesTheSlot() = runTest {
        var allowed = true
        var released = 0
        loadNativeAd(
            io = StandardTestDispatcher(testScheduler),
            build = { allowed = false },
            canRequest = { allowed },
            load = { fail("동의를 철회한 뒤 광고를 요청함") },
            onSkipped = { released++ }
        )
        assertEquals(1, released)
    }

    @Test
    fun failedBuildOrRequestReleasesTheSlotOnce() = runTest {
        for (failBuild in listOf(true, false)) {
            var released = 0
            val stage = if (failBuild) "build" else "load"
            val thrown =
                assertFailsWith<IllegalStateException> {
                    loadNativeAd(
                        io = StandardTestDispatcher(testScheduler),
                        build = { if (failBuild) error("build") },
                        canRequest = { true },
                        load = { error("load") },
                        onSkipped = { released++ }
                    )
                }
            assertEquals(stage, thrown.message)
            assertEquals(1, released)
        }
    }

    @Test
    fun cancellingBeforeBuildReleasesTheSlot() = runTest {
        var released = 0
        val job =
            launch(start = CoroutineStart.UNDISPATCHED) {
                loadNativeAd(
                    io = StandardTestDispatcher(testScheduler),
                    build = { Unit },
                    canRequest = { true },
                    load = { fail("취소한 뒤 광고를 요청함") },
                    onSkipped = { released++ }
                )
            }
        job.cancel()
        job.join()
        assertEquals(1, released)
    }
}
