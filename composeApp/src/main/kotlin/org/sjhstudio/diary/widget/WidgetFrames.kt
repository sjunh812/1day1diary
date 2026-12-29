package org.sjhstudio.diary.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.sjhstudio.diary.app.Startup
import org.sjhstudio.diary.app.StartupState
import org.sjhstudio.diary.core.data.Today
import org.sjhstudio.diary.core.designsystem.theme.diaryColors
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.platform.ImageDecoder
import org.sjhstudio.diary.core.ui.MoodFaceBitmaps
import org.sjhstudio.diary.core.ui.hasDarkArt
import org.sjhstudio.diary.core.widget.SharedFrame
import org.sjhstudio.diary.core.widget.WIDGET_PHOTO_SIDE
import org.sjhstudio.diary.core.widget.WidgetCell
import org.sjhstudio.diary.core.widget.WidgetContent
import org.sjhstudio.diary.core.widget.WidgetDay
import org.sjhstudio.diary.core.widget.WidgetFaceSize
import org.sjhstudio.diary.core.widget.WidgetMemory
import org.sjhstudio.diary.core.widget.WidgetMoodName
import org.sjhstudio.diary.core.widget.WidgetPortrait
import org.sjhstudio.diary.core.widget.WidgetRepository
import org.sjhstudio.diary.core.widget.WidgetToday
import org.sjhstudio.diary.core.widget.portrait
import org.sjhstudio.diary.core.widget.widgetSamplePhoto

/** 라이트·다크 그림이 다르면 [night]도 둠. 어느 쪽을 보일지는 색처럼 홈 화면이 고름 */
class WidgetArt(val day: Bitmap, val night: Bitmap? = null)

/** 오늘 네 위젯을 그리는 데 필요한 글과 그림. 그림은 여기서 한 번만 읽음 */
class WidgetFrame(
    val day: WidgetDay,
    /** 고르는 순서대로 */
    val moods: List<WidgetMoodName>,
    val more: String,
    val colors: WidgetColors,
    /** API 31 아래에서만 씀. 그 위에서는 홈 화면이 고름 */
    val night: Boolean,
    private val faces: Map<Dp, Map<Mood, WidgetArt>>,
    /** 기분 색 바탕 위의 큰 표정 */
    private val portraits: Map<WidgetPortrait, Map<Mood, WidgetArt>>,
    val memoryPhoto: Bitmap?,
    val flame: Bitmap,
    val isSample: Boolean,
    /** 배치를 정하는 내용이 같으면 앱을 다시 켜도 같음([KeptViews]) */
    val fingerprint: Int
) {
    /** [size]로 보일 얼굴 */
    fun face(mood: Mood, size: Dp): WidgetArt? = faces.getValue(WidgetFaceSize.nearest(size))[mood]

    fun portrait(mood: Mood, portrait: WidgetPortrait): WidgetArt? = portraits.getValue(portrait)[mood]
}

/** 라이트·다크 값을 함께 넘기면 홈 화면이 고름 */
internal val HOME_PICKS_NIGHT = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** 놓인 위젯이 함께 쓰는 한 벌. 일기나 설정이 바뀌면 [refresh]로 새로 만들고 그리던 위젯은 [current]를 따라감 */
class WidgetFrames(
    private val app: Context,
    private val repository: WidgetRepository,
    private val startup: Startup,
    private val today: Today,
    private val compute: CoroutineDispatcher = Dispatchers.Default
) {
    private val shared = SharedFrame(::load)
    val current: StateFlow<WidgetFrame?> = shared.current

    /** 그리기 시작할 때. 오늘 것이 있으면 다시 읽지 않음 */
    suspend fun ready() = shared.ensure { it.day.date == today.read() && it.night == isNight() }

    suspend fun refresh() = shared.refresh()

    /** 기록 이전 전이면 null로 두고 안내를 보임 */
    private suspend fun load(): WidgetFrame? {
        // 옛 앱의 잠금과 설정을 이은 뒤에 읽음
        startup.start()
        startup.state.first { it is StartupState.Ready }
        // Glance는 화면 스레드에서 부름
        return withContext(compute) { repository.read(days = 0..0)?.let { it.frame(it.days.first().memoryPhoto()) } }
    }

    /** 위젯을 고르는 화면에 보일 견본. 내 일기는 들어가지 않음 */
    suspend fun sample(): WidgetFrame? = withContext(compute) {
        val photo = widgetSamplePhoto()
        repository.sample()?.frame(BitmapFactory.decodeByteArray(photo, 0, photo.size))
    }

    private suspend fun WidgetContent.frame(memoryPhoto: Bitmap?): WidgetFrame {
        val shown = days.first()
        val night = isNight()
        val day = bitmaps(night)
        val dark = if (HOME_PICKS_NIGHT && setup.look.hasDarkArt) bitmaps(dark = true) else null
        suspend fun art(draw: suspend MoodFaceBitmaps.() -> ImageBitmap) =
            WidgetArt(day.draw().asAndroidBitmap(), dark?.draw()?.asAndroidBitmap())
        suspend fun faces(sizes: List<Dp>, moods: List<Mood>) =
            sizes.associateWith { size -> moods.associateWith { mood -> art { face(mood, size) } } }
        return WidgetFrame(
            day = shown,
            moods = moods,
            more = more,
            colors = WidgetColors(setup.brand, setup.look),
            night = night,
            faces = faces(WidgetFaceSize.small, shown.cells().mapNotNull(WidgetCell::mood).distinct()) +
                faces(WidgetFaceSize.regular, Mood.entries),
            portraits = WidgetPortrait.entries.associateWith { portrait ->
                shown.portraits(memoryPhoto).associateWith { mood -> art { portrait(mood, portrait) } }
            },
            memoryPhoto = memoryPhoto,
            flame = emoji(FLAME),
            isSample = shown === sample,
            fingerprint = listOf(shown.fingerprint(), setup.look.toString()).hashCode()
        )
    }

    private fun WidgetDay.memoryPhoto(): Bitmap? = (memory as? WidgetMemory.Entry)?.photo?.let { ImageDecoder.read(it, WIDGET_PHOTO_SIDE) }

    private fun WidgetContent.bitmaps(dark: Boolean) = MoodFaceBitmaps(setup.look, diaryColors(dark).mood, dark, Density(app))

    /** API 31부터 이 값은 휴대폰이 아니라 앱에서 고른 화면 모드라 쓰지 않음 */
    private fun isNight(): Boolean =
        !HOME_PICKS_NIGHT && app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** 이모지는 글자라 옅게 그릴 수 없어 그림으로 */
    private fun emoji(text: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = EMOJI.value * app.resources.displayMetrics.density }
        val metrics = paint.fontMetrics
        val bitmap = createBitmap(
            paint.measureText(text).toInt() + 1,
            (metrics.descent - metrics.ascent).toInt() + 1
        )
        Canvas(bitmap).drawText(text, 0f, -metrics.ascent, paint)
        return bitmap
    }

    private fun WidgetDay.cells(): List<WidgetCell> = month.days + streak.days

    private fun WidgetDay.portraits(memoryPhoto: Bitmap?): Set<Mood> = setOfNotNull(
        (today as? WidgetToday.Written)?.mood,
        (memory as? WidgetMemory.Entry)?.takeIf {
            it.text == null && memoryPhoto == null
        }?.mood
    )

    private companion object {
        val EMOJI = 24.dp
        const val FLAME = "\uD83D\uDD25"
    }
}
