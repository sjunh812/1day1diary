package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.FontResource
import org.sjhstudio.diary.core.data.SettingsRepository
import org.sjhstudio.diary.core.designsystem.resources.Res
import org.sjhstudio.diary.core.designsystem.resources.changwon_round_regular
import org.sjhstudio.diary.core.designsystem.resources.hakgyoansim_badasseugi_light
import org.sjhstudio.diary.core.designsystem.resources.nanum_cheer_regular
import org.sjhstudio.diary.core.designsystem.resources.rix_watermelon_regular
import org.sjhstudio.diary.core.designsystem.theme.BodyFontSize
import org.sjhstudio.diary.core.designsystem.theme.DiaryFontMetrics
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.designsystem.theme.DiaryTypeface
import org.sjhstudio.diary.core.designsystem.theme.pretendardTypeface
import org.sjhstudio.diary.core.designsystem.theme.withTypeface
import org.sjhstudio.diary.core.model.AppSettings
import org.sjhstudio.diary.core.model.BodyTextSize
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.core.platform.FontInstaller

/**
 * 앱에 넣은 본문 글꼴(`docs/design.md` 일기 본문 글꼴)
 * 나머지는 고를 때 받음
 */
val BUNDLED_DIARY_FONTS: Set<DiaryFont> =
    setOf(
        DiaryFont.PRETENDARD,
        DiaryFont.SYSTEM,
        DiaryFont.NANUM_CHEER,
        DiaryFont.CHANGWON_ROUND,
        DiaryFont.HAKGYOANSIM_BADASSEUGI,
        DiaryFont.RIX_WATERMELON
    )

/**
 * 사용자가 고른 글꼴과 그 메트릭
 * 앱에 넣은 글꼴은 리소스에서 읽고, 받는 글꼴은 [installed]의 받은 파일로 만듦
 * 받기 전이거나 읽지 못하면 Pretendard로 보임(글꼴을 받는 동안에도 일기는 읽힘)
 * 고른 글꼴 하나만 읽음
 * 앱 전체 글자에 씀(헌법 V)
 * [installed]는 기본값이 없음. 빠뜨리면 받은 글꼴이 Pretendard로 보임
 */
@Composable
fun diaryBodyTypeface(font: DiaryFont, installed: (DiaryFont) -> FontFamily?): DiaryTypeface = key(font) {
    // iOS의 Font()는 화면 상태 자리를 씀
    // 글꼴마다 자리를 나누지 않으면 글꼴을 바꿀 때 자리가 어긋나 앱이 멈춤
    typefaceOf(font, installed)
}

@Composable
private fun typefaceOf(font: DiaryFont, installed: (DiaryFont) -> FontFamily?): DiaryTypeface = when (font) {
    DiaryFont.SYSTEM -> DiaryTypeface(FontFamily.Default, font.metrics)
    DiaryFont.PRETENDARD -> pretendardTypeface()
    DiaryFont.NANUM_CHEER -> bundledTypeface(font, Res.font.nanum_cheer_regular)
    DiaryFont.CHANGWON_ROUND -> bundledTypeface(font, Res.font.changwon_round_regular)
    DiaryFont.HAKGYOANSIM_BADASSEUGI -> bundledTypeface(font, Res.font.hakgyoansim_badasseugi_light)
    DiaryFont.RIX_WATERMELON -> bundledTypeface(font, Res.font.rix_watermelon_regular)
    else -> installed(font)?.let { DiaryTypeface(it, font.metrics) } ?: pretendardTypeface()
}

@Composable
private fun bundledTypeface(font: DiaryFont, resource: FontResource) =
    DiaryTypeface(FontFamily(Font(resource)), font.metrics, BUNDLED_FONT_FILES[font])

/**
 * 글꼴 파일에서 잰 줄 상자와 문자 잉크 범위(글자 크기 1 기준)
 * 줄 상자는 OS/2 USE_TYPO_METRICS가 켜진 글꼴은 typo 값, 그 밖은 hhea 값(Skia가 고르는 값)
 * 잉크는 자주 쓰는 언어별 표본 문자 경계의 평균. 글꼴 파일을 바꾸면 다시 잼(`docs/design.md` 일기 본문 글꼴)
 */
