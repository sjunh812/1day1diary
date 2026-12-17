package org.sjhstudio.diary.feature.backup

import org.jetbrains.compose.resources.getString
import org.sjhstudio.diary.feature.backup.resources.Res
import org.sjhstudio.diary.feature.backup.resources.backup_readme_body
import org.sjhstudio.diary.feature.backup.resources.file_readme_body

/** 드라이브 폴더에 함께 올리는 안내 글 */
suspend fun backupReadme(): String = getString(Res.string.backup_readme_body)

/** 파일 백업 zip에 넣는 안내 글. 압축을 푼 사람이 읽음 */
suspend fun fileBackupReadme(): String = getString(Res.string.file_readme_body)
