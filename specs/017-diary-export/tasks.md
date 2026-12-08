# 작업: 일기 PDF·글 내보내기

**스펙**: [spec.md](spec.md) · **계획**: [plan.md](plan.md)

## 준비

- [ ] T001 Figma "프로토타입 · 시안" "프로토타입 · 일기 내보내기": 설정 > 일기 두 줄, PDF로 내보내기(기간·편수·버튼, 일기 없음, 만드는 중·취소, 실패, 공간 부족), 공유 창, 만든 PDF 쪽 견본(기본), 상세 > 공유하기 시트(PDF로·글로), 글로 내보내기, 태블릿 두 칸. 2차 범위면 꾸민 PDF·미리보기도. `prototype.md`. 사용자 확정
- [ ] T002 Figma "화면": "6 설정" > "PDF로 내보내기 (S?)"·"글로 내보내기", "2 일기" > 상세 공유 시트. 라이트·다크·태블릿과 상태, 흐름 지도·진행 현황
- [ ] T003 디자인 점검 `design-review.md`(PDF 쪽 여백·글자 크기는 인쇄 기준으로 따로)

## 바탕

- [ ] T010 `EntryDao.countBetween`·`entriesBetween`, 시험
- [ ] T011 새 모듈 `shared/core/export`(convention plugin, Koin), `ExportRange`·`ExportFormat`·`ExportBlock`·`ExportProgress`, 기간 계산·파일 이름 시험
- [ ] T012 `ShareImage.kt` → `rememberShareFile`(Android `FileProvider`, iOS 공유 창), 연속 기록 공유가 새 함수를 쓰게

## US1 기본 PDF (P1, 무료)

- [ ] T020 `ExportBuilder`(일기 → 블록, `parseRichText` 서식, 체크리스트, 찾을 수 없는 사진 건너뜀), 시험
- [ ] T021 `AndroidPdfRenderer`(`PdfDocument`+`StaticLayout`, 쪽 나눔, 사진 줄이기, 고른 글꼴)
- [ ] T022 `IosPdfRenderer`(`UIGraphicsPDFRenderer`+Core Text, 같은 쪽 모양)
- [ ] T023 `ExportRepository`(200편씩, 진행률, 취소·실패 때 임시 파일 지움, 공간 부족 구분), 시험
- [ ] T024 새 모듈 `shared/feature/export` 화면·화면 모델(기간 칩, 편수, [PDF 만들기], 진행·[취소], 일기 없음, 실패 알림), 설정 줄·길·두 칸, 아홉 언어, 프리뷰, iOS 화면 시험

## US3 한 편 공유 (P1, 무료)

- [ ] T030 상세 더보기 > 공유하기 → "PDF로"·"글로" 시트, 한 편 PDF, 글은 지금 `rememberEntryShareText`

## US4 글 파일 (P2, 무료)

- [ ] T040 `TextExport`(일기마다 화면이 넘긴 `rememberEntryShareText` 글, 빈 줄 둘로 이음, UTF-8), 설정 "글로 내보내기" 화면(사진 빠짐·백업 안내 한 줄, 백업 화면 가는 길), 시험

## US2·US5 꾸민 PDF·미리보기 (P1·P2, Plus, 2차일 수 있음)

- [ ] T050 꾸민 쪽 모양(표지, 기분 그림, 날씨 아이콘, 사진 배치, 테마 색 날짜 머리) 두 플랫폼
- [ ] T051 모양 고르기 칸, 무료 사용자 앞 몇 쪽 미리보기(저장·공유 없음), [Plus로 꾸민 PDF 만들기]·[기본 PDF로 만들기], 견본 일기

## 마무리

- [ ] T060 `docs/design.md`(내보내기 화면·PDF 쪽 규칙)·`docs/backup.md`·`docs/DECISIONS.md`, 1만 편 시간·메모리 측정, 셀프 리뷰, PR
