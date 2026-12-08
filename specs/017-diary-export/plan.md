# 계획: 일기 PDF·글 내보내기

**스펙**: [spec.md](spec.md) · **브랜치**: `feat/diary-export` · **작성**: 2026-12-08

## 요약

기간이나 한 편을 골라 기기 안에서 PDF·글 파일을 만들고 시스템 공유 창으로 넘긴다. 일기를 공통 "쪽 문서" 모델로 바꾼 뒤, Android는 `PdfDocument`, iOS는 `UIGraphicsPDFRenderer`로 그린다. 저장 형식은 바꾸지 않는다. 기본 PDF·글은 무료, 꾸민 PDF는 Plus다.

## 기술 맥락

CLAUDE.md 아키텍처 그대로(Compose Multiplatform, Room 3, Koin, Navigation 3). 새 라이브러리는 없다. 그리는 법은 [research.md](research.md) R1.

- 읽기: `EntryDao`에 기간 질의 두 개(편수, 200편씩 끊어 읽기)를 더한다. 1만 편도 한 번에 메모리에 올리지 않는다.
- 만들기: `Dispatchers.Default`에서 한 편씩 그리고 `ensureActive()`로 취소를 본다. 임시 파일에 쓰고 다 쓰면 이름을 바꾼다. 취소·실패면 지운다.
- 나가기: 지금 `rememberShareImage`(Android `FileProvider`, iOS 공유 창)를 파일 공유 `rememberShareFile`로 넓혀 PNG·PDF·TXT를 함께 쓴다.

## 코드 자리

| 자리 | 무엇 |
| --- | --- |
| `shared/core/database/.../EntryDao.kt` | `countBetween(from, to)`, `entriesBetween(from, to, limit, offset)`(휴지통 뺌, 날짜·시각 순) |
| 새 `shared/core/export/` | 공통: `ExportDocument`(쪽 문서 모델), `ExportBuilder`(일기 → 블록), `PdfRenderer` expect, `TextExport`(글 파일), `ExportRepository`(기간 읽기·진행률·취소·임시 파일). `androidMain` `AndroidPdfRenderer`(`PdfDocument`+`StaticLayout`), `iosMain` `IosPdfRenderer`(`UIGraphicsPDFRenderer`+Core Text) |
| `shared/core/model/.../RichText.kt` | 그대로 씀. 서식 구간을 플랫폼 글자 서식으로 옮김 |
| `shared/core/ui/ShareImage.kt` → `ShareFile.kt` | 파일 경로·MIME을 받는 공유. 연속 기록 공유 이미지도 이걸 씀 |
| `shared/core/ui/EntryShare.kt` | 글 공유 문구(`entryShareText`)를 글 파일에도 씀. 기분·날씨 이름이 이 모듈 리소스에 있어 화면이 이 함수를 `export`에 넘김 |
| 새 `shared/feature/export/` | 내보내기 화면(기간·모양·편수·진행·결과), 꾸민 PDF 미리보기, 화면 모델 |
| `shared/feature/settings/SettingsScreen.kt` | "일기" 묶음에 "PDF로 내보내기", "글로 내보내기" 줄 |
| `shared/feature/home/EntryDetailScreen.kt` | 더보기 > 공유하기 → "PDF로"·"글로" 시트 |
| `shared/app/` | 길(`ExportRoute`), 설정 두 칸 `SettingsPane.EXPORT` |
| 문자열 | `shared/feature/export`, `settings`, `home`, `core/export` `values*` 아홉 폴더 |

## Constitution Check

| 원칙 | 지키는 자리 |
| --- | --- |
| I 기록 | 읽기만 함. 원본 사진은 줄인 사본으로 그림. 저장 형식 그대로 |
| II 개인정보 | 기기에서 만들고 공유 창에서 사용자가 고른 곳으로만. 로그·오류 보고에 내용·편수 없음. 임시 파일은 다음 공유 때 지움 |
| III 무료·광고 | 기본 PDF·한 편 PDF·글은 무료, 꾸민 PDF만 Plus. 내보내기·미리보기에 광고 없음(`docs/business.md` 이미 고침) |
| IV 서버 | 없음 |
| V 심플 | 화면 하나: 기간·모양·버튼 하나. 기존 부품(`DiarySettingsRow`, 칩, 시트, 버튼) |
| VI 기기 | 폰·태블릿 두 칸·Android·iOS 같은 동작. 쪽 모양은 다크와 상관없음 |

## 나눠 내기

이번 주 업데이트에 넣을 범위를 줄여 위험을 낮춘다. 프로토타입 확정 때 사용자에게 묻는다.

- 1차(이번 주): US1 기본 PDF, US3 한 편 공유(PDF·글), US4 글 파일. 모양 고르기 칸은 두지 않는다("곧 나와요" 같은 약속을 적지 않음).
- 2차: US2 꾸민 PDF, US5 미리보기.

## 열린 결정

- 1차·2차로 나눌지(위).
- 사진 크기와 한 쪽 배치: 프로토타입에서 두 안(본문 아래 2열 격자 / 한 장씩 쪽 너비)을 견줘 고른다.

## 시험

- `commonTest`: 블록 만들기(서식 구간, 체크리스트 ☐☑, 빈 본문, 찾을 수 없는 사진 건너뜀), 기간 계산(이번 달·지난달·올해·직접, 시간대), 파일 이름, 글 파일 내용, 취소하면 임시 파일 없음, 공간 부족이 `NoSpace`로.
- `androidHostTest` 대신 기기: Android·iOS에서 30편 PDF를 만들어 쪽 수·글자 빠짐을 눈으로, 1만 편 견본으로 시간·메모리(SC-001·003).
- `iosTest`: 내보내기 화면 상태(일기 없음, 만드는 중, 실패), 큰 글자.
