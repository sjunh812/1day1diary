package org.sjhstudio.diary.core.migration

import kotlin.test.assertIs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.sjhstudio.diary.core.model.Entry

/** 다른 기기에서 이전된 일기가 합쳐 옴. 같은 옛 번호를 들고 있어도 이 기기의 일기와는 다른 일기 */
internal fun MigrationEnv.mergedFromOtherPhone(legacyId: Int, createDate: String, text: String) = Entry(
    "other-$legacyId",
    LocalDate(2020, 5, 5),
    LocalTime(8, 0),
    "<p>$text</p>",
    text,
    null,
    null,
    null,
    false,
    clock.now(),
    clock.now(),
    legacyId = legacyId,
    legacyCreateDate = createDate
)

/** 일기 두 편을 이전하다 실패하고 "새 일기부터 쓰기"를 고른 기기 */
internal suspend fun MigrationEnv.deferredWithTwoOldEntries() {
    val picture = photo("a.jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3))
    LegacyFixtures.create(
        legacy.noteDb,
        listOf(
            LegacyFixtures.Row("2024-01-01 10:00:00", contents = "첫째", picture = picture.toString()),
            LegacyFixtures.Row("2024-01-02 10:00:00", contents = "둘째")
        )
    ).close()
    assertIs<MigrationResult.Failed>(runner(events = failAtVerifying()).run())
    runner().defer()
}
