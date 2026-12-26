# 데이터 모델: 일기 PDF·글 내보내기

저장 형식은 바꾸지 않는다. 아래는 메모리 안에서만 쓰는 값이다.

| 이름 | 자리 | 내용 |
| --- | --- | --- |
| `ExportRange` | `shared/core/export` | `ThisMonth`, `LastMonth`, `ThisYear`, `All`, `Custom(from, to)`, `Single(entryId, date)`. `period(today)`로 `ExportPeriod(from, to)`를 냄. `All`은 저장 형식이 받는 가장 이른 날부터 가장 늦은 날까지 |
| `ExportFormat` | 같은 곳 | `PDF`, `TEXT`(확장자·MIME을 가짐) |
| `ExportRequest` | 같은 곳 | `range`, `format`, `page`(A4·Letter), `decoration`(null이면 기본 PDF) |
| `PdfDecoration` | 같은 곳 | 꾸민 PDF 재료(Plus): 표지 제목, 테마 색, 표지·기분 얼굴 그림, 고른 글꼴 |
| `ExportSummary` | 같은 곳 | `count`, `period`. `All`의 기간은 실제 첫·마지막 일기 날짜 |
| `ExportEntry` | 같은 곳 | 쪽에 그릴 한 편: 날짜 줄, 시각·기분·날씨·장소 줄, 본문(`RichText`), 줄인 사진, 기분 얼굴(꾸민 PDF만) |
| `PdfStyle` | 같은 곳 | 쪽 크기, 글꼴·아이콘 파일, 쪽 꼬리, `decorated`(null이면 기본 PDF) |
| `ExportProgress` | 같은 곳 | `Working(done, total)`, `Finishing`(파일을 닫는 중), `Done(path, name, format, entries, skippedPhotos)`, `Failed(reason)` — `NoEntries`, `NoSpace`(이 기기), `NoRoom`(고른 곳), `Other` |
| `ExportSaveResult` | 같은 곳 | `Saved(place)`, `NeedsPicker`(Android 9 이하), `Failed(reason)` |
| `ExportChoice` | `shared/feature/export` | 고른 형식, 기간, 책처럼 꾸미기, 표지 |
| `ExportStage` | 같은 곳 | `Choosing`, `Working(done, total, finishing)`, `Done(file, saved, shared)` |

상태 바뀜: `Choosing` → [N편 내보내기] → (0.5초 넘으면) `Working(0/n)` → `Working(finishing)` → `Done`. 0.5초 안에 끝나면 진행 화면 없이 `Done`, 진행 화면이 떴으면 0.5초는 보인다. `Done`에서 [기기에 저장]·[공유하기]를 고른다. 완료 화면을 닫거나 화면이 사라지면 공유하지 않은 앱 안 사본은 바로 지우고(기간 내보내기에서 아직 보지 않은 결과는 볼 때까지 둔다), 공유한 사본은 받는 앱이 아직 읽을 수 있어 다음 내보내기 때 지운다. `Working` 중 [취소]·뒤로 → 만들던 폴더 지움 → `Choosing`. 실패 → 알림 → `Choosing`.
