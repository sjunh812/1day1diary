package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import kotlin.math.ceil
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.designsystem.resources.Res as DesignRes
import org.sjhstudio.diary.core.designsystem.resources.ds_language
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.size_gb
import org.sjhstudio.diary.core.ui.resources.size_kb
import org.sjhstudio.diary.core.ui.resources.size_mb

internal enum class ByteUnit { KB, MB, GB }

/** 화면에 보일 크기. [tenths]는 단위로 잰 값의 10배 */
internal data class ByteSize(val tenths: Long, val unit: ByteUnit)

private const val KILO = 1_000.0
private const val MEGA = KILO * KILO
private const val GIGA = MEGA * KILO
private const val ONE_DECIMAL_BELOW = 10.0

/**
 * 사람이 읽는 크기
 * Android·iOS 파일 앱과 같게 1,000 단위로 재서 파일 앱에 보이는 숫자와 맞춤
 * 공간이 부족하다고 알릴 때 적게 말하지 않게 마지막 자리를 올림
 * 예: 637KB, 1.2MB, 850MB, 1.2GB
 */
internal fun byteSize(bytes: Long): ByteSize {
    val mega = bytes / MEGA
    return when {
        ceil(bytes / KILO) < KILO -> ByteSize(tenths(ceil(bytes / KILO)), ByteUnit.KB)
        mega < ONE_DECIMAL_BELOW -> ByteSize(tenths(mega), ByteUnit.MB)
        ceil(mega) < KILO -> ByteSize(tenths(ceil(mega)), ByteUnit.MB)
        else -> ByteSize(tenths(bytes / GIGA), ByteUnit.GB)
    }
}

/** 소수 한 자리로 올림 */
private fun tenths(value: Double): Long = ceil(value * TENTHS).toLong()

/** 단위를 붙인 크기(850MB · 1,2 Go) */
@Composable
fun sizeText(bytes: Long): String {
    val size = byteSize(bytes)
    return stringResource(size.unit.text, rememberDiaryCountFormat().decimal(size.tenths))
}

/** 토스트처럼 화면 밖에서 만드는 [sizeText] */
suspend fun Long.sizeTextOutside(): String {
    val size = byteSize(this)
    val count = localeCountFormat(getString(DesignRes.string.ds_language), systemLocaleTag())
    return getString(size.unit.text, count.decimal(size.tenths))
}

private val ByteUnit.text: StringResource
    get() = when (this) {
        ByteUnit.KB -> Res.string.size_kb
        ByteUnit.MB -> Res.string.size_mb
        ByteUnit.GB -> Res.string.size_gb
    }
