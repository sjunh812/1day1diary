# 계약: 내보내기

```kotlin
interface ExportRepository {
    /** 휴지통 뺀 편수 */
    fun count(range: ExportRange): Flow<Int>

    /** 만들고 진행을 냄. 수집을 멈추면 취소되고 임시 파일을 지움 */
    fun export(range: ExportRange, format: ExportFormat, text: (Entry) -> String): Flow<ExportProgress>
}

expect class PdfRenderer {
    /** 블록을 쪽으로 나눠 [path]에 씀. 블록마다 취소를 봄 */
    suspend fun render(document: ExportDocument, path: String, onEntry: (Int) -> Unit)
}

@Composable
expect fun rememberShareFile(): suspend (path: String, fileName: String, mime: String) -> Boolean
```

- 화면 모델은 `launchWrite`로 `export`를 모은다. 취소는 그 Job을 취소한다.
- `rememberShareImage`는 PNG를 파일로 쓴 뒤 `rememberShareFile`을 부른다.
- `text`는 화면이 `rememberEntryShareText()`로 넘김. 글 파일과 PDF 머리 줄이 같은 문구를 씀.
