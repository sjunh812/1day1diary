package org.sjhstudio.diary.core.export

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * 내보내기마다 공유 폴더 안에 따로 두는 폴더
 * 완료 화면이 쥔 폴더는 남기고, 그 밖의 지난 폴더는 새 내보내기를 시작할 때 지움
 */
internal class ExportFolders(shareDirectory: String, private val fileSystem: FileSystem) {
    private val root = shareDirectory.toPath() / FOLDER
    private val held = MutableStateFlow(emptySet<Path>())

    /** 새 내보내기 폴더. 아무도 쥐지 않은 지난 폴더는 받는 앱이 이미 읽었을 때라 이번에 지움 */
    fun open(): Path {
        val work = scratch()
        fileSystem.list(root).filterNot(held.value::contains).forEach(fileSystem::deleteRecursively)
        return work
    }

    /** 잠깐 쓸 새 폴더. 공유한 사본은 다음 내보내기까지 두어야 해 지난 폴더를 지우지 않음 */
    @OptIn(ExperimentalUuidApi::class)
    fun scratch(): Path {
        val work = root / Uuid.random().toString()
        held.update { it + work }
        fileSystem.createDirectories(work)
        return work
    }

    /** 바로 지움 */
    fun delete(work: Path) {
        held.update { it - work }
        fileSystem.deleteRecursively(work)
    }

    /** 더 쥐지 않음. 다음 내보내기 때 지움 */
    fun release(work: Path) = held.update { it - work }

    /** 만든 파일이 든 폴더 */
    fun of(file: ExportProgress.Done): Path = file.path.toPath().parent ?: root

    private companion object {
        const val FOLDER = "export"
    }
}
