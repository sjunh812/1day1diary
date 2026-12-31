package org.sjhstudio.diary.feature.settings

import org.jetbrains.compose.resources.StringResource
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.license_busan
import org.sjhstudio.diary.feature.settings.resources.license_changwon_round
import org.sjhstudio.diary.feature.settings.resources.license_kyobo
import org.sjhstudio.diary.feature.settings.resources.license_naver
import org.sjhstudio.diary.feature.settings.resources.license_ofl
import org.sjhstudio.diary.feature.settings.resources.license_ownglyph
import org.sjhstudio.diary.feature.settings.resources.license_sejong
import org.sjhstudio.diary.feature.settings.resources.license_watermelon

/**
 * 글꼴 라이선스 갈래
 * 줄 아래에 이름을 보임
 */
internal enum class FontLicense(val label: StringResource) {
    OFL(Res.string.license_ofl),
    NAVER(Res.string.license_naver),
    CHANGWON_ROUND(Res.string.license_changwon_round),
    BUSAN(Res.string.license_busan),
    WATERMELON(Res.string.license_watermelon),
    SEJONG(Res.string.license_sejong),
    OWNGLYPH(Res.string.license_ownglyph),
    KYOBO(Res.string.license_kyobo)
}

/**
 * 글꼴 하나의 고지(`docs/release.md` 글꼴 라이선스)
 * 전문은 디자인 시스템 모듈의 `files/licenses/<file>`에 받은 원문 그대로 있음
 */
internal data class FontLicenseNotice(val font: DiaryFont, val license: FontLicense, val file: String)

/**
 * 고지 화면의 글꼴 순서(`docs/design.md` 일기 본문 글꼴 표)
 * 시스템 글꼴은 앱에 넣지 않아 없음
 */
