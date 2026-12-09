# 계획: 일기 PDF·글 내보내기

**스펙**: [spec.md](spec.md) · **브랜치**: `feat/diary-export` · **작성**: 2026-12-08

## 요약

기간이나 한 편을 골라 기기 안에서 PDF·텍스트 파일을 만들고, 완료 화면에서 기기에 저장하거나 공유한다. 일기를 공통 "쪽 문서" 모델로 바꾼 뒤, Android는 `PdfDocument`, iOS는 `CGPDFContext`와 Core Text로 그린다. 저장 형식은 바꾸지 않는다. 기본 PDF·글은 무료, 꾸민 PDF는 Plus다.

## 기술 맥락

CLAUDE.md 아키텍처 그대로(Compose Multiplatform, Room 3, Koin, Navigation 3). 새 라이브러리는 없다. Android PDF 묶음은 직접 이어 붙인다(research R1). 그리는 법은 [research.md](research.md) R1.

- 읽기: `EntryDao`에 기간 질의 세 개(편수 `countBetween`, 전체의 첫·마지막 날짜 `spanBetween`, 마지막으로 읽은 일기 다음부터 200편씩 읽는 `entriesAfter`)를 더한다. 1만 편도 한 번에 메모리에 올리지 않는다.
- 만들기: 화면 스레드 밖(IO)에서 한 편씩 그리고 `ensureActive()`로 취소를 본다. 임시 파일에 쓰고 다 쓰면 이름을 바꾼다. 취소·실패면 지운다.
- 나가기: 완료 화면의 [기기에 저장](Android 다운로드, iOS 파일 앱, Android 9 이하는 저장 창)과 [공유하기]. 공유는 `rememberShareImage`를 파일 공유 `rememberShareFile`로 넓혀 PNG·PDF·TXT를 함께 쓴다.

## 코드 자리

| 자리 | 무엇 |
| --- | --- |
| `shared/core/database/.../EntryDao.kt` | `countBetween(from, to)`, `spanBetween(from, to)`, `entriesAfter(from, to, afterDate, afterTime, afterCreatedAt, afterId, limit)`(휴지통 뺌, 날짜·시각 순, 마지막 일기 다음부터) |
| 새 `shared/core/export/` | 공통: `ExportDocument`(쪽 문서 모델), `ExportBuilder`(일기 → 블록), `PdfRenderer` expect, `TextExport`(글 파일), `ExportRepository`(기간 읽기·진행률·취소·임시 파일). `androidMain` `AndroidPdfRenderer`(`PdfDocument`+`StaticLayout`), `iosMain` `IosPdfRenderer`(`CGPDFContext`+Core Text) |
| `shared/core/model/.../RichText.kt` | 그대로 씀. 서식 구간을 플랫폼 글자 서식으로 옮김 |
| `shared/core/ui/ShareImage.kt` → `ShareFile.kt` | 파일 경로·MIME을 받는 공유. 연속 기록 공유 이미지도 이걸 씀 |
| `shared/core/ui/EntryShare.kt` | 글 공유 문구(`entryShareText`)를 글 파일에도 씀. 기분·날씨 이름이 이 모듈 리소스에 있어 화면이 이 함수를 `export`에 넘김 |
| 새 `shared/feature/export/` | 내보내기 화면(형식·기간·책처럼 꾸미기·표지·[N편 내보내기]·진행·완료), 미리보기 견본, 화면 모델 |
| `shared/feature/settings/SettingsScreen.kt` | "일기" 묶음에 "내보내기" 줄 하나 |
| `shared/feature/home/EntryDetailScreen.kt` | 더보기 > [파일로 내보내기] → 내보내기 화면을 그 일기 한 편으로 |
| `shared/app/` | 길(`ExportRoute`), 설정 두 칸 `SettingsPane.EXPORT` |
| 문자열 | `shared/feature/export`, `settings`, `home`, `core/export` `values*` 아홉 폴더 |

## Constitution Check

| 원칙 | 지키는 자리 |
| --- | --- |
| I 기록 | 읽기만 함. 원본 사진은 줄인 사본으로 그림. 저장 형식 그대로 |
| II 개인정보 | 기기에서 만들고 완료 화면에서 사용자가 고른 곳으로만. 로그·오류 보고에 내용·파일 이름 없음. 앱 안 사본은 완료 화면을 닫을 때 지우고, 공유한 사본만 다음 내보내기 때 지움 |
| III 무료·광고 | 기본 PDF·한 편 PDF·글은 무료, 꾸민 PDF만 Plus. 내보내기·미리보기에 광고 없음(`docs/business.md` 이미 고침) |
| IV 서버 | 없음 |
| V 심플 | 화면 하나: 형식·기간·꾸미기 토글·버튼 하나. 기존 부품(`DiarySettingsRow`, 칩, 시트, 버튼) |
| VI 기기 | 폰·태블릿 두 칸·Android·iOS 같은 동작. 쪽 모양은 다크와 상관없음 |

## 나눠 내기

나눠 내지 않고 이번 주에 US1~US5를 모두 낸다(2026-12-08 사용자 결정).

## 열린 결정

- 사진 크기와 한 쪽 배치: 프로토타입에서 두 안(본문 아래 2열 격자 / 한 장씩 쪽 너비)을 견줘 고른다.

## 시험

- `commonTest`: 블록 만들기(서식 구간, 체크리스트 ☐☑, 빈 본문, 찾을 수 없는 사진 건너뜀), 기간 계산(이번 달·지난달·올해·전체·직접, 시간대), 파일 이름, 글 파일 내용, 취소하면 임시 파일 없음, 공간 부족이 `NoSpace`로.
- `androidHostTest` 대신 기기: Android·iOS에서 30편 PDF를 만들어 쪽 수·글자 빠짐을 눈으로, 1만 편 견본으로 시간·메모리(SC-001·003).
- `iosTest`: 내보내기 화면 상태(일기 없음, 만드는 중, 실패), 큰 글자.
