package org.sjhstudio.diary.feature.settings

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.sjhstudio.diary.core.model.AppVersion
import org.sjhstudio.diary.core.model.DiaryFont
import org.sjhstudio.diary.feature.settings.resources.Res
import org.sjhstudio.diary.feature.settings.resources.font_name_busan_dandi_myeongjo
import org.sjhstudio.diary.feature.settings.resources.font_name_busan_dandi_myeongjo_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_busan_dandi_myeongjo_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_caveat
import org.sjhstudio.diary.feature.settings.resources.font_name_caveat_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_changwon_round
import org.sjhstudio.diary.feature.settings.resources.font_name_chill_round
import org.sjhstudio.diary.feature.settings.resources.font_name_chill_round_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_gowun_batang
import org.sjhstudio.diary.feature.settings.resources.font_name_gowun_batang_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_gowun_batang_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_hachi_maru_pop
import org.sjhstudio.diary.feature.settings.resources.font_name_hachi_maru_pop_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_hakgyoansim_badasseugi
import org.sjhstudio.diary.feature.settings.resources.font_name_hakgyoansim_geurimilgi
import org.sjhstudio.diary.feature.settings.resources.font_name_hakgyoansim_geurimilgi_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_handlee
import org.sjhstudio.diary.feature.settings.resources.font_name_handlee_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_huninn
import org.sjhstudio.diary.feature.settings.resources.font_name_huninn_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_iansui
import org.sjhstudio.diary.feature.settings.resources.font_name_iansui_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_indie_flower
import org.sjhstudio.diary.feature.settings.resources.font_name_indie_flower_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_jason_handwriting_1
import org.sjhstudio.diary.feature.settings.resources.font_name_jason_handwriting_1_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_kalam
import org.sjhstudio.diary.feature.settings.resources.font_name_kalam_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_klee_one
import org.sjhstudio.diary.feature.settings.resources.font_name_klee_one_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_kyobo_2019
import org.sjhstudio.diary.feature.settings.resources.font_name_kyobo_2019_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_kyobo_2019_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_marker_gothic
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_marker_gothic_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_wenkai_gb
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_wenkai_gb_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_wenkai_tc
import org.sjhstudio.diary.feature.settings.resources.font_name_lxgw_wenkai_tc_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_nanum_cheer
import org.sjhstudio.diary.feature.settings.resources.font_name_nanum_jeomggol
import org.sjhstudio.diary.feature.settings.resources.font_name_nanum_jeomggol_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_nanum_jeomggol_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_sans_sc
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_sans_sc_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_sans_tc
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_sans_tc_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_serif_sc
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_serif_sc_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_serif_tc
import org.sjhstudio.diary.feature.settings.resources.font_name_noto_serif_tc_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_nunito
import org.sjhstudio.diary.feature.settings.resources.font_name_nunito_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_ownglyph_wiseelist
import org.sjhstudio.diary.feature.settings.resources.font_name_ownglyph_wiseelist_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_ownglyph_wiseelist_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_patrick_hand
import org.sjhstudio.diary.feature.settings.resources.font_name_patrick_hand_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_pretendard
import org.sjhstudio.diary.feature.settings.resources.font_name_quicksand
import org.sjhstudio.diary.feature.settings.resources.font_name_quicksand_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_rix_watermelon
import org.sjhstudio.diary.feature.settings.resources.font_name_sejong_geulggot
import org.sjhstudio.diary.feature.settings.resources.font_name_sejong_geulggot_ko
import org.sjhstudio.diary.feature.settings.resources.font_name_sejong_geulggot_latin
import org.sjhstudio.diary.feature.settings.resources.font_name_shadows_into_light
import org.sjhstudio.diary.feature.settings.resources.font_name_shadows_into_light_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_shippori_mincho
import org.sjhstudio.diary.feature.settings.resources.font_name_shippori_mincho_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_system
import org.sjhstudio.diary.feature.settings.resources.font_name_xiaolai
import org.sjhstudio.diary.feature.settings.resources.font_name_xiaolai_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_yomogi
import org.sjhstudio.diary.feature.settings.resources.font_name_yomogi_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_yozai_light
import org.sjhstudio.diary.feature.settings.resources.font_name_yozai_light_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_zcool_kuaile
import org.sjhstudio.diary.feature.settings.resources.font_name_zcool_kuaile_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_kurenaido
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_kurenaido_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_maru_gothic
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_maru_gothic_sample
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_old_mincho
import org.sjhstudio.diary.feature.settings.resources.font_name_zen_old_mincho_sample

