# 계약: 내보내기

```kotlin
interface ExportRepository {
    /** 고른 범위의 일기 수와 표지·쪽 머리 기간. 전체는 실제 첫·마지막 일기 날짜 */
    fun summary(range: ExportRange, today: LocalDate): Flow<ExportSummary>

    /** 파일을 만들며 편 단위 진행을 냄. 모으기를 그만두면 멈추고 만들던 파일을 지움 */
    fun export(request: ExportRequest, today: LocalDate, text: ExportText): Flow<ExportProgress>

    /** 다 만든 파일을 묻지 않고 기기에 둠(Android 다운로드, iOS 파일 앱) */
    suspend fun save(file: ExportProgress.Done, folder: String): ExportSaveResult

    /** 저장 창에서 고른 곳([target])에 복사. 끝까지 쓰지 못하면 그 파일을 지움 */
    suspend fun copy(file: ExportProgress.Done, target: SaveTarget): ExportSaveResult

    /** 앱 안 사본을 놓음. 공유하지 않았으면 바로, 공유했으면 다음 내보내기 때 지움 */
    fun close(file: ExportProgress.Done, shared: Boolean)
}

sealed interface ExportProgress {
    data class Working(val done: Int, val total: Int) : ExportProgress
    data object Finishing : ExportProgress
    data class Done(val path: String, val name: String, val format: ExportFormat, val entries: Int, val skippedPhotos: Int = 0) : ExportProgress
    data class Failed(val reason: Reason) : ExportProgress
    enum class Reason { NoEntries, NoSpace, NoRoom, Other }
}

fun interface PdfRenderer {
    fun open(path: String, style: PdfStyle): PdfWriter
}

@Composable
expect fun rememberShareFile(): (path: String, mimeType: String) -> Unit
```

- 화면 모델은 `launchSafely`로 `export`를 모으고 진행은 `conflate`로 화면이 받을 수 있는 만큼만 받는다. [취소]는 그 Job을 취소한다.
- 내보내기마다 공유 폴더(`share/export`) 안에 자기 폴더를 두고 임시 파일에 쓴 뒤 이름을 바꾼다. 취소·실패면 그 폴더를 바로 지운다. 완료 화면이 둘 떠 있어도(태블릿 두 칸) 서로의 파일을 지우지 않는다.
- 완료 화면을 닫거나 화면이 사라지면 `close(file, shared)`를 부른다. 기간 내보내기는 화면을 떠난 뒤 끝나 아직 보지 않은 결과면 두고, 토스트의 [보기]로 돌아와 본 뒤에 놓는다. 공유하지 않은 사본은 바로 지우고, 공유한 사본은 다음 내보내기 때 지운다.
- 저장 창으로 고른 곳에 복사하다 실패하면 쓰다 만 파일을 지운다. 열기 전에 실패하면 저장 창이 만든 빈 파일만 지운다(`SaveTarget.discard`). 고른 곳에 공간이 모자라면 열지 않는다(`SaveTarget.requireRoom`). 지우지 못하면 저장한 곳에 파일이 남았다고 알린다.
- `Done.entries`는 실제로 담은 편 수, `skippedPhotos`는 읽지 못해 빼고 만든 사진 수다. 완료 화면이 사진 수를 알린다.
- `ExportText`는 화면이 넘긴다. 텍스트 파일 한 편은 글 공유와 같은 글이다.
