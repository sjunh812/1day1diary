# 데이터 모델: 일기 PDF·글 내보내기

저장 형식은 바꾸지 않는다. 아래는 메모리 안에서만 쓰는 값이다.

| 이름 | 자리 | 내용 |
| --- | --- | --- |
| `ExportRange` | `shared/core/export` | `ThisMonth`, `LastMonth`, `ThisYear`, `Custom(from, to)`, `Single(entryId)`. `dates(today, timeZone)`로 `LocalDate` 둘을 냄 |
| `ExportFormat` | 같은 곳 | `Pdf(style)`, `Text` |
| `PdfStyle` | 같은 곳 | `Basic`(무료), `Decorated`(Plus, 2차) |
| `ExportDocument` | 같은 곳 | 쪽 크기, 여백, 글꼴 경로, `blocks: Sequence<ExportBlock>` |
| `ExportBlock` | 같은 곳 | `EntryHeading(date, time, mood, weather, place)`, `Body(RichText)`, `Photos(paths)`, `Divider` |
| `ExportProgress` | 같은 곳 | `Counting`, `Writing(done, total)`, `Done(path, fileName, mime)`, `Failed(reason)` — `NoSpace`, `Other` |
| `ExportUiState` | `shared/feature/export` | 고른 기간, 편수(null이면 세는 중), 모양, 진행, Plus 여부 |

상태 바뀜: `Idle` → [만들기] → `Writing(0/n)` → `Done` → 공유 창 → `Idle`. `Writing` 중 [취소]·뒤로 → 임시 파일 지움 → `Idle`. 실패 → `Failed` → 알림 → `Idle`.