internal fun fontDownloadSize(font: DiaryFont): String = when (font) {
    DiaryFont.BUSAN_DANDI_MYEONGJO -> "7.0MB"
    DiaryFont.GOWUN_BATANG -> "8.4MB"
    DiaryFont.KYOBO_2019 -> "7.4MB"
    DiaryFont.OWNGLYPH_WISEELIST -> "7.2MB"
    DiaryFont.NANUM_JEOMGGOL -> "6.7MB"
    DiaryFont.SEJONG_GEULGGOT -> "7.8MB"
    DiaryFont.HAKGYOANSIM_GEURIMILGI -> "6.0MB"
    DiaryFont.ZEN_MARU_GOTHIC -> "3.7MB"
    DiaryFont.KLEE_ONE -> "8.3MB"
    DiaryFont.SHIPPORI_MINCHO -> "8.3MB"
    DiaryFont.YOMOGI -> "3.9MB"
    DiaryFont.ZEN_KURENAIDO -> "4.1MB"
    DiaryFont.HACHI_MARU_POP -> "4.2MB"
    DiaryFont.ZEN_OLD_MINCHO -> "5.2MB"
    DiaryFont.HUNINN -> "4.5MB"
    DiaryFont.JASON_HANDWRITING_1 -> "8.5MB"
    DiaryFont.IANSUI -> "9.0MB"
    DiaryFont.LXGW_WENKAI_TC -> "12.5MB"
    DiaryFont.NOTO_SERIF_TC -> "16.1MB"
    DiaryFont.NOTO_SANS_TC -> "11.4MB"
    DiaryFont.CHILL_ROUND -> "5.9MB"
    DiaryFont.LXGW_WENKAI_GB -> "25.0MB"
    DiaryFont.LXGW_MARKER_GOTHIC -> "3.5MB"
    DiaryFont.ZCOOL_KUAILE -> "1.4MB"
    DiaryFont.NOTO_SERIF_SC -> "24.0MB"
    DiaryFont.NOTO_SANS_SC -> "16.9MB"
    DiaryFont.XIAOLAI -> "21.2MB"
    DiaryFont.YOZAI_LIGHT -> "14.5MB"
    DiaryFont.NUNITO -> "270KB"
    DiaryFont.QUICKSAND -> "122KB"
    DiaryFont.CAVEAT -> "394KB"
    DiaryFont.PATRICK_HAND -> "210KB"
    DiaryFont.KALAM -> "417KB"
    DiaryFont.INDIE_FLOWER -> "106KB"
    DiaryFont.SHADOWS_INTO_LIGHT -> "53KB"
    DiaryFont.HANDLEE -> "38KB"
    else -> ""
}

/**
 * 글꼴이 들어온 버전. 같은 기능 업데이트(앞 두 자리) 동안만 목록에 "새 글꼴"을 보임
 * 교보손글씨 2019는 1.7.4에 있다가 2.0.0에서 빠졌고 교보문고 서면 확인 뒤 다시 들어옴
 */
private val FONT_NEW_IN: Map<DiaryFont, String> = mapOf(
    DiaryFont.KYOBO_2019 to "2.4",
    DiaryFont.HAKGYOANSIM_GEURIMILGI to "2.8"
)

/** 지금 앱 버전에서 새로 들어온 글꼴 */
internal fun newFontsIn(appVersion: String): Set<DiaryFont> =
    FONT_NEW_IN.filterValues { AppVersion.sameFeatureRelease(it, appVersion) }.keys

