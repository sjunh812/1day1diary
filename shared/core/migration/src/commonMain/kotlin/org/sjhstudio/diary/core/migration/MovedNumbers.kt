package org.sjhstudio.diary.core.migration

import okio.FileSystem
import okio.Path
import org.sjhstudio.diary.core.model.quietly

/**
 * 옛 일기 번호를 옮겼는지에 따라 나눔
 * [confirmed]는 일기 DB에 들어간 것을 확인한 번호
 * [doubtful]은 확인하지 못한 번호. 지운 일기인지 못 옮긴 일기인지 모르거나, 온전하지 않은 사본에서 읽음. 다시 옮기지 않지만 옮겼다고 하지도 않음
 * [again]은 [doubtful] 가운데 글이 달라 이번에 원본을 한 편 더 넣을 번호. 넣기 전까지는 확인하지 못한 번호로 적음
 */
internal data class MovedList(val confirmed: Set<Int>, val doubtful: Set<Int> = emptySet(), val again: Set<Int> = emptySet()) {
    /** 이번에 다시 옮기지 않을 번호 */
    val settled: Set<Int> = confirmed + (doubtful - again)

    /** [whole]이 아닌 사본의 일기는 마지막 글이 아닐 수 있어, 온전한 사본을 얻으면 다시 대조 */
    fun with(arrived: Set<Int>, whole: Boolean) = if (whole) {
        MovedList(confirmed + arrived, doubtful - arrived, again - arrived)
    } else {
        copy(doubtful = doubtful + (arrived - confirmed), again = again - arrived)
    }
}

/**
 * 파일에 적힌 그대로의 번호
 * [complete]는 일기를 넣은 뒤 번호 전체를 적은 파일인지. 2.8.0까지의 파일이거나 파일이 없거나 깨졌으면 false
 * [checked]는 확인하지 못한 번호를 [doubtful]로 가려 적은 파일인지
 */
internal class RecordedNumbers(val numbers: Set<Int>, val doubtful: Set<Int>, val complete: Boolean, val checked: Boolean)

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

    /** 일기를 넣은 뒤에 적은 번호가 있는지 */
    val reliable get() = fileSystem.exists(file)

    /**
     * [turn]은 일기 DB의 지금 차례. 일기와 한 트랜잭션으로 바뀌어, [staged]에 적은 차례와 같으면 들어간 번호
     * 읽기 오류는 던짐. 빈 값으로 보면 삭제한 일기를 못 옮긴 일기로 알고 다시 넣음
     */
    fun read(turn: Int): RecordedNumbers {
        val source = staged.takeIf { textOf(it).startsWith("$TURN$turn\n") } ?: listOf(file, unsure).firstOrNull(fileSystem::exists)
        val text = source?.let(::textOf).orEmpty()
        // 2.8.1까지는 번호 한 줄뿐. 첫 줄이 깨져도 줄 수로 구분해 아래 줄의 번호를 지킴
        val lines = text.lines().let { if (it.size > 1) it.drop(1) else it }
        val numbers = numbersIn(lines.firstOrNull())
        // 끝까지 적은 파일만. 내부 시험 버전은 차례만 적고 확인하지 못한 번호를 가리지 않음
        val doubtful = lines.takeIf { it.size == 3 && it.last().isEmpty() }?.let { numbersIn(it[1]) }
        return RecordedNumbers(
            numbers = numbers.orEmpty(),
            doubtful = doubtful.orEmpty(),
            complete = source != null && source != unsure && numbers != null,
            checked = numbers != null && doubtful != null
        )
    }

    /** 깨졌으면 null. 다시 읽어도 같아 번호를 잃은 것으로 봄 */
    private fun numbersIn(line: String?): Set<Int>? {
        val numbers = line.orEmpty().split(',').filter(String::isNotEmpty).map { it.toIntOrNull() }
        return if (null in numbers) null else numbers.filterNotNull().toSet()
    }

    private fun textOf(source: Path): String = if (fileSystem.exists(source)) fileSystem.read(source) { readUtf8() } else ""

    /** 이미 일기 DB에 들어간 번호 전체를 적음. [turn]은 일기 DB의 지금 차례. 적지 못하면 던짐 */
    fun record(moved: MovedList, turn: Int) {
        stage(moved, turn)
        fileSystem.atomicMove(staged, file)
    }

    /**
     * 일기 DB에 넣기 전에 넣을 번호까지 전체를 적어 둠. 넣은 뒤 [settle]해야 옮긴 번호가 됨
     * 적지 못하면 던짐. 번호 없이 넣으면 다음에 고친 일기를 한 번 더 넣고 삭제한 일기를 되살림
     * [turn]은 이번에 넣고 나면 일기 DB가 갖게 될 차례. 도중에 꺼지면 실제로 들어갔는지 [read]가 이 값으로 가림
     * 새 DB를 만들어 바꿀 때는 null. 바꾸지 못하고 새로 연 빈 DB도 차례가 0이라 가릴 수 없음
     */
    fun stage(moved: MovedList, turn: Int?) {
        fileSystem.createDirectories(directory)
        try {
            val lines = listOf("$TURN${turn ?: ""}", moved.confirmed.joinToString(","), moved.doubtful.joinToString(","), "")
            fileSystem.write(draft) { writeUtf8(lines.joinToString("\n")) }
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
        /** 파일 첫 줄. 둘째 줄은 확인한 번호, 셋째 줄은 확인하지 못한 번호이고 줄바꿈으로 끝남. 2.8.1까지는 번호 한 줄뿐 */
        const val TURN = "turn="
    }
}
