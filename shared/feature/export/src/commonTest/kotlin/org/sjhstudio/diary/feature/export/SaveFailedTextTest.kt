package org.sjhstudio.diary.feature.export

import kotlin.test.Test
import kotlin.test.assertEquals
import org.sjhstudio.diary.core.export.ExportProgress
import org.sjhstudio.diary.feature.export.resources.Res
import org.sjhstudio.diary.feature.export.resources.export_no_space
import org.sjhstudio.diary.feature.export.resources.export_save_failed
import org.sjhstudio.diary.feature.export.resources.export_save_failed_left
import org.sjhstudio.diary.feature.export.resources.export_save_no_room

class SaveFailedTextTest {
    /** 까닭을 알아도 남은 파일을 지우라는 말이 먼저 */
    @Test
    fun a_file_left_behind_comes_first() {
        val (space, other) = ExportProgress.Reason.NoSpace to ExportProgress.Reason.Other

        assertEquals(Res.string.export_save_failed_left, saveFailedText(ExportNews.SaveFailed(space, left = true)))
        assertEquals(Res.string.export_no_space, saveFailedText(ExportNews.SaveFailed(space)))
        assertEquals(Res.string.export_save_no_room, saveFailedText(ExportNews.SaveFailed(ExportProgress.Reason.NoRoom)))
        assertEquals(Res.string.export_save_failed, saveFailedText(ExportNews.SaveFailed(other)))
    }
}