internal fun DiaryFont.label(): StringResource = when (this) {
    DiaryFont.SYSTEM -> Res.string.font_name_system
    DiaryFont.PRETENDARD -> Res.string.font_name_pretendard
    DiaryFont.HAKGYOANSIM_BADASSEUGI -> Res.string.font_name_hakgyoansim_badasseugi
    DiaryFont.CHANGWON_ROUND -> Res.string.font_name_changwon_round
    DiaryFont.BUSAN_DANDI_MYEONGJO -> Res.string.font_name_busan_dandi_myeongjo
    DiaryFont.GOWUN_BATANG -> Res.string.font_name_gowun_batang
    DiaryFont.OWNGLYPH_WISEELIST -> Res.string.font_name_ownglyph_wiseelist
    DiaryFont.KYOBO_2019 -> Res.string.font_name_kyobo_2019
    DiaryFont.NANUM_JEOMGGOL -> Res.string.font_name_nanum_jeomggol
    DiaryFont.NANUM_CHEER -> Res.string.font_name_nanum_cheer
    DiaryFont.RIX_WATERMELON -> Res.string.font_name_rix_watermelon
    DiaryFont.SEJONG_GEULGGOT -> Res.string.font_name_sejong_geulggot
    DiaryFont.HAKGYOANSIM_GEURIMILGI -> Res.string.font_name_hakgyoansim_geurimilgi
    DiaryFont.ZEN_MARU_GOTHIC -> Res.string.font_name_zen_maru_gothic
    DiaryFont.KLEE_ONE -> Res.string.font_name_klee_one
    DiaryFont.SHIPPORI_MINCHO -> Res.string.font_name_shippori_mincho
    DiaryFont.YOMOGI -> Res.string.font_name_yomogi
    DiaryFont.ZEN_KURENAIDO -> Res.string.font_name_zen_kurenaido
    DiaryFont.HACHI_MARU_POP -> Res.string.font_name_hachi_maru_pop
    DiaryFont.ZEN_OLD_MINCHO -> Res.string.font_name_zen_old_mincho
    DiaryFont.HUNINN -> Res.string.font_name_huninn
    DiaryFont.JASON_HANDWRITING_1 -> Res.string.font_name_jason_handwriting_1
    DiaryFont.IANSUI -> Res.string.font_name_iansui
    DiaryFont.LXGW_WENKAI_TC -> Res.string.font_name_lxgw_wenkai_tc
    DiaryFont.NOTO_SERIF_TC -> Res.string.font_name_noto_serif_tc
    DiaryFont.NOTO_SANS_TC -> Res.string.font_name_noto_sans_tc
    DiaryFont.CHILL_ROUND -> Res.string.font_name_chill_round
    DiaryFont.LXGW_WENKAI_GB -> Res.string.font_name_lxgw_wenkai_gb
    DiaryFont.LXGW_MARKER_GOTHIC -> Res.string.font_name_lxgw_marker_gothic
    DiaryFont.ZCOOL_KUAILE -> Res.string.font_name_zcool_kuaile
    DiaryFont.NOTO_SERIF_SC -> Res.string.font_name_noto_serif_sc
    DiaryFont.NOTO_SANS_SC -> Res.string.font_name_noto_sans_sc
    DiaryFont.XIAOLAI -> Res.string.font_name_xiaolai
    DiaryFont.YOZAI_LIGHT -> Res.string.font_name_yozai_light
    DiaryFont.NUNITO -> Res.string.font_name_nunito
    DiaryFont.QUICKSAND -> Res.string.font_name_quicksand
    DiaryFont.CAVEAT -> Res.string.font_name_caveat
    DiaryFont.PATRICK_HAND -> Res.string.font_name_patrick_hand
    DiaryFont.KALAM -> Res.string.font_name_kalam
    DiaryFont.INDIE_FLOWER -> Res.string.font_name_indie_flower
    DiaryFont.SHADOWS_INTO_LIGHT -> Res.string.font_name_shadows_into_light
    DiaryFont.HANDLEE -> Res.string.font_name_handlee
}

/**
 * 받기 전 글꼴의 이름 그림(그 글꼴로 그린 이름, 투명 바탕)
 * 한국어와 영어 목록에 함께 나오는 글꼴만 이름 그림을 두 벌로 둠
 */
