package org.sjhstudio.diary.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.sjhstudio.diary.core.model.EntryRow
import org.sjhstudio.diary.core.ui.resources.Res
import org.sjhstudio.diary.core.ui.resources.entry_favorite
import org.sjhstudio.diary.core.ui.resources.entry_kept_both
import org.sjhstudio.diary.core.ui.resources.entry_photos

/**
 * 목록의 일기 하나를 화면 읽기에 한 글로 알림. 피드, 카드, 격자, 휴지통이 같이 씀
 * iOS는 누르는 줄에서 다섯 조각까지만 읽어 글을 나눠 두면 뒤에 오는 본문이 빠짐
 * [note]는 휴지통의 남은 날처럼 그 목록에만 있는 말
 */
@Composable
fun Modifier.entryReadout(
    row: EntryRow,
    dates: DiaryDateFormat,
    day: String = dates.dayWithWeekday(row.date),
    note: String? = null
): Modifier {
    val readout = listOfNotNull(
        day,
        row.mood?.let { moodName(it) },
        dates.time(row.time),
        row.weather?.let { weatherName(it) },
        row.placeName,
        if (row.keptBoth) stringResource(Res.string.entry_kept_both) else null,
        if (row.isFavorite) stringResource(Res.string.entry_favorite) else null,
        row.photos.size.takeIf { it > 0 }?.let { photoCount(it) },
        row.preview.ifBlank { null },
        note
    ).joinToString(", ")
    return clearAndSetSemantics { text = AnnotatedString(readout) }
}

/** "사진 2장" */
@Composable
fun photoCount(count: Int): String = pluralStringResource(Res.plurals.entry_photos, count, count.grouped())
