package org.sjhstudio.diary.core.ui

import org.sjhstudio.diary.core.model.ClayHair
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.MoodTheme

/** 테마 그림 칸은 기본 얼굴 원보다 큼. Figma 테마 줄에서 기본 얼굴 23, 그림 칸 28 */
internal const val MOOD_ART_SCALE = 28f / 23f

// 기분마다 모양이 거의 같아 하나로 맞추는 테마
private const val GOUACHE_FIT = 0.95f
private const val LINE_FIT = 0.97f
private const val DOT_FIT = 0.94f
private const val BUBBLE_FIT = 1.01f

/**
 * 얼굴 칸에 대한 테마 그림 칸의 배율
 * 그림마다 칠한 넓이가 달라 어느 테마든 기본 얼굴보다 아주 살짝 작아 보이게 맞춤
 * 값은 `scripts/mood-art/measure_size.py`로 재고, 그림을 바꾸면 다시 잼
 */
internal fun ShownMoodLook.artScale(mood: Mood): Float = MOOD_ART_SCALE *
    when (theme) {
        MoodTheme.BASIC -> 1f
        MoodTheme.SHAPE -> mood.shapeFit
        MoodTheme.GOUACHE -> GOUACHE_FIT
        MoodTheme.LINE -> LINE_FIT
        MoodTheme.DOT -> DOT_FIT
        MoodTheme.BUBBLE -> BUBBLE_FIT
        MoodTheme.DOODLE -> mood.doodleFit
        MoodTheme.VEGGIE -> mood.veggieFit
        MoodTheme.CLAY -> hair.fit
    }

/** 도형은 원, 별, 반원처럼 모양이 제각각이라 기분마다 맞춤 */
private val Mood.shapeFit: Float
    get() = when (this) {
        Mood.ANGRY -> 1.02f
        Mood.COOL -> 1.07f
        Mood.SAD -> 1.00f
        Mood.SICK -> 1.12f
        Mood.LAUGH -> 1.05f
        Mood.MEH -> 1.02f
        Mood.BAD -> 1.09f
        Mood.GOOD -> 1.02f
        Mood.TIRED -> 1.01f
        Mood.EXCITED -> 1.07f
        Mood.PROUD -> 1.16f
        Mood.CALM -> 1.07f
        Mood.BORED -> 1.01f
        Mood.ANXIOUS -> 1.24f
        Mood.ANNOYED -> 1.13f
    }

/** 팔다리를 뺀 몸통끼리 크기를 맞춤 */
private val Mood.doodleFit: Float
    get() = when (this) {
        Mood.ANGRY -> 1.21f
        Mood.COOL -> 1.15f
        Mood.SAD -> 1.17f
        Mood.SICK -> 1.21f
        Mood.LAUGH -> 1.13f
        Mood.MEH -> 1.18f
        Mood.BAD -> 1.25f
        Mood.GOOD -> 1.08f
        Mood.TIRED -> 1.04f
        Mood.EXCITED -> 1.20f
        Mood.PROUD -> 1.13f
        Mood.CALM -> 1.16f
        Mood.BORED -> 1.22f
        Mood.ANXIOUS -> 1.27f
        Mood.ANNOYED -> 1.20f
    }

/** 꼭지와 잎이 칸 밖으로 크게 나가지 않는 만큼만 키움 */
private val Mood.veggieFit: Float
    get() = when (this) {
        Mood.ANGRY -> 1.15f
        Mood.COOL -> 1.04f
        Mood.SAD -> 1.00f
        Mood.SICK -> 1.04f
        Mood.LAUGH -> 1.00f
        Mood.MEH -> 1.09f
        Mood.BAD -> 1.13f
        Mood.GOOD -> 1.06f
        Mood.TIRED -> 1.00f
        Mood.EXCITED -> 1.09f
        Mood.PROUD -> 1.12f
        Mood.CALM -> 1.11f
        Mood.BORED -> 1.00f
        Mood.ANXIOUS -> 1.00f
        Mood.ANNOYED -> 1.00f
    }

/** 클레이는 머리 모양이 크기를 정함 */
private val ClayHair.fit: Float
    get() = when (this) {
        ClayHair.BOB -> 0.99f
        ClayHair.LONG -> 0.96f
        ClayHair.SHORT -> 1.04f
        ClayHair.DANDY -> 1.03f
        ClayHair.PART -> 1.03f
        ClayHair.BUN -> 0.97f
        ClayHair.PONYTAIL -> 0.98f
        ClayHair.CURLY -> 0.86f
        ClayHair.BUZZ -> 1.06f
    }