internal fun DiaryFont.namePreview(korean: Boolean): DrawableResource? = when (this) {
    DiaryFont.BUSAN_DANDI_MYEONGJO ->
        if (korean) Res.drawable.font_name_busan_dandi_myeongjo_ko else Res.drawable.font_name_busan_dandi_myeongjo_latin

    DiaryFont.GOWUN_BATANG -> if (korean) Res.drawable.font_name_gowun_batang_ko else Res.drawable.font_name_gowun_batang_latin

    DiaryFont.OWNGLYPH_WISEELIST ->
        if (korean) Res.drawable.font_name_ownglyph_wiseelist_ko else Res.drawable.font_name_ownglyph_wiseelist_latin

    DiaryFont.KYOBO_2019 -> if (korean) Res.drawable.font_name_kyobo_2019_ko else Res.drawable.font_name_kyobo_2019_latin

    DiaryFont.NANUM_JEOMGGOL -> if (korean) Res.drawable.font_name_nanum_jeomggol_ko else Res.drawable.font_name_nanum_jeomggol_latin

    DiaryFont.SEJONG_GEULGGOT -> if (korean) Res.drawable.font_name_sejong_geulggot_ko else Res.drawable.font_name_sejong_geulggot_latin

    DiaryFont.HAKGYOANSIM_GEURIMILGI -> Res.drawable.font_name_hakgyoansim_geurimilgi_sample

    DiaryFont.ZEN_MARU_GOTHIC -> Res.drawable.font_name_zen_maru_gothic_sample

    DiaryFont.KLEE_ONE -> Res.drawable.font_name_klee_one_sample

    DiaryFont.SHIPPORI_MINCHO -> Res.drawable.font_name_shippori_mincho_sample

    DiaryFont.YOMOGI -> Res.drawable.font_name_yomogi_sample

    DiaryFont.ZEN_KURENAIDO -> Res.drawable.font_name_zen_kurenaido_sample

    DiaryFont.HACHI_MARU_POP -> Res.drawable.font_name_hachi_maru_pop_sample

    DiaryFont.ZEN_OLD_MINCHO -> Res.drawable.font_name_zen_old_mincho_sample

    DiaryFont.HUNINN -> Res.drawable.font_name_huninn_sample

    DiaryFont.JASON_HANDWRITING_1 -> Res.drawable.font_name_jason_handwriting_1_sample

    DiaryFont.IANSUI -> Res.drawable.font_name_iansui_sample

    DiaryFont.LXGW_WENKAI_TC -> Res.drawable.font_name_lxgw_wenkai_tc_sample

    DiaryFont.NOTO_SERIF_TC -> Res.drawable.font_name_noto_serif_tc_sample

    DiaryFont.NOTO_SANS_TC -> Res.drawable.font_name_noto_sans_tc_sample

    DiaryFont.CHILL_ROUND -> Res.drawable.font_name_chill_round_sample

    DiaryFont.LXGW_WENKAI_GB -> Res.drawable.font_name_lxgw_wenkai_gb_sample

    DiaryFont.LXGW_MARKER_GOTHIC -> Res.drawable.font_name_lxgw_marker_gothic_sample

    DiaryFont.ZCOOL_KUAILE -> Res.drawable.font_name_zcool_kuaile_sample

    DiaryFont.NOTO_SERIF_SC -> Res.drawable.font_name_noto_serif_sc_sample

    DiaryFont.NOTO_SANS_SC -> Res.drawable.font_name_noto_sans_sc_sample

    DiaryFont.XIAOLAI -> Res.drawable.font_name_xiaolai_sample

    DiaryFont.YOZAI_LIGHT -> Res.drawable.font_name_yozai_light_sample

    DiaryFont.NUNITO -> Res.drawable.font_name_nunito_sample

    DiaryFont.QUICKSAND -> Res.drawable.font_name_quicksand_sample

    DiaryFont.CAVEAT -> Res.drawable.font_name_caveat_sample

    DiaryFont.PATRICK_HAND -> Res.drawable.font_name_patrick_hand_sample

    DiaryFont.KALAM -> Res.drawable.font_name_kalam_sample

    DiaryFont.INDIE_FLOWER -> Res.drawable.font_name_indie_flower_sample

    DiaryFont.SHADOWS_INTO_LIGHT -> Res.drawable.font_name_shadows_into_light_sample

    DiaryFont.HANDLEE -> Res.drawable.font_name_handlee_sample

    else -> null
}
