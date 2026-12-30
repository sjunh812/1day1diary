package org.sjhstudio.diary.feature.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.sjhstudio.diary.core.data.lock.DefaultLockRepository
import org.sjhstudio.diary.core.data.lock.LockRepository
import org.sjhstudio.diary.core.datastore.LockStore
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.Pin
import org.sjhstudio.diary.core.platform.AuthPrompt
import org.sjhstudio.diary.core.platform.AuthResult
import org.sjhstudio.diary.core.platform.BiometricStatus
import org.sjhstudio.diary.core.platform.DeviceAuthenticator
import org.sjhstudio.diary.core.platform.Telemetry
import org.sjhstudio.diary.core.testing.FakePinKeyStore
import org.sjhstudio.diary.core.testing.InMemoryDataStore
import org.sjhstudio.diary.core.testing.TestTelemetry
import org.sjhstudio.diary.feature.lock.resources.Res
import org.sjhstudio.diary.feature.lock.resources.forgot_confirm
import org.sjhstudio.diary.feature.lock.resources.lock_forgot
import org.sjhstudio.diary.feature.lock.resources.pin_setup_title

/** 새 비밀번호 정하기는 관문이 정함. 화면이 들고 있지 않아 다시 잠기거나 앱이 새로 뜨면 남지 않음(contracts/lock.md) */
@OptIn(ExperimentalTestApi::class)
class LockFlowUiTest {
    private val repository =
        DefaultLockRepository(
            LockStore(InMemoryDataStore<Preferences>(emptyPreferences())),
            FakePinKeyStore(),
            keyWork = Dispatchers.Unconfined
        )

    @BeforeTest
    fun setUp() {
        runBlocking { repository.setPin(checkNotNull(Pin.of("2580"))) }
        startKoin {
            modules(
                lockFeatureModule,
                module {
                    single<LockRepository> { repository }
                    single<Telemetry> { TestTelemetry }
                }
            )
        }
    }

    @AfterTest
    fun tearDown() = stopKoin()

    @Test
    fun owner_check_hands_the_reset_to_the_gate_and_relocking_ends_it() = runComposeUiTest {
        var resetting by mutableStateOf(false)
        var verified = 0
        var forgot = ""
        var confirm = ""
        var setupTitle = ""
        setContent {
            forgot = stringResource(Res.string.lock_forgot)
            confirm = stringResource(Res.string.forgot_confirm)
            setupTitle = stringResource(Res.string.pin_setup_title)
            DiaryTheme(darkTheme = false) {
                LockFlow(
                    needsNewPin = false,
                    resetting = resetting,
                    biometricEnabled = false,
                    returnedLocked = MutableSharedFlow(),
                    onUnlock = {},
                    onKeyMissing = {},
                    onKeepLock = {},
                    onLockTurnedOff = {},
                    onVerifyOwner = {
                        verified++
                        resetting = true
                    },
                    onCancelReset = { resetting = false },
                    withoutRelock = { it() },
                    authenticator = OwnerOnly
                )
            }
        }

        onNodeWithText(forgot).performClick()
        onNodeWithText(confirm).performClick()
        waitUntilExactlyOneExists(hasText(setupTitle), TIMEOUT)
        assertEquals(1, verified)

        // 관문이 다시 잠그면 정하던 화면 대신 숫자판
        resetting = false
        waitUntilExactlyOneExists(hasText(forgot), TIMEOUT)
        onNodeWithText(setupTitle).assertDoesNotExist()
    }

    /** 창이 떠 있는 동안 앱을 나갔다 오면 시스템이 창을 닫음. 그때 온 신호도 놓치지 않고 다시 띄움 */
    @Test
    fun returning_while_the_biometric_prompt_is_up_asks_again() = runComposeUiTest {
        val returned = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        val biometric = Biometric()
        setContent {
            DiaryTheme(darkTheme = false) {
                LockFlow(
                    needsNewPin = false,
                    resetting = false,
                    biometricEnabled = true,
                    returnedLocked = returned,
                    onUnlock = {},
                    onKeyMissing = {},
                    onKeepLock = {},
                    onLockTurnedOff = {},
                    onVerifyOwner = {},
                    onCancelReset = {},
                    withoutRelock = { it() },
                    authenticator = biometric
                )
            }
        }
        waitUntil(timeoutMillis = TIMEOUT) { biometric.asked == 1 }

        returned.tryEmit(Unit)
        biometric.answer.complete(AuthResult.Canceled)

        waitUntil(timeoutMillis = TIMEOUT) { biometric.asked == 2 }
    }

    private class Biometric : DeviceAuthenticator {
        val answer = CompletableDeferred<AuthResult>()
        var asked = 0

        override fun biometricStatus() = BiometricStatus.Available

        override fun isDeviceSecure() = true

        override suspend fun authenticateBiometric(prompt: AuthPrompt): AuthResult {
            asked++
            return answer.await()
        }

        override suspend fun authenticateDeviceOwner(prompt: AuthPrompt) = AuthResult.Canceled
    }

    private object OwnerOnly : DeviceAuthenticator {
        override fun biometricStatus() = BiometricStatus.Unavailable

        override fun isDeviceSecure() = true

        override suspend fun authenticateBiometric(prompt: AuthPrompt) = AuthResult.Canceled

        override suspend fun authenticateDeviceOwner(prompt: AuthPrompt) = AuthResult.Success
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
