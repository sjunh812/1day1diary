package org.sjhstudio.diary.core.migration

import okio.FileSystem
import okio.IOException
import okio.Path
import org.sjhstudio.diary.core.model.quietly

/**
 * 일기 DB에 들어간 옛 일기 번호
 * 다시 읽을 때 표에 없는 일기가 못 옮긴 일기인지, 옮긴 뒤 삭제한 일기인지 구분
 * 파일이 없으면 빈 값이고, 숫자가 아닌 조각은 건너뜀
 */
internal class MovedNumbers(private val fileSystem: FileSystem, private val directory: Path) {
    private val file = directory / "moved-entries.txt"
    private val staged = directory / "moved-entries.tmp"

    /** 2.8.0까지 쓰던 파일. DB를 바꾸기 전에 적어, 들어가지 않은 번호가 섞였을 수 있음 */
    private val unsure = directory / "moved-numbers.txt"

    /** 적어 둔 번호가 있는지. 2.8.0까지는 공간이 차면 적지 못한 채 이전을 끝냄 */
    val recorded get() = fileSystem.exists(file) || fileSystem.exists(unsure)

    /** 읽기 오류는 던짐. 빈 값으로 보면 삭제한 일기를 못 옮긴 일기로 알고 다시 넣음 */
    fun read(): Set<Int> {
        val source = listOf(file, unsure).firstOrNull(fileSystem::exists) ?: return emptySet()
        return fileSystem.read(source) { readUtf8() }.split(',').mapNotNullTo(HashSet()) { it.toIntOrNull() }
    }

    /** 이미 일기 DB에 있는 번호를 더함. 있던 값을 읽지 못하면 덮지 않고 둠 */
    fun add(numbers: Collection<Int>) {
        quietly {
            stage(numbers)
            settle()
        }
    }

    /**
     * 일기 DB에 넣기 전에, 지운 일기 번호가 빠지지 않게 있던 값과 함께 적어 둠. 넣은 뒤 [settle]해야 옮긴 번호가 됨
     * 적지 못하면 던짐. 번호 없이 넣으면 다음에 고친 일기를 한 번 더 넣고 삭제한 일기를 되살림
     */
    fun stage(numbers: Collection<Int>) = write(read() + numbers)

    /** 이름만 바꾸므로 저장 공간이 없어도 됨 */
    fun settle() {
        quietly { fileSystem.atomicMove(staged, file) }
    }

    /** 적지 못한 번호를 일기 DB에서 되찾은 [numbers]로 적음. 적지 못하면 던짐 */
    fun recover(numbers: Collection<Int>) {
        write(numbers)
        fileSystem.atomicMove(staged, file)
    }

    /** 끝나지 않은 이전을 이어 하기 전에. 확실하지 않은 번호를 믿으면 옮기지 못한 일기가 빠짐 */
    fun forgetUnsure() = fileSystem.delete(unsure, mustExist = false)

    /** 빈 DB에 처음부터 옮기기 전에. 앞선 시도의 번호가 남으면 이번에 못 옮긴 일기를 옮긴 일기로 봄 */
    fun forget() {
        fileSystem.delete(file, mustExist = false)
        forgetUnsure()
    }

    /** 쓰다 만 파일은 숫자가 잘려 있을 수 있어 지움 */
    private fun write(numbers: Collection<Int>) {
        fileSystem.createDirectories(directory)
        try {
            fileSystem.write(staged) { writeUtf8(numbers.joinToString(",")) }
        } catch (error: IOException) {
            quietly { fileSystem.delete(staged, mustExist = false) }
            throw error
        }
    }
}
