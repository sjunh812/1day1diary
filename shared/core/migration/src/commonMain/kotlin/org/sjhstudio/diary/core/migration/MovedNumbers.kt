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

    /** 다 적은 뒤 [staged]와 바꿈. 적다 실패해도 앞서 적은 번호가 남음 */
    private val draft = directory / "moved-entries.new"

    /** 2.8.0까지 쓰던 파일. DB를 바꾸기 전에 적어, 들어가지 않은 번호가 섞였을 수 있음 */
    private val unsure = directory / "moved-numbers.txt"

    /** 이 버전이 적은 번호가 있는지. 없으면 [read]에서 빠지거나 섞인 번호를 일기 DB와 대조해야 함 */
    val reliable get() = fileSystem.exists(file)

    /** 번호가 빠짐없이 적힌 파일인지. 차례를 적는 버전부터는 다 적은 뒤 이름을 바꿔 도중에 잘리지 않음 */
    val complete get() = textOf(file).startsWith(TURN)

    /**
     * [turn]은 일기 DB의 지금 차례. 일기와 한 트랜잭션으로 바뀌어, [staged]에 적은 차례와 같으면 들어간 번호
     * 읽기 오류는 던짐. 빈 값으로 보면 삭제한 일기를 못 옮긴 일기로 알고 다시 넣음
     */
    fun read(turn: Int): Set<Int> {
        val source = staged.takeIf { textOf(it).startsWith("$TURN$turn\n") } ?: listOf(file, unsure).firstOrNull(fileSystem::exists)
        val numbers = source?.let(::textOf).orEmpty().substringAfter('\n')
        if (numbers.isEmpty()) return emptySet()
        return numbers.split(',').mapTo(HashSet()) { it.toIntOrNull() ?: throw IOException("이전 번호 손상") }
    }

    private fun textOf(source: Path): String = if (fileSystem.exists(source)) fileSystem.read(source) { readUtf8() } else ""

    /** 이미 일기 DB에 들어간 번호 전체를 적음. [turn]은 일기 DB의 지금 차례. 적지 못하면 던짐 */
    fun record(numbers: Set<Int>, turn: Int) {
        stage(numbers, turn)
        fileSystem.atomicMove(staged, file)
    }

    /**
     * 일기 DB에 넣기 전에 넣을 번호까지 전체를 적어 둠. 넣은 뒤 [settle]해야 옮긴 번호가 됨
     * 적지 못하면 던짐. 번호 없이 넣으면 다음에 고친 일기를 한 번 더 넣고 삭제한 일기를 되살림
     * [turn]은 이번에 넣고 나면 일기 DB가 갖게 될 차례. 도중에 꺼지면 실제로 들어갔는지 [read]가 이 값으로 가림
     * 새 DB를 만들어 바꿀 때는 null. 바꾸지 못하고 새로 연 빈 DB도 차례가 0이라 가릴 수 없음
     */
    fun stage(numbers: Set<Int>, turn: Int?) {
        fileSystem.createDirectories(directory)
        try {
            fileSystem.write(draft) { writeUtf8("$TURN${turn ?: ""}\n${numbers.joinToString(",")}") }
            fileSystem.atomicMove(draft, staged)
        } finally {
            quietly { fileSystem.delete(draft, mustExist = false) }
        }
    }

    /** 이름만 바꾸므로 저장 공간이 없어도 됨. 바꾸지 못해도 [read]가 차례로 알아봄 */
    fun settle() {
        quietly { fileSystem.atomicMove(staged, file) }
    }

    /** 들어갔는지 모르는 번호. 차례를 적지 않던 2.8.1이 넣다 꺼지면 남으며, 쓰다 만 파일일 수도 있어 일기 DB와 대조해야 함 */
    fun unsettled(): Set<Int> {
        val saved = textOf(staged)
        // 차례가 적혀 있으면 [read]가 가림
        return if (saved.startsWith(TURN)) emptySet() else saved.split(',').mapNotNullTo(HashSet()) { it.toIntOrNull() }
    }

    /** 확실하지 않은 번호를 믿으면 옮기지 못한 일기가 빠짐 */
    fun forgetUnsure() = fileSystem.delete(unsure, mustExist = false)

    /** 빈 DB에 처음부터 옮기기 전에. 앞선 시도의 번호가 남으면 이번에 못 옮긴 일기를 옮긴 일기로 봄 */
    fun forget() {
        fileSystem.delete(file, mustExist = false)
        forgetUnsure()
    }

    private companion object {
        /** 파일 첫 줄. 2.8.1까지는 번호 한 줄뿐 */
        const val TURN = "turn="
    }
}
