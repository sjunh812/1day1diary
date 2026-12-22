package org.sjhstudio.diary.core.export

import org.sjhstudio.diary.core.platform.FreeSpace

/** 만든 파일을 둔 곳. 알림 문구를 가름 */
enum class ExportPlace {
    /** Android 다운로드 폴더의 앱 이름 폴더 */
    Downloads,

    /** iOS 파일 앱 > 나의 iPhone > 앱 폴더 */
    AppFolder,

    /** 저장 창에서 사용자가 고른 곳(Android 9 이하) */
    Picked
}

/** 만든 파일을 묻지 않고 사용자가 찾을 수 있는 곳에 둠 */
fun interface ExportSaver {
    /**
     * [source]를 [name]으로 복사하고 둔 곳을 돌려줌. [folder]는 다운로드 안의 폴더 이름(Android만)
     * 이 기기가 권한 없이 둘 수 없으면 null이고, 화면이 저장 창으로 고르게 함
     * 쓰지 못하면 [ExportSaveException]
     */
    suspend fun save(source: String, name: String, mimeType: String, folder: String): ExportPlace?
}

/**
 * 기기에 두지 못한 까닭
 * 쓰다 만 파일을 지우면 공간이 다시 생겨, 지우기 전에 정해 넘김
 */
class ExportSaveException(val reason: ExportProgress.Reason) : Exception("export save failed")

// 복원 준비와 같은 여유(RestoreController)
private const val ROOM_MARGIN = 10L * 1024 * 1024

/** 쓰기 실패는 남은 공간으로만 가름. 부족할 때만 원인을 알림 */
fun FreeSpace.writeFailure(): ExportProgress.Reason =
    if (bytes() < ROOM_MARGIN) ExportProgress.Reason.NoSpace else ExportProgress.Reason.Other

/** 같은 이름이 있으면 `이름 (2).확장자`처럼 번호를 붙임. 파일 앱과 같은 꼴 */
fun freeName(name: String, taken: (String) -> Boolean): String {
    if (!taken(name)) return name
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    val base = name.substring(0, dot)
    val extension = name.substring(dot)
    return generateSequence(2) { it + 1 }.map { "$base ($it)$extension" }.first { !taken(it) }
}
