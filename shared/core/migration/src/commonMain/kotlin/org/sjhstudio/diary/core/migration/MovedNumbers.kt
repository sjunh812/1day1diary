package org.sjhstudio.diary.core.migration

import okio.FileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.model.quietly

/**
 * 일기 DB에 들어간 옛 일기 번호
 * 다시 읽을 때 표에 없는 일기가 못 옮긴 일기인지, 옮긴 뒤 삭제한 일기인지 구분
 * 번호가 잘린 파일은 삭제한 일기를 구분할 수 없어 사용하지 않음
 */
internal class MovedNumbers(private val fileSystem: FileSystem, private val directory: Path) {
    private val file = directory / "moved-entries.txt"
    private val staged = directory / "moved-entries.tmp"

    /** 2.8.0까지 쓰던 파일. DB를 바꾸기 전에 적어, 들어가지 않은 번호가 섞였을 수 있음 */
    private val unsure = directory / "moved-numbers.txt"

    /** 이 버전이 적은 번호가 있는지. 없으면 [read]에서 빠지거나 섞인 번호를 일기 DB와 대조해야 함 */
    val reliable get() = fileSystem.exists(file)

    /** 읽기 오류는 던짐. 빈 값으로 보면 삭제한 일기를 못 옮긴 일기로 알고 다시 넣음 */
    fun read(): Set<Int> {
        val source = listOf(file, unsure).firstOrNull(fileSystem::exists)
        val saved = source?.let { fileSystem.read(it) { readUtf8() } }
        if (saved.isNullOrEmpty()) return emptySet()
        return saved.split(',').mapTo(HashSet()) { it.toIntOrNull() ?: throw IOException("이전 번호 손상") }
    }

    /** 이미 일기 DB에 들어간 번호 전체를 적음. 적지 못하면 던짐 */
    fun record(numbers: Set<Int>) {
        stage(numbers)
        fileSystem.atomicMove(staged, file)
    }

    /**
     * 일기 DB에 넣기 전에 넣을 번호까지 전체를 적어 둠. 넣은 뒤 [settle]해야 옮긴 번호가 됨
     * 적지 못하면 던짐. 번호 없이 넣으면 다음에 고친 일기를 한 번 더 넣고 삭제한 일기를 되살림
     * 쓰다 만 파일은 숫자가 잘려 있을 수 있어 지움
     */
    fun stage(numbers: Set<Int>) {
        fileSystem.createDirectories(directory)
        try {
            fileSystem.write(staged) { writeUtf8(numbers.joinToString(",")) }
        } catch (error: IOException) {
            quietly { fileSystem.delete(staged, mustExist = false) }
            throw error
        }
    }

    /** 이름만 바꾸므로 저장 공간이 없어도 됨 */
    fun settle() {
        quietly { fileSystem.atomicMove(staged, file) }
    }

    /** 확실하지 않은 번호를 믿으면 옮기지 못한 일기가 빠짐 */
    fun forgetUnsure() = fileSystem.delete(unsure, mustExist = false)

    /** 빈 DB에 처음부터 옮기기 전에. 앞선 시도의 번호가 남으면 이번에 못 옮긴 일기를 옮긴 일기로 봄 */
    fun forget() {
        fileSystem.delete(file, mustExist = false)
        forgetUnsure()
    }
}
