# 작업: 배지 모으기

**스펙**: [spec.md](spec.md) · **계획**: [plan.md](plan.md)

## 준비

- [x] T001 Figma "프로토타입 · 시안" 위 구역에 "프로토타입 · 배지 모으기" 섹션: 저장 → 전면 광고 → 카드(1개·3개·7개, 기념일과 합친 카드), 돌아보기(탭 점, 두 줄 카드, 빈 상태), 배지 모음(묶음 격자, 숨은 배지, 맨 아래 광고), 배지 상세(돌려 보기, 1년 뒤 같은 날의 작년 일기 버튼), 저장 밖 토스트(배지 그림 앞), 업데이트 첫 실행(안내 시트 → 탭 점 → 모음 "그동안 쓴 일기로 받은 배지예요."), 배지 공유 화면(보상형 시트), 태블릿 레일. 시안 섹션 "시안 · 배지 모음과 홈"의 고른 안만 옮김. `prototype.md`. 사용자 확정
- [x] T002 Figma "화면" "3 Plus와 광고"·"2 일기" 묶음에 확정 화면(라이트·다크·태블릿, 상태), 진행 현황·흐름 지도. 새 배지 점은 테마 색(`accent`)으로 `docs/design.md`에 반영
- [x] T003 배지 그림 다시 그리기: 무광 톤(앱 색에 맞춘 파스텔 에나멜, 은·동 테두리만 깊게), 받기 전 숨은 배지는 분홍→보라 바탕·무지갯빛 테, 같은 숫자은 "1·1·1"~"12·12·12" 열두 장(처음 받은 달, 받기 전엔 다가오는 같은 숫자), 테는 단계 배지만 동·은·금·플래티넘·무지갯빛, 숨은 배지는 난이도별 동·은·금·무지갯빛, 나머지는 은, 앞면·뒷면 두 장, 돌릴 때 앱이 빛 띠를 얹음(2026-12-13 정함), 애매한 배지(느낌표, 여권 도장 등), 단계별 금속, 뒷면(받은 날 새김), 크기·형식(research R9), 돌려 보기 두 안 눌러 보고 고르기(research R6-2)
- [x] T004 디자인 점검 `design-review.md`(TDS·SEED·HIG·M3, 토스트·카드·격자 수치), 프로토타입과 견주기

## 바탕 (P1, 모든 이야기 앞)

- [x] T010 [P] `shared/core/model/.../badge/Badge.kt`: 배지 61개 목록(id, 묶음, 단계, 숨김, 기간 한정, 반복)
- [x] T011 `shared/core/model/.../badge/BadgeRules.kt`: 판정 순수 함수(시간대, `createdAt`·일기 날짜 기준, 남반구 계절, 하루 다섯 때), `commonTest`에 배지마다 경계 시험
- [x] T012 [P] `EntryDao` 배지 요약 흐름(휴지통 제외, 사진 수, 본문 세기는 저장소에서), 시험
- [x] T013 [P] `shared/core/datastore/.../BadgeStore.kt`(`badges.preferences_pb`), `DataStoreFactory.badges()`, Koin 등록, 시험
- [x] T014 `shared/core/data/.../badge/BadgeRepository.kt`: 다시 셈(저장·삭제·복원·자정), 새 배지, 점 지우기, 쓰기 실패해도 저장은 그대로, 3,000편 시간 재기, 시험

## US4 소급 (P1)

- [x] T020 첫 소급(이전 끝난 뒤, 백그라운드, 받은 날 실제 날짜, `retro`), "옛 일기장", `FeatureIntro.BADGES`, 시험

## US2·US3 돌아보기·모음·상세 (P1)

- [x] T030 [P] `DiaryNavItem.dot`, 바·레일 `NavCell` 점, 프리뷰
- [x] T031 돌아보기 두 줄 카드(빈 상태, 최근 셋, 새 점), `InsightScreen` 자리
- [x] T032 새 모듈 `shared/feature/badge`: 배지 모음(묶음 격자, 흐림·진행·물음표, 계절과 기록 묶음 사이 `adSlot`), 배지 상세(돌려 보기, 작년 오늘 쓴 일기 카드), 화면 키 `BadgesKey`·`BadgeDetailKey`와 `AnalyticsEvents.SCREENS`, 문자열 아홉 언어, 프리뷰, iOS 화면 시험

## US1 저장 뒤 카드 (P1)

- [x] T040 `AppShellViewModel.afterAdTurn`·`StreakNewsTurn`: 기념일 카드를 닫으면 배지 카드를 이어서(리뷰 창 순서 같음, 공유하고 돌아와도 이어짐), 시험
- [x] T041 받는 카드(1개·여럿·+N 꼬리표), "배지 보러 가기", 동작 줄이기, iOS 화면 시험

## US6 저장 밖 배지 (P2)

- [x] T050 [P] 검색에서 연 일기(`SearchRoute.onOpen`), 무료 테마 색 고름(`SettingsViewModel.setThemeColor`), 수정 저장, 장소 나라(`PlaceFinder.countryCode` 받는 곳)를 `BadgeRepository`에 알림, 시험
- [x] T051 배지 그림을 앞에 넣은 토스트(`DiaryToastState`), 여럿이면 하나로, 복원 뒤엔 점만

## US5 공유 (P2)

- [x] T060 `StreakShareViewModel`의 보상형 단계를 공용 `ShareRewardFlow`로 꺼내기(연속 기록 동작 그대로, 시험 그대로 통과)
- [x] T059 공유 이미지 아래 앱 표시 줄이기: 글자 `shareMark`(10/14 Medium)를 디자인 시스템에 더하고 `DiaryStreakSize.shareIcon` 18→10, `shareIconRadius` 4.5→2.5, 사이 3, 앱 이름 `textTertiary`. 연속 기록 공유 이미지(`StreakShareImage`)와 배지 공유가 같이 씀
- [x] T061 배지 공유 화면([카드 | 스티커], 카드는 배지 색 바탕·바탕·비율, 스티커는 투명 PNG)과 공유 이미지(배지 그림·이름·조건 한 줄·받은 날·앱 이름), 두 플랫폼 공유 창

## 백업

- [ ] T070 `Manifest.badges` 선택 필드, 백업 때 넣고 복원 때 합치기, 옛·새 매니페스트 시험, 2.6.0 앱 복원 확인, `/backup-roundtrip`

## 마무리

- [ ] T080 `/emulator-check`(한국어 먼저, 다크, 큰 글자, 태블릿), iOS 시뮬레이터
- [ ] T081 문구 `korean-humanizer`·`korean-spell-check`, 아홉 언어
- [ ] T082 `docs/design.md`(배지 부품·점), 셀프 리뷰, PR
