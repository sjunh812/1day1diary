package org.sjhstudio.diary.feature.write.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.data.autofill.AutoFillFailure
import org.sjhstudio.diary.core.designsystem.theme.DiarySpacing
import org.sjhstudio.diary.core.designsystem.theme.DiaryTheme
import org.sjhstudio.diary.core.model.DraftKey
import org.sjhstudio.diary.core.model.Mood
import org.sjhstudio.diary.core.model.Weather
import org.sjhstudio.diary.core.platform.PlaceLookup
import org.sjhstudio.diary.feature.write.AutoSlot
import org.sjhstudio.diary.feature.write.AutoTip
import org.sjhstudio.diary.feature.write.AutoTipRow
import org.sjhstudio.diary.feature.write.LocationFix
import org.sjhstudio.diary.feature.write.MoodGrid
import org.sjhstudio.diary.feature.write.PlaceLocating
import org.sjhstudio.diary.feature.write.PlaceSheet
import org.sjhstudio.diary.feature.write.ResumeOffer
import org.sjhstudio.diary.feature.write.ResumeSheet
import org.sjhstudio.diary.feature.write.WeatherAutoLine
import org.sjhstudio.diary.feature.write.WeatherGrid
import org.sjhstudio.diary.feature.write.WeatherSheet
import org.sjhstudio.diary.feature.write.WriteFailure

@Composable
private fun Grids(dark: Boolean) = DiaryTheme(darkTheme = dark) {
    Column(
        Modifier.background(DiaryTheme.colors.surface).padding(DiarySpacing.x6),
        verticalArrangement = Arrangement.spacedBy(DiarySpacing.x5)
    ) {
        MoodGrid(Mood.GOOD, onSelect = {})
        WeatherGrid(Weather.SUNNY, onSelect = {})
    }
}

@Preview(name = "기분·날씨 칸 · 라이트", locale = "ko", widthDp = 370)
@Composable
private fun GridsLight() = Grids(dark = false)

@Preview(name = "기분·날씨 칸 · 다크", locale = "ko", widthDp = 370)
@Composable
private fun GridsDark() = Grids(dark = true)

// 권한을 다시 물을 수 있으면 [허용하기], 아니면 [설정 열기]
private fun location(canAsk: Boolean) = LocationFix(canAsk, allow = {}, openSettings = {})

@Composable
private fun Place(locating: PlaceLocating, dark: Boolean = false, auto: AutoSlot = AutoSlot.Idle, canAsk: Boolean = false) =
    DiaryTheme(darkTheme = dark) {
        PlaceSheet(
            "",
            listOf("망원동", "연남동"),
            locating,
            found = emptyFlow(),
            auto = auto,
            autoName = "",
            onType = {},
            onLocate = {},
            location = location(canAsk),
            onDone = {},
            onDismiss = {}
        )
    }

@Preview(name = "장소 시트 · 라이트", locale = "ko")
@Composable
private fun PlaceLight() = Place(PlaceLocating.Idle)

@Preview(name = "장소 시트 · 다크", locale = "ko")
@Composable
private fun PlaceDark() = Place(PlaceLocating.Idle, dark = true)

@Preview(name = "장소 시트 · 찾는 중", locale = "ko")
@Composable
private fun PlaceFinding() = Place(PlaceLocating.Finding)

@Preview(name = "장소 시트 · 권한 없음", locale = "ko")
@Composable
private fun PlaceDenied() = Place(PlaceLocating.Done(PlaceLookup.Denied))

@Preview(name = "장소 시트 · 위치 꺼짐", locale = "ko")
@Composable
private fun PlaceOff() = Place(PlaceLocating.Done(PlaceLookup.LocationOff))

@Preview(name = "장소 시트 · 찾지 못함", locale = "ko")
@Composable
private fun PlaceNotFound() = Place(PlaceLocating.Done(PlaceLookup.NotFound))

@Preview(name = "장소 시트 · 자동 입력 찾는 중", locale = "ko")
@Composable
private fun PlaceAutoFinding() = Place(PlaceLocating.Idle, auto = AutoSlot.Finding)

@Preview(name = "장소 시트 · 자동 입력 찾는 중 · 다크", locale = "ko")
@Composable
private fun PlaceAutoFindingDark() = Place(PlaceLocating.Idle, dark = true, auto = AutoSlot.Finding)

@Preview(name = "장소 시트 · 자동 입력 위치를 못 찾음", locale = "ko")
@Composable
private fun PlaceAutoNotFound() = Place(PlaceLocating.Idle, auto = AutoSlot.Failed(AutoFillFailure.NOT_FOUND))

@Preview(name = "장소 시트 · 자동 입력 권한 필요", locale = "ko")
@Composable
private fun PlaceAutoPermissionNeeded() = Place(PlaceLocating.Idle, auto = AutoSlot.Failed(AutoFillFailure.PERMISSION), canAsk = true)