val DiaryFont.metrics: DiaryFontMetrics?
    get() = when (this) {
        DiaryFont.PRETENDARD -> DiaryFontMetrics.Pretendard
        DiaryFont.SYSTEM -> null
        DiaryFont.HAKGYOANSIM_BADASSEUGI -> DiaryFontMetrics(0.820f, 0.200f, 0.720f, -0.111f)
        DiaryFont.CHANGWON_ROUND -> DiaryFontMetrics(0.940f, 0.260f, 0.768f, -0.052f)
        DiaryFont.BUSAN_DANDI_MYEONGJO -> DiaryFontMetrics(1.130f, 0.385f, 0.789f, -0.161f)
        DiaryFont.GOWUN_BATANG -> DiaryFontMetrics(1.160f, 0.288f, 0.843f, -0.028f)
        DiaryFont.OWNGLYPH_WISEELIST -> DiaryFontMetrics(0.800f, 0.200f, 0.664f, -0.060f)
        DiaryFont.KYOBO_2019 -> DiaryFontMetrics(0.900f, 0.350f, 0.651f, -0.084f)
        DiaryFont.NANUM_JEOMGGOL -> DiaryFontMetrics(0.920f, 0.230f, 0.620f, -0.056f)
        DiaryFont.NANUM_CHEER -> DiaryFontMetrics(0.920f, 0.230f, 0.528f, -0.075f)
        DiaryFont.RIX_WATERMELON -> DiaryFontMetrics(0.929f, 0.236f, 0.719f, -0.095f)
        DiaryFont.SEJONG_GEULGGOT -> DiaryFontMetrics(0.910f, 0.230f, 0.715f, -0.083f)
        DiaryFont.HAKGYOANSIM_GEURIMILGI -> DiaryFontMetrics(0.860f, 0.220f, 0.718f, -0.079f)
        DiaryFont.ZEN_MARU_GOTHIC -> DiaryFontMetrics(1.160f, 0.288f, 0.783f, -0.037f)
        DiaryFont.KLEE_ONE -> DiaryFontMetrics(1.160f, 0.288f, 0.743f, -0.046f)
        DiaryFont.SHIPPORI_MINCHO -> DiaryFontMetrics(1.160f, 0.288f, 0.789f, -0.041f)
        DiaryFont.YOMOGI -> DiaryFontMetrics(1.160f, 0.288f, 0.754f, -0.061f)
        DiaryFont.ZEN_KURENAIDO -> DiaryFontMetrics(1.160f, 0.288f, 0.785f, -0.032f)
        DiaryFont.HACHI_MARU_POP -> DiaryFontMetrics(1.160f, 0.288f, 0.720f, -0.122f)
        DiaryFont.ZEN_OLD_MINCHO -> DiaryFontMetrics(1.160f, 0.288f, 0.775f, -0.033f)
        DiaryFont.HUNINN -> DiaryFontMetrics(0.940f, 0.180f, 0.787f, -0.031f)
        DiaryFont.JASON_HANDWRITING_1 -> DiaryFontMetrics(0.903f, 0.377f, 0.706f, -0.113f)
        DiaryFont.IANSUI -> DiaryFontMetrics(0.940f, 0.180f, 0.758f, -0.059f)
        DiaryFont.LXGW_WENKAI_TC -> DiaryFontMetrics(1.032f, 0.285f, 0.758f, -0.059f)
        DiaryFont.NOTO_SERIF_TC -> DiaryFontMetrics(1.151f, 0.286f, 0.806f, -0.042f)
        DiaryFont.NOTO_SANS_TC -> DiaryFontMetrics(1.160f, 0.288f, 0.785f, -0.040f)
        DiaryFont.CHILL_ROUND -> DiaryFontMetrics(0.850f, 0.150f, 0.757f, -0.058f)
        DiaryFont.LXGW_WENKAI_GB -> DiaryFontMetrics(0.928f, 0.256f, 0.756f, -0.058f)
        DiaryFont.LXGW_MARKER_GOTHIC -> DiaryFontMetrics(0.880f, 0.120f, 0.785f, -0.030f)
        DiaryFont.ZCOOL_KUAILE -> DiaryFontMetrics(0.880f, 0.120f, 0.748f, -0.029f)
        DiaryFont.NOTO_SERIF_SC -> DiaryFontMetrics(1.151f, 0.286f, 0.804f, -0.042f)
        DiaryFont.NOTO_SANS_SC -> DiaryFontMetrics(1.160f, 0.288f, 0.781f, -0.039f)
        DiaryFont.XIAOLAI -> DiaryFontMetrics(0.880f, 0.144f, 0.750f, -0.037f)
        DiaryFont.YOZAI_LIGHT -> DiaryFontMetrics(0.928f, 0.256f, 0.753f, -0.043f)
        DiaryFont.NUNITO -> DiaryFontMetrics(1.011f, 0.353f, 0.695f, -0.032f)
        DiaryFont.QUICKSAND -> DiaryFontMetrics(1.000f, 0.250f, 0.692f, -0.030f)
        DiaryFont.CAVEAT -> DiaryFontMetrics(0.960f, 0.300f, 0.641f, -0.069f)
        DiaryFont.PATRICK_HAND -> DiaryFontMetrics(1.042f, 0.312f, 0.658f, -0.043f)
        DiaryFont.KALAM -> DiaryFontMetrics(1.063f, 0.531f, 0.720f, -0.023f)
        DiaryFont.INDIE_FLOWER -> DiaryFontMetrics(0.971f, 0.488f, 0.612f, -0.061f)
        DiaryFont.SHADOWS_INTO_LIGHT -> DiaryFontMetrics(1.175f, 0.432f, 0.718f, -0.061f)
        DiaryFont.HANDLEE -> DiaryFontMetrics(0.934f, 0.401f, 0.707f, -0.043f)
        DiaryFont.HEEJOY -> DiaryFontMetrics(0.880f, 0.220f, 0.830f, -0.026f)
        DiaryFont.BUSAN_DANDI_GOTHIC -> DiaryFontMetrics(1.130f, 0.385f, 0.763f, -0.177f)
    }

