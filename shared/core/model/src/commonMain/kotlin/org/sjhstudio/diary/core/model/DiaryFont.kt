package org.sjhstudio.diary.core.model

/**
 * 언어별 앱 글꼴과 시스템 글꼴. 고른 글꼴은 일기 본문과 앱 전체에 씀(헌법 V)
 * 레거시 `font_key` 대응은 contracts/legacy-mapping.md.
 * [exportable]: 내보낸 파일(꾸민 PDF)에 넣어도 되는 글꼴
 * [hasBold]: 굵은 파일을 함께 받는 글꼴. 없으면 굵은 글자는 플랫폼이 정함
 */
enum class DiaryFont(val id: String, val exportable: Boolean = true, val hasBold: Boolean = false) {
    PRETENDARD("pretendard"),
    SYSTEM("system"),
    HAKGYOANSIM_BADASSEUGI("hakgyoansim_badasseugi"),
    CHANGWON_ROUND("changwon_round"),
    BUSAN_DANDI_MYEONGJO("busan_dandi_myeongjo"),
    GOWUN_BATANG("gowun_batang"),
    OWNGLYPH_WISEELIST("ownglyph_wiseelist"),

    /** 교보문고 서면 확인으로 다시 넣음. 원본 파일 그대로, 무료, 앱 화면 표시에만(docs/release.md) */
    KYOBO_2019("kyobo_2019", exportable = false),
    NANUM_JEOMGGOL("nanum_jeomggol"),
    NANUM_CHEER("nanum_cheer"),
    RIX_WATERMELON("rix_watermelon"),
    SEJONG_GEULGGOT("sejong_geulggot"),
    HAKGYOANSIM_GEURIMILGI("hakgyoansim_geurimilgi"),
    ZEN_MARU_GOTHIC("zen_maru_gothic"),
    KLEE_ONE("klee_one"),
    SHIPPORI_MINCHO("shippori_mincho"),
    YOMOGI("yomogi"),
    ZEN_KURENAIDO("zen_kurenaido"),
    HACHI_MARU_POP("hachi_maru_pop"),
    ZEN_OLD_MINCHO("zen_old_mincho"),
    HUNINN("huninn"),
    JASON_HANDWRITING_1("jason_handwriting_1"),
    IANSUI("iansui"),
    LXGW_WENKAI_TC("lxgw_wenkai_tc"),
    NOTO_SERIF_TC("noto_serif_tc"),
    NOTO_SANS_TC("noto_sans_tc"),
    CHILL_ROUND("chill_round"),
    LXGW_WENKAI_GB("lxgw_wenkai_gb"),
    LXGW_MARKER_GOTHIC("lxgw_marker_gothic"),
    ZCOOL_KUAILE("zcool_kuaile"),
    NOTO_SERIF_SC("noto_serif_sc"),
    NOTO_SANS_SC("noto_sans_sc"),
    XIAOLAI("xiaolai"),
    YOZAI_LIGHT("yozai_light"),
    NUNITO("nunito"),
    QUICKSAND("quicksand"),
    CAVEAT("caveat"),
    PATRICK_HAND("patrick_hand"),
    KALAM("kalam"),
    INDIE_FLOWER("indie_flower"),
    SHADOWS_INTO_LIGHT("shadows_into_light"),
    HANDLEE("handlee"),
    HEEJOY("heejoy", hasBold = true),
    BUSAN_DANDI_GOTHIC("busan_dandi_gothic", hasBold = true)
    ;

    companion object {
        val DEFAULT = PRETENDARD

        // 목록 순서: 시스템 → 고딕 → 둥근 글꼴 → 바탕 → 차분한 손글씨 → 귀여운 손글씨
        private val korean = listOf(
            SYSTEM,
            PRETENDARD,
            BUSAN_DANDI_GOTHIC,
            CHANGWON_ROUND,
            // 바탕
            BUSAN_DANDI_MYEONGJO,
            GOWUN_BATANG,
            // 차분한 손글씨
            HEEJOY,
            OWNGLYPH_WISEELIST,
            HAKGYOANSIM_BADASSEUGI,
            SEJONG_GEULGGOT,
            NANUM_JEOMGGOL,
            // 귀여운 손글씨
            HAKGYOANSIM_GEURIMILGI,
            KYOBO_2019,
            NANUM_CHEER,
            RIX_WATERMELON
        )

        /** 한국어 화면에만 보이는 글꼴 */
        private val koreanOnly = setOf(HAKGYOANSIM_GEURIMILGI, HEEJOY, BUSAN_DANDI_GOTHIC)
        private val english = korean - koreanOnly
        private val japanese = listOf(
            SYSTEM,
            ZEN_MARU_GOTHIC,
            SHIPPORI_MINCHO,
            ZEN_OLD_MINCHO,
            KLEE_ONE,
            ZEN_KURENAIDO,
            YOMOGI,
            HACHI_MARU_POP
        )
        private val traditional = listOf(
            SYSTEM,
            NOTO_SANS_TC,
            HUNINN,
            NOTO_SERIF_TC,
            LXGW_WENKAI_TC,
            IANSUI,
            JASON_HANDWRITING_1
        )
        private val simplified = listOf(
            SYSTEM,
            NOTO_SANS_SC,
            CHILL_ROUND,
            NOTO_SERIF_SC,
            LXGW_WENKAI_GB,
            YOZAI_LIGHT,
            XIAOLAI,
            LXGW_MARKER_GOTHIC,
            ZCOOL_KUAILE
        )
        private val european = listOf(
            SYSTEM,
            PRETENDARD,
            NUNITO,
            QUICKSAND,
            BUSAN_DANDI_MYEONGJO,
            GOWUN_BATANG,
            PATRICK_HAND,
            HANDLEE,
            KALAM,
            CAVEAT,
            SHADOWS_INTO_LIGHT,
            INDIE_FLOWER
        )
        private val catalogs = mapOf(
            "ko" to korean, "en" to english, "ja" to japanese,
            "zh-Hant" to traditional, "zh-Hans" to simplified,
            "es" to european, "pt" to european, "de" to european, "fr" to european
        )
        val languages: Set<String> = catalogs.keys

        fun forLanguage(language: String): List<DiaryFont> = catalogs[language] ?: english

        fun defaultFor(language: String): DiaryFont = if (PRETENDARD in forLanguage(language)) PRETENDARD else SYSTEM

        fun fromId(id: String?): DiaryFont? = entries.firstOrNull { it.id == (RENAMED[id] ?: id) }

        /** 시험판에서 앞서 고른 글꼴은 자리를 이은 글꼴로 이음 */
        private val RENAMED =
            listOf("cafe24_surround", "line_seed", "binggrae", "hyemin").associateWith { "changwon_round" } +
                mapOf(
                    "chen_yuluoyan" to "jason_handwriting_1",
                    "gowun_dodum" to "hakgyoansim_badasseugi",
                    "gmarket_sans" to "hakgyoansim_badasseugi",
                    "maru_buri" to "busan_dandi_myeongjo",
                    "kimjungchul_myungjo" to "busan_dandi_myeongjo",
                    "iropke_batang" to "busan_dandi_myeongjo",
                    "hallym_myungjo" to "busan_dandi_myeongjo",
                    "nanum_pen" to "changwon_round",
                    "kcc_jeongbeom" to "changwon_round",
                    "kyobo_2020" to "changwon_round",
                    "gamja_flower" to "rix_watermelon",
                    "hi_melody" to "sejong_geulggot"
                )
    }
}