@Preview(name = "장소 시트 · 자동 입력 권한 필요 · 다크", locale = "ko")
@Composable
private fun PlaceAutoPermissionNeededDark() =
    Place(PlaceLocating.Idle, dark = true, auto = AutoSlot.Failed(AutoFillFailure.PERMISSION), canAsk = true)

@Preview(name = "장소 시트 · 자동 입력 권한 꺼짐", locale = "ko")
@Composable
private fun PlaceAutoPermissionOff() = Place(PlaceLocating.Idle, auto = AutoSlot.Failed(AutoFillFailure.PERMISSION))

@Composable
private fun WeatherAuto(slot: AutoSlot, weather: Weather?, auto: Boolean, dark: Boolean = false, canAsk: Boolean = false) =
    DiaryTheme(darkTheme = dark) {
        WeatherSheet(
            weather = weather,
            autoLine = { WeatherAutoLine(slot, auto, onRetry = {}, location = location(canAsk)) },
            onWeather = {},
            onClear = {},
            onDismiss = {}
        )
    }

@Preview(name = "날씨 시트 · 가져오는 중", locale = "ko")
@Composable
private fun WeatherFetching() = WeatherAuto(AutoSlot.Finding, null, auto = false)

@Preview(name = "날씨 시트 · 자동으로 넣은 값", locale = "ko")
@Composable
private fun WeatherFilled() = WeatherAuto(AutoSlot.Idle, Weather.SUNNY, auto = true)

@Preview(name = "날씨 시트 · 자동으로 넣은 값 · 다크", locale = "ko")
@Composable
private fun WeatherFilledDark() = WeatherAuto(AutoSlot.Idle, Weather.SUNNY, auto = true, dark = true)

@Preview(name = "날씨 시트 · 인터넷 없음", locale = "ko")
@Composable
private fun WeatherOffline() = WeatherAuto(AutoSlot.Failed(AutoFillFailure.OFFLINE), null, auto = false)

@Preview(name = "날씨 시트 · 권한 꺼짐", locale = "ko")
@Composable
private fun WeatherPermissionOff() = WeatherAuto(AutoSlot.Failed(AutoFillFailure.PERMISSION), null, auto = false)

@Preview(name = "날씨 시트 · 권한 필요", locale = "ko")
@Composable
private fun WeatherPermissionNeeded() = WeatherAuto(AutoSlot.Failed(AutoFillFailure.PERMISSION), null, auto = false, canAsk = true)

@Preview(name = "날씨 시트 · 권한 필요 · 다크", locale = "ko")
@Composable
private fun WeatherPermissionNeededDark() =
    WeatherAuto(AutoSlot.Failed(AutoFillFailure.PERMISSION), null, auto = false, dark = true, canAsk = true)

@Composable
private fun PermissionTip(canAsk: Boolean, dark: Boolean = false) = DiaryTheme(darkTheme = dark) {
    AutoTipRow(AutoTip.PERMISSION_OFF, location(canAsk), onTurnOn = {}, onClose = {})
}

@Preview(name = "권한 팁 · 필요", locale = "ko")
@Composable
private fun PermissionTipNeeded() = PermissionTip(canAsk = true)

@Preview(name = "권한 팁 · 필요 · 다크", locale = "ko")
@Composable
private fun PermissionTipNeededDark() = PermissionTip(canAsk = true, dark = true)

@Preview(name = "권한 팁 · 꺼짐", locale = "ko")
@Composable
private fun PermissionTipOff() = PermissionTip(canAsk = false)

@Composable
private fun ResumeSample(dark: Boolean, failed: WriteFailure? = null) {
    val offer = ResumeOffer(DraftKey.New(), LocalDate(2026, 11, 3), LocalTime(21, 30), "퇴근길에 한강까지 걸었다.", failed = failed)
    DiaryTheme(darkTheme = dark) { ResumeSheet(offer, onContinue = {}, onFresh = {}, onDiscard = {}, onDismiss = {}) }
}

@Preview(name = "쓰던 일기 시트 · 라이트", locale = "ko")
@Composable
private fun ResumeSheetPreview() = ResumeSample(dark = false)

@Preview(name = "쓰던 일기 시트 · 글 없이 사진과 기분만", locale = "ko")
@Composable
private fun ResumeSheetNoTextPreview() {
    val offer = ResumeOffer(DraftKey.New(), LocalDate(2026, 11, 3), LocalTime(21, 30), "", Mood.GOOD, photos = 2)
    DiaryTheme(darkTheme = false) { ResumeSheet(offer, onContinue = {}, onFresh = {}, onDiscard = {}, onDismiss = {}) }
}

@Preview(name = "쓰던 일기 시트 · 불러오지 못함", locale = "ko")
@Composable
private fun ResumeSheetFailedPreview() = ResumeSample(dark = false, failed = WriteFailure.CONTINUE)

@Preview(name = "쓰던 일기 시트 · 불러오지 못함 · 다크", locale = "ko")
@Composable
private fun ResumeSheetFailedDarkPreview() = ResumeSample(dark = true, failed = WriteFailure.CONTINUE)
