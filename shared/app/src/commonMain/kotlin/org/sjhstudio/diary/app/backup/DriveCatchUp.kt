package org.sjhstudio.diary.app.backup

import org.sjhstudio.diary.core.data.BackupRepository
import org.sjhstudio.diary.core.data.RestoreRepository
import org.sjhstudio.diary.core.model.quietly

/**
 * 앱으로 돌아올 때 드라이브와 남은 일을 차례로 이음
 * 사진 받기와 백업은 잠금 하나를 나눠 써서, 함께 부르면 진 쪽은 다음에 돌아올 때까지 밀림
 */
internal suspend fun catchUpWithDrive(restore: RestoreRepository, backup: BackupRepository) {
    quietly { restore.resumePhotos() }
    backup.backUpIfDue()
}