/**
 * 앱에 넣은 글꼴의 리소스 파일 이름(`composeResources/.../font/`)
 * 시작할 때 미리 읽는 쪽이 씀
 * [typefaceOf]의 리소스와 같은 파일이어야 미리 읽은 것이 쓰임
 */
val BUNDLED_FONT_FILES: Map<DiaryFont, String> =
    mapOf(
        DiaryFont.NANUM_CHEER to "nanum_cheer_regular.ttf",
        DiaryFont.CHANGWON_ROUND to "changwon_round_regular.ttf",
        DiaryFont.HAKGYOANSIM_BADASSEUGI to "hakgyoansim_badasseugi_light.ttf",
        DiaryFont.RIX_WATERMELON to "rix_watermelon_regular.ttf"
    )

/**
 * 일기 본문 글자 스타일: 고른 글꼴과 본문 글자 크기 단계
 * 크기는 sp라 기기 글자 크기 위에 곱해짐
 * 글자 크기 단계는 일기 본문에만 걸려서 메뉴와 버튼은 이 스타일을 쓰지 않음
 */
@Composable
fun diaryBodyTextStyle(font: DiaryFont, size: BodyTextSize, installed: (DiaryFont) -> FontFamily?): TextStyle =
    DiaryTheme.typography.reading
        .copy(fontSize = size.fontSizeSp.sp, lineHeight = size.lineHeightSp.sp)
        .withTypeface(diaryBodyTypeface(font, installed))

/**
 * 목록 미리보기
 * 고른 글꼴을 쓰고, 크기는 기본 단계에서 `body`가 되게 같은 비율로 줄임
 * 본문보다 한 단계 작아야 목록이 빽빽하지 않음
 */
@Composable
fun diaryPreviewTextStyle(font: DiaryFont, size: BodyTextSize, installed: (DiaryFont) -> FontFamily?): TextStyle {
    val body = DiaryTheme.typography.body
    val ratio = size.fontSizeSp.toFloat() / BodyTextSize.DEFAULT.fontSizeSp
    return body
        .copy(fontSize = BodyFontSize * ratio, lineHeight = body.lineHeight * ratio)
        .withTypeface(diaryBodyTypeface(font, installed))
}

/**
 * 사용자가 고른 글꼴과 본문 크기
 * 목록 미리보기, 상세, 쓰기가 같이 씀
 */
data class BodyLook(val font: DiaryFont = DiaryFont.DEFAULT, val size: BodyTextSize = BodyTextSize.DEFAULT, val fontPath: String? = null)

/**
 * 설정에서 꺼낸 본문 모양
 * [fontPath]는 글꼴 ID로 받아 둔 파일을 찾음
 */
fun AppSettings.bodyLook(language: String, fontPath: (String) -> String?): BodyLook {
    val chosen = fontFor(language)
    val path = if (chosen in BUNDLED_DIARY_FONTS) null else fontPath(chosen.id)
    val ready = if (path != null || chosen in BUNDLED_DIARY_FONTS) chosen else DiaryFont.defaultFor(language)
    return BodyLook(ready, bodyTextSize, path)
}

/**
 * 화면 모델이 쓰는 본문 모양
 * 홈, 상세, 달력, 찾기, 쓰기, 설정이 같이 씀
 * 글꼴을 바꾸거나 고른 글꼴을 다 받으면 바로 따라오게 화면 모델이 살아 있는 동안 늘 봄
 */
fun SettingsRepository.bodyLookIn(scope: CoroutineScope, fonts: FontInstaller): StateFlow<BodyLook> =
    combine(settings, fonts.changes, fontPreferences.language) { app, _, language ->
        app.bodyLook(language ?: "en", fonts::knownPath)
    }
        .stateInSafely(scope, SharingStarted.Eagerly, BodyLook())
