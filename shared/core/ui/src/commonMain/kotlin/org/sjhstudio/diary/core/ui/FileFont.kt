package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.font.FontFamily
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.core.model.orElseOnFailure

/**
 * 받은 글꼴 파일(`AppFiles.fontDirectory/<id>.ttf`)로 만든 글꼴
 * 경로가 없거나 읽지 못하면 null
 */
@Composable
fun rememberFileFontFamily(path: String?): FontFamily? {
    if (path == null) return null
    return key(path) {
        produceState(loadedFamily(path)) {
            if (value == null) value = cachedFontFamily(path)
        }.value
    }
}

/**
 * 마지막으로 읽은 글꼴 하나를 들고 있음
 * 글꼴 파일은 10MB 안팎이라 화면을 열 때마다 읽으면 그만큼 끊김
 * 글꼴은 하나만 쓰니 하나면 충분
 * 시작할 때 뒤에서 미리 읽는 쪽(FontWarmup)과 화면이 같은 글꼴 객체를 써야 미리 읽은 것이 쓰여서 함께 씀
 */
@OptIn(ExperimentalAtomicApi::class)
private val lastFont = AtomicReference<Pair<String, FontFamily>?>(null)

private val fontRead = Mutex()

@OptIn(ExperimentalAtomicApi::class)
private fun loadedFamily(path: String) = lastFont.load()?.takeIf { it.first == path }?.second

/** 미리 읽기와 화면이 겹쳐도 같은 파일은 한 번만 읽음 */
@OptIn(ExperimentalAtomicApi::class)
suspend fun cachedFontFamily(path: String): FontFamily? = fontRead.withLock {
    loadedFamily(path) ?: withContext(Dispatchers.IO) {
        orElseOnFailure(null) { fontFamilyFromFile(path) }?.also { lastFont.store(path to it) }
    }
}

internal expect fun fontFamilyFromFile(path: String): FontFamily
