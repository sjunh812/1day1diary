# 작업: 홈 화면 위젯

**스펙**: [spec.md](spec.md) · **계획**: [plan.md](plan.md)

`[P]`는 다른 작업과 파일이 겹치지 않아 함께 할 수 있는 일이다.

## 화면 (개발 앞)

- [x] T001 Figma "프로토타입 · 시안"에 "프로토타입 · 홈 화면 위젯": 쓰기 전 → 쓰기 → 쓴 뒤, 앱 잠금, 연속 기록, 이번 달, 지난 오늘, 안내 시트 → 설정 › 위젯. [prototype.md](prototype.md)에 흐름과 확정 날짜
- [x] T002 Figma "화면"에 확정안(라이트·다크·태블릿, 위젯마다 상태), 흐름 지도와 진행 현황. 고르지 않은 시안 지우기
- [x] T003 디자인 점검 `design-review.md`, 프로토타입과 견주기, `docs/design.md`에 위젯 규격(로고, 앱 이름, 새로고침 버튼 없음) (FR-004, FR-006)

## 위험한 것 먼저

- [x] T004 `iosApp/project.yml`에 `DiaryWidgets` 타깃과 App Group 엔타이틀먼트. 시뮬레이터에서 앱이 쓴 글자 하나를 위젯이 읽기. Xcode 자동 서명이 App Group과 위젯용 앱 ID를 등록하는지 실기기용 빌드로 확인
- [x] T005 [P] `gradle/libs.versions.toml`에 Glance 1.2.0, `composeApp/src/main/.../widget/`에 빈 위젯 하나. 작업 관리자를 처음 쓸 때 여는 지금 설정으로 그려지는지, 릴리스 빌드(R8)에서도 되는지, 앱 크기가 얼마나 느는지 확인
- [x] T005a [더보기]만 먼저 만들어 보기: 두 운영체제에서 반응 속도, 움직임, 연달아 누르기, 앱 잠금 때 앱이 열리지 않는지 (FR-002)
- [x] T006 [P] `shared/core/ui/.../MoodFaceBitmaps.kt`: 기분 테마 9벌을 화면 없이 그리기. `iosTest`에서 `MoodFace`와 같은 그림인지 견주기

## 바탕 (모든 이야기 앞)

- [x] T010 새 모듈 `shared/core/widget`(`settings.gradle.kts`, `build.gradle.kts`), `WidgetDay`·`WidgetLook` (FR-001, FR-003)
- [x] T011 지난 오늘 일기의 글 앞부분과 첫 사진 읽기. 있던 조회(`previewTexts`)를 써서 스키마는 그대로
- [x] T012 `WidgetDayBuilder.kt`: 하루 전부터 32일치 만들기. `commonTest`에 plan.md "공유 코드" 경계 모두 (FR-005, FR-021, SC-006)
- [x] T013 `WidgetRepository.kt`: 일기, 기분 테마와 테마 색, 요금제, 앱 잠금, 오늘을 모아 읽기. 이전 전이면 일기 DB를 열지 않기 (FR-020)
- [x] T014 `WidgetUpdater.kt`와 `WidgetHost`: 바뀌면 0.3초 모아 한 번 만들기, 실패해도 저장과 시작은 그대로. `AppModules.kt` 등록 (FR-020, FR-022)
- [x] T015 [P] 위젯 문구를 `shared/core/widget`의 9개 언어 폴더에. 재촉하는 말이 없는지 보기 (FR-006, FR-043)
- [x] T016 `shared/core/widget/src/commonMain/.../WidgetSnapshotWriter.kt`: 요약, 얼굴, 사진을 차례대로 쓰고 남은 것 지우기, 백업 제외. 쓰다 멈춤과 공간 부족 시험 (FR-023, FR-030)
- [x] T017 `AppLaunch.kt`의 `LaunchRequest`와 갈 곳 정하기, `ScreenKeys.kt`의 `WriteKey.mood`. 기존 쓰기 바로가기와 알림이 그대로인지 `AppLaunchUiTest.kt`에 더하기 (FR-010, FR-013)
- [x] T018 `MainActivity.kt` 위젯 인텐트, `iOSApp.swift` 위젯 주소. 다른 앱의 요청과 최근 앱 목록에서 다시 열기 막기 (FR-012, FR-013)

## US2 앱 잠금 (P1, 위젯보다 먼저)

- [x] T020 잠금이면 `WidgetDayBuilder`가 기분, 글, 사진, 가장 많은 기분, 일기 id를 빼는지 시험 (FR-031, SC-004)
- [x] T021 잠금을 켜는 순간 `WidgetSnapshotWriter`가 가린 요약으로 바꾸고 사진을 지우기. 못 쓰면 폴더째 지우기 (FR-031)
- [x] T022 잠금을 풀기 전에는 고른 화면이 열리지 않는지 `AppLaunchUiTest.kt` (FR-010)

## US1 오늘 (P1)

- [x] T030 `WriteTarget.New.mood`, `WriteViewModel.kt`: 기분 담기, 쓰던 글이 있을 때, 손대지 않고 나갈 때 시험. 저장하기 전에는 일기가 생기지 않는지도 보기 (FR-011, FR-012a, SC-001)
- [x] T031 [P] 안드로이드 오늘(소·중·4×1)과 [더보기] (FR-001, FR-002, FR-002a, FR-008, FR-051)
- [x] T032 [P] 아이폰 오늘(소·중)과 [더보기] (FR-002, FR-002a, FR-007, FR-008)
- [x] T033 안드로이드 자정 예약과 부팅·업데이트·시각 바뀜 다시 걸기, 아이폰 7일 타임라인 (FR-021, SC-003)

