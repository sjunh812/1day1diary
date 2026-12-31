package org.sjhstudio.diary.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.core.os.BundleCompat
import kotlin.math.sqrt

/**
 * 위젯 하나를 [sizes]가지 크기로 그릴 때 한 벌에 쓸 수 있는 그림 바이트 수. 모두 더해 화면 1.5장까지
 * 넘으면 운영체제가 위젯을 받지 않음. 폴더블은 접었을 때와 폈을 때로 네 벌
 */
internal fun bitmapRoom(context: Context, sizes: Int): Float =
    context.resources.displayMetrics.run { widthPixels * heightPixels * SCREENS * COLOR_BYTES } / sizes

/** [bytes]짜리 그림을 [room]에 맞추려고 가로세로를 줄이는 비율 */
internal fun fit(room: Float, bytes: Float): Float = if (bytes <= room) 1f else sqrt(room / bytes)

/** 홈 화면이 이 위젯에 쓸 크기 수. 안드로이드 12 아래는 세로와 가로 둘 */
internal fun Bundle.sizeCount(): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 2
    return BundleCompat.getParcelableArrayList(this, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)?.size?.coerceAtLeast(1)
        ?: 2
}

/** 점 하나에 드는 바이트 수(ARGB) */
internal const val COLOR_BYTES = 4
private const val SCREENS = 1.5f
