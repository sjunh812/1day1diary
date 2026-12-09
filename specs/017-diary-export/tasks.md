# 작업: 일기 PDF·텍스트 내보내기

**스펙**: [spec.md](spec.md) · **계획**: [plan.md](plan.md)

## 준비

- [x] T001 Figma "프로토타입 · 시안" "프로토타입 · 일기 내보내기": 설정 > 내보내기, 내보내기 화면(형식·기간·책처럼 꾸미기·표지, 일기 없음, 텍스트), 진행·취소, 공유 창, 쪽 견본·표지 그림, 상세 더보기 > 파일로 내보내기(한 편), 태블릿 두 칸. `prototype.md`. 사용자 확정 2026-12-08
- [x] T002 Figma "화면": "6 설정" > "내보내기 (S?)"와 상태(텍스트, 꾸미기, 표지 시트, 일기 없음, 진행), "2 일기" > 상세 더보기 줄 바꿈. 라이트·다크·태블릿, 흐름 지도·진행 현황
- [x] T003 디자인 점검 `design-review.md`(PDF 쪽 여백·글자 크기는 인쇄 기준으로 따로)

## 바탕

- [x] T010 `EntryDao.countBetween`·`entriesAfter`, 시험
- [x] T011 새 모듈 `shared/core/export`(convention plugin, Koin), `ExportRange`·`ExportFormat`·`ExportBlock`·`ExportProgress`, 기간 계산·파일 이름 시험
- [x] T012 `ShareImage.kt` → `rememberShareFile`(Android `FileProvider`, iOS 공유 창), 연속 기록 공유가 새 함수를 쓰게

## US1 기본 PDF (P1, 무료)

- [x] T020 `ExportBuilder`(일기 → 블록, `parseRichText` 서식, 체크리스트, 찾을 수 없는 사진 건너뜀), 시험
- [x] T021 `AndroidPdfRenderer`(`PdfDocument`+`StaticLayout`, 쪽 나눔, 사진 줄이기, 기본 PDF는 Pretendard. 고른 글꼴은 T050)
- [x] T022 `IosPdfRenderer`(`CGPDFContext`+Core Text, 같은 쪽 모양. UIGraphics 문맥은 스레드에 묶여 코루틴과 맞지 않아 쓰지 않음)
- [x] T023 `ExportRepository`(200편씩, 진행률, 취소·실패 때 임시 파일 지움, 공간 부족 구분, 파일로 백업하기처럼 `LongWork`로 iOS는 앱을 나가도 시스템 시간을 받아 이어 만듦. Android는 프로세스가 살아 있는 동안 이어짐. 이어짐을 보장하지 못해 "앱을 나가도" 안내는 두지 않음), 시험
- [x] T024 새 모듈 `shared/feature/export` 화면·화면 모델(형식 두 칸, 기간 칩, 편 수, [N편 내보내기], 0.5초 넘으면 진행·[취소], 일기 없음, 실패 알림, 고정 견본 미리보기 1편 한 장·2편 이상 두 장, 왼쪽 위 "예시" 표시), 설정 "내보내기" 줄·길·두 칸, 아홉 언어, 프리뷰, iOS 화면 시험

## US3 한 편 내보내기 (P1, 무료)

- [x] T030 상세 더보기에 [파일로 내보내기] 줄(공유하기는 그대로), 같은 내보내기 화면을 한 편으로 열기(기간 칩 대신 날짜, 버튼 [내보내기])
- [x] T031 완료 화면([기기에 저장]·[공유하기], 2026-12-08 사용자 지적): `ExportSaver`(Android 다운로드 › 1일1일기 MediaStore, 9 이하 저장 창, iOS 문서 폴더·파일 앱 공개), 저장하면 안내 줄·"저장했어요", 뒤로 가면 공유하지 않은 사본 지움, 화면 모델·저장소·iOS 화면 시험

## US4 텍스트 파일 (P2, 무료)

- [x] T040 `TextExport`(일기마다 화면이 넘긴 `rememberEntryShareText` 글, 빈 줄 둘로 이음, UTF-8. 체크 표시는 `entryShareText`에서 `Checklist.forPreview`로 ✓/☐, iOS에서 ☑가 그림 문자로 나와서. 글 공유도 함께 바뀜), 내보내기 화면의 "텍스트" 형식(진행 화면 없이 완료 화면), 시험

## US2·US5 꾸민 PDF·미리보기 (P1·P2, Plus)

- [x] T050 꾸민 쪽 모양(표지 제목·그림, 쓴 서식, 고른 글꼴, 기분 얼굴, 테마 색, 머리말, 쪽 번호) 두 플랫폼, 표지 기본 그림 5가지(테마 색에서 밝기 단계), 표지 제목은 낱말 단위 줄바꿈, PDF 표지는 책등 음영 없이 평면
- [x] T051 책처럼 꾸미기 토글(무료는 누르면 결제 화면, 토글은 꺼진 채), 표지 시트(제목·사진·기본 그림 5가지, 테마 색), 꾸민 견본(고른 글꼴·테마 색 반영), 미리보기 표지에만 책등 음영

## 마무리

- [ ] T060 `docs/design.md`(내보내기 화면·PDF 쪽 규칙)·`docs/backup.md`·`docs/DECISIONS.md`, 1만 편 시간·메모리 측정, 셀프 리뷰, PR