## US3 연속 기록 (P1)

- [x] T040 [P] 안드로이드 연속 기록(소·중)
- [x] T041 [P] 아이폰 연속 기록(소·중)

## US4 이번 달 (P2)

- [x] T050 [P] 안드로이드 이번 달(소·중·대). 여섯 주인 달까지(FR-009), 긴 달 이름과 기분 이름(FR-009b). 달력 칸을 그림 한 장으로 그려 뷰 개수 한도를 넘지 않게
- [x] T051 [P] 아이폰 이번 달(소·중·대). 여섯 주인 달까지(FR-009), 긴 달 이름과 기분 이름(FR-009b)

## US5 지난 오늘 (P2)

- [x] T060 [P] 안드로이드 지난 오늘(소·중). 사진 위 그늘(FR-009a)
- [x] T061 [P] 아이폰 지난 오늘(소·중). 사진 위 그늘(FR-009a)
- [x] T062 앱 잠금 때 "지난 오늘" 요청을 잠금을 푼 뒤 찾아 열기, 지운 일기는 홈 (US5-5)

## US6 알리고 추가하기 (P2)

- [x] T070 [P] `FeatureIntro.WIDGETS`, `FeatureIntroSheet.kt` 그림과 문구, 이미 놓은 사람은 건너뛰기 (FR-040)
- [x] T071 `SettingsScreen.kt` "위젯" 줄, `WidgetSettingsScreen.kt`, 추가하는 방법 시트, 프리뷰 (FR-041, FR-042)
- [x] T072 안드로이드 홈 화면에 추가와 지원하지 않을 때 갈 길, 시스템 미리보기에 견본만 (FR-032)

## 마무리

- [x] T080 통계: `AnalyticsEvents.kt` 고정 표와 `specs/001-foundation-migration/contracts/app-shell.md`에 이벤트 둘과 화면 키. 기분, 날짜, 일기 id가 실리지 않는지 시험 (FR-033)
- [x] T081 안드로이드 `res/xml-v36`에서 잠금 화면 빼기, 아이폰 `privacySensitive`와 권하지 않는 자리 (FR-034, FR-035)
- [x] T082 화면 읽기 문구 (FR-050)
- [x] T083 `.github/workflows/release.yml` 프로필 둘로 서명, `docs/release.md`에 비밀값과 만드는 법, "App Group은 쓰지 않는다"는 줄 수정
- [x] T084 `/emulator-check`: 폰과 태블릿, 9개 언어, 다크, 글자 200%, 가장 작은 칸. 시뮬레이터 iPhone과 iPad, 색조·투명 모드 (SC-007)
- [ ] T085 [quickstart.md](quickstart.md) 여덟 가지. S25와 iPhone에서 갱신 시간(SC-002, SC-003), 일기 3,000편에서 저장과 앱 시작을 앞뒤로 재기(SC-005). 읽는 시간과 앱 시작은 잼(research.md). 저장할 때 끊김은 1,047편으로 잼(3,000편은 못 잼). 아이폰의 자정 갱신은 재지 않음
- [x] T086 문서: `CLAUDE.md`의 위젯 줄, `docs/DECISIONS.md`, `docs/PRD.md`, `docs/business.md`, `docs/streak-plan.md`, 스펙 004의 위젯 팁 줄, 라이선스 목록
- [ ] T087 문구 `korean-humanizer`·`korean-spell-check`, 스토어 문구와 피처링 글이 실제와 맞는지, `/self-review`, PR
- [x] T088 큰 표정 줄이기, 기본이 아닌 테마는 그림 전체 보이기, 자물쇠 모양 통일, 지난 오늘 문구 (FR-003)
- [x] T089 안드로이드 위젯을 앱이 바로 그려 보내기, 배치가 바뀌면 칸 새로 만들기 (research.md R10)
- [x] T090 4×2와 2×2를 따로 등록하고 설정 › 위젯에서 크기 고르기, 견본 (FR-001, FR-041)
- [x] T093 오늘 4×1과 이번 달 4×4 등록, 설정 › 위젯을 칩으로 고르는 화면으로 바꾸기, 견본 열 가지, 설명 문구 (FR-001, FR-041)
- [x] T094 테마 그림을 기본 얼굴보다 살짝 작은 크기로 맞추기 (FR-003)
- [x] T091 갱신 시험(에뮬레이터 API 36): 쓰기·수정·삭제, 기분 테마 일곱, 테마 색, 앱 잠금, 앱 언어, 다크, 글자 크기, 크기 변경, [더보기], 시간대, 강제 종료, 재부팅, 앱 업데이트, 자정(00:01:48에 바뀜), 삭제 되돌리기
- [x] T092 아이폰 갱신 시험(시뮬레이터 iOS 26.2): 쓰기, 기분 테마, 앱 잠금. 숫자 굵기 고침

## 차례

T001 확정 → T002·T003 → T004~T006 → 바탕 → US2 → US1·US3 → US4·US5 → US6 → 마무리. US1과 US3까지만 있어도 쓸 수 있는 묶음이다.