internal val FONT_NOTICES: List<FontLicenseNotice> =
    listOf(
        FontLicenseNotice(DiaryFont.PRETENDARD, FontLicense.OFL, "pretendard.txt"),
        FontLicenseNotice(DiaryFont.HAKGYOANSIM_BADASSEUGI, FontLicense.OFL, "hakgyoansim_badasseugi.txt"),
        FontLicenseNotice(DiaryFont.CHANGWON_ROUND, FontLicense.CHANGWON_ROUND, "changwon_round.txt"),
        FontLicenseNotice(DiaryFont.BUSAN_DANDI_MYEONGJO, FontLicense.BUSAN, "busan_dandi_myeongjo.txt"),
        FontLicenseNotice(DiaryFont.GOWUN_BATANG, FontLicense.OFL, "gowun_batang.txt"),
        FontLicenseNotice(DiaryFont.OWNGLYPH_WISEELIST, FontLicense.OWNGLYPH, "ownglyph_wiseelist.txt"),
        FontLicenseNotice(DiaryFont.KYOBO_2019, FontLicense.KYOBO, "kyobo_2019.txt"),
        FontLicenseNotice(DiaryFont.NANUM_JEOMGGOL, FontLicense.NAVER, "nanum_jeomggol.txt"),
        FontLicenseNotice(DiaryFont.NANUM_CHEER, FontLicense.NAVER, "nanum_cheer.txt"),
        FontLicenseNotice(DiaryFont.RIX_WATERMELON, FontLicense.WATERMELON, "rix_watermelon.txt"),
        FontLicenseNotice(DiaryFont.SEJONG_GEULGGOT, FontLicense.SEJONG, "sejong_geulggot.txt"),
        FontLicenseNotice(DiaryFont.HAKGYOANSIM_GEURIMILGI, FontLicense.OFL, "hakgyoansim_geurimilgi.txt"),
        FontLicenseNotice(DiaryFont.ZEN_MARU_GOTHIC, FontLicense.OFL, "zen_maru_gothic.txt"),
        FontLicenseNotice(DiaryFont.KLEE_ONE, FontLicense.OFL, "klee_one.txt"),
        FontLicenseNotice(DiaryFont.SHIPPORI_MINCHO, FontLicense.OFL, "shippori_mincho.txt"),
        FontLicenseNotice(DiaryFont.YOMOGI, FontLicense.OFL, "yomogi.txt"),
        FontLicenseNotice(DiaryFont.ZEN_KURENAIDO, FontLicense.OFL, "zen_kurenaido.txt"),
        FontLicenseNotice(DiaryFont.HACHI_MARU_POP, FontLicense.OFL, "hachi_maru_pop.txt"),
        FontLicenseNotice(DiaryFont.ZEN_OLD_MINCHO, FontLicense.OFL, "zen_old_mincho.txt"),
        FontLicenseNotice(DiaryFont.HUNINN, FontLicense.OFL, "huninn.txt"),
        FontLicenseNotice(DiaryFont.JASON_HANDWRITING_1, FontLicense.OFL, "jason_handwriting_1.txt"),
        FontLicenseNotice(DiaryFont.IANSUI, FontLicense.OFL, "iansui.txt"),
        FontLicenseNotice(DiaryFont.LXGW_WENKAI_TC, FontLicense.OFL, "lxgw_wenkai_tc.txt"),
        FontLicenseNotice(DiaryFont.NOTO_SERIF_TC, FontLicense.OFL, "noto_serif_tc.txt"),
        FontLicenseNotice(DiaryFont.NOTO_SANS_TC, FontLicense.OFL, "noto_sans_tc.txt"),
        FontLicenseNotice(DiaryFont.CHILL_ROUND, FontLicense.OFL, "chill_round.txt"),
        FontLicenseNotice(DiaryFont.LXGW_WENKAI_GB, FontLicense.OFL, "lxgw_wenkai_gb.txt"),
        FontLicenseNotice(DiaryFont.LXGW_MARKER_GOTHIC, FontLicense.OFL, "lxgw_marker_gothic.txt"),
        FontLicenseNotice(DiaryFont.ZCOOL_KUAILE, FontLicense.OFL, "zcool_kuaile.txt"),
        FontLicenseNotice(DiaryFont.NOTO_SERIF_SC, FontLicense.OFL, "noto_serif_sc.txt"),
        FontLicenseNotice(DiaryFont.NOTO_SANS_SC, FontLicense.OFL, "noto_sans_sc.txt"),
        FontLicenseNotice(DiaryFont.XIAOLAI, FontLicense.OFL, "xiaolai.txt"),
        FontLicenseNotice(DiaryFont.YOZAI_LIGHT, FontLicense.OFL, "yozai_light.txt"),
        FontLicenseNotice(DiaryFont.NUNITO, FontLicense.OFL, "nunito.txt"),
        FontLicenseNotice(DiaryFont.QUICKSAND, FontLicense.OFL, "quicksand.txt"),
        FontLicenseNotice(DiaryFont.CAVEAT, FontLicense.OFL, "caveat.txt"),
        FontLicenseNotice(DiaryFont.PATRICK_HAND, FontLicense.OFL, "patrick_hand.txt"),
        FontLicenseNotice(DiaryFont.KALAM, FontLicense.OFL, "kalam.txt"),
        FontLicenseNotice(DiaryFont.INDIE_FLOWER, FontLicense.OFL, "indie_flower.txt"),
        FontLicenseNotice(DiaryFont.SHADOWS_INTO_LIGHT, FontLicense.OFL, "shadows_into_light.txt"),
        FontLicenseNotice(DiaryFont.HANDLEE, FontLicense.OFL, "handlee.txt"),
        FontLicenseNotice(DiaryFont.HEEJOY, FontLicense.OFL, "heejoy.txt"),
        FontLicenseNotice(DiaryFont.BUSAN_DANDI_GOTHIC, FontLicense.BUSAN, "busan_dandi_gothic.txt")
    )
