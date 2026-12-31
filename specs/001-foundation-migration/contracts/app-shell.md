# 앱 틀 계약

`shared/app`, `composeApp`, `iosApp`이 지키는 시작 순서와 틀, 다음 스펙들이 얹는 자리다.

## 시작 순서

1. **프로세스 시작** (Android `DiaryApplication.onCreate`, iOS `iOSApp.init`): Koin 시작, `Startup` 시작. `Startup`은 설정·잠금 DataStore와
   `migration/state.json`을 읽고(Android) 원본이 있으면 잠금·설정 잇기를 한다. 목표 300ms 안, Room은 열지 않는다.
   부팅·알림·자동 백업처럼 화면 없이 깬 때도 지나므로 여기서는 매일 알림 다시 예약까지만 한다.
2. **첫 액티비티** (Android `MainActivity`, iOS `MainViewController`): `startup.open()`이 화면 일(결제 준비, 글꼴 읽기·받기, 팁, 광고 준비, 리뷰 기준일)을 시작한다.
   결제 준비와 글꼴 읽기가 끝나야 `ready = true`. `installSplashScreen()` → `setKeepOnScreenCondition { !startup.ready || !firstScreenShown }` → `setContent { DiaryApp(onFirstScreen) }`.
   첫 화면(앱 틀, 잠금, 이전, 편지·온보딩)이 `onFirstScreen`으로 알릴 때까지 둔다. 그 사이 관문은 바탕뿐이라 빈 화면이 스치기 때문이다.
   일기 목록은 기다리지 않는다(붙잡으면 목록 읽기도 같이 멈춰 늦어짐, 첫 목록은 뼈대가 맡음). 관문을 지나는 모든 길이 첫 화면을 알리므로 시간제한은 없다(2026-12-24).
   iOS는 `UILaunchScreen`이 첫 프레임까지 보인다. 그 뒤로는 `LockGate`가 준비가 끝날 때까지 바탕만 그린다(`Startup.awaitScreen`).
   받은 글꼴을 읽기 전에 그리면 기본 글꼴이 먼저 보였다가 바뀐다(2026-12-23).
3. **`DiaryApp()`**: `DiaryTheme(settings)` → `LockGate` → `MigrationGate` → `AppScaffold`.
   - `LockGate`: 잠겼으면 `LockScreen`만 그린다. 안쪽 화면 키 목록과 저장 상태는 버리지 않는다.
   - `MigrationGate`: `contracts/migration-flow.md` 화면 상태. 이전이 없거나 끝났으면 통과.
   - `AppScaffold`: 폭 600dp 미만 하단 탭, 이상 레일. 탭은 홈·달력·돌아보기·설정(스펙 002 프로토타입 확정)이고 쓰기 버튼은 홈·달력에 늘 보인다.
4. **백그라운드에서 돌아올 때**: 시작 화면 없음(FR-026). `LockController.onForeground`만 돈다.

## 매니페스트에 남기는 옛 이름 (Android)

| 이름 | 새 앱에서 | 까닭 |
| --- | --- | --- |
| `org.sjhstudio.diary.SplashActivity` | `MainActivity`를 가리키는 `activity-alias`(런처) | 홈 화면 바로가기가 옛 이름을 가리킨다(research R14) |
| `org.sjhstudio.diary.helper.AlarmReceiver` | 같은 이름의 수신기, `BOOT_COMPLETED`·`MY_PACKAGE_REPLACED`도 받음 | 옛 앱이 예약한 알람이 이 이름으로 온다(research R15) |

그 밖의 옛 액티비티 이름은 내보내지 않았던 것(`exported=false`)이라 남기지 않는다.

## 화면 키 (Navigation 3, `@Serializable`)

| 키 | 모듈 | 001에서 |
| --- | --- | --- |
| `HomeKey`, `CalendarKey`, `InsightKey` | 002 | 빈 자리 화면("곧 채워져요"가 아니라 빈 상태 컴포넌트) |
| `WriteKey(entryId: String?)` | 002 | 없음(쓰기 버튼은 002에서 잇는다) |
| `SettingsKey` | settings | 설정 틀 |
| `FontSettingsKey`, `TextSizeSettingsKey`, `ThemeSettingsKey`, `MoodThemeSettingsKey`, `ClayLookSettingsKey` | settings | 있음 |
| `LockSettingsKey` | lock | 있음 |
| `WidgetSettingsKey` | settings | 위젯 소개와 추가하는 방법(스펙 024) |
| `ReminderSettingsKey` | settings | 켜기·시각. 알림 허용이 없으면 "알림이 꺼져 있어요"와 [허용하기](허용 묻기는 004). 기기 설정에서 하나만 껐으면 "쓰기 알림이 꺼져 있어요"나 "연속 기록 알림이 꺼져 있어요" |
| `ConvenienceSettingsKey` | settings | 편의 기능(스펙 012). 날씨·장소 자동 입력 스위치와 권한 안내 |
| `WriteConvenienceKey` | 쓰기 위 전체 화면 | 쓰기 팁 [켜기]로 여는 같은 편의 기능. 뒤로 가면 쓰던 글 |
| `MigrationReportKey` | migration | 일부만 옮겨진 기기에서만 설정에 보인다. 결과, 원본 파일 내보내기, 문의하기 |
| `LicensesKey` | settings | 오픈소스 라이선스. 언어별 글꼴 전체와 앱에 들어간 라이브러리 |
| `FontLicenseKey(fontId)` | settings | 글꼴 하나의 라이선스 전문 |
| `LibraryLicenseKey(libraryId)` | settings | 라이브러리 하나의 라이선스 전문 |

뒤로 가기는 스펙 002 `contracts/navigation.md`를 따른다. 탭마다 화면을 따로 쌓는다. 잠금·이전 화면은 화면 키가 아니라 관문이라 뒤로 가기로 벗어날 수 없다.

## 사용 통계 고정 표 (`AnalyticsEvents`)

`Telemetry.log(event, params)`는 이 표에 있는 이벤트와 값만 받는다. 표에 없는 키는 개발 빌드에서 예외, 출시 빌드에서 버린다.

| 이벤트 | 값 |
| --- | --- |
| `screen_view` | `screen`(화면 키 이름) |
| `settings_changed` | `name`(`font`·`text_size`·`theme`·`theme_color`·`mood_theme`·`reminder`·`auto_weather`·`auto_place`·`lock`·`biometric`·`relock_after`), `value`(열거형 ID 또는 참·거짓) |
| `list_style_changed` | `from_style`과 `to_style`은 각각 변경 전과 후의 목록 보기다. `feed`·`card`·`photo_grid` 중 서로 다른 값 두 개를 보낸다 |
| `context_tip` | `tip`은 `home_list_style`·`home_full_preview`·`home_full_preview_kept`·`insight_open`·`auto_fill`·`photo_reorder` 중 하나다. `action`은 `shown`·`click`·`dismiss` |
| `backup_nudge` | `action`은 `shown`·`accept`·`dismiss` (스펙 003) |
| `backup_connect`·`backup_run`·`restore_run`·`backup_rollback`·`backup_export` | 스펙 003 `contracts/backup-flow.md` |
| `update_card` | `action`은 `shown`·`update`·`restart`·`dismiss` |
| `feedback_card` | `action`은 `shown`·`open`·`dismiss` |
| `lock_result` | `result`(`ok`·`wrong`·`waiting`·`biometric_ok`·`biometric_cancel`) |
| `migration_*` | `contracts/migration-flow.md` |
| `feature_intro` | `intro`(`mood_themes`·`export`·`badges`·`widgets`), `action`(`shown`·`open`·`dismiss`). 스펙 014 FR-008 |
| `widget_placed` | `widget`(`today`·`streak`·`month`·`memory`), `size`(`small`·`row`·`medium`·`large`, `row`는 안드로이드 4×1). 지난번에 없던 종류와 크기가 있으면 앱을 열 때 한 번(스펙 024 FR-033) |
| `widget_opened` | `widget`, `size`. 위젯으로 앱을 열 때마다. 누른 기분, 열린 일기, 날짜는 보내지 않는다 |

Crashlytics 사용자 정의 키에는 `migration_step`, `screen`, `recent_screens`만 둔다. 로그(`Log`, `println`, `NSLog`)에 일기 글, 장소, 경로, 기분을 찍지 않는다.

### 현재 설정과 변경을 구분하는 기준

- 이전이 끝나고 저장된 설정과 앱 언어를 모두 읽으면 사용자 속성 12개를 보낸다. 그 뒤에는 바뀐 값만 보낸다. 설정을 읽지 못했을 때 화면에 쓰는 기본값은 제외한다.
- 목록 보기 변경은 설정 화면에서 다른 보기를 선택하고 저장에 성공했을 때만 센다. 첫 실행, 같은 보기 다시 선택, 복원, 저장 실패는 제외한다.
- 팁과 홈 카드는 화면 안에 일부라도 들어오면 앱을 실행한 뒤 종류별로 한 번만 `shown`을 보낸다. 화면을 다시 그리거나 탭을 오가도 더 세지 않는다.
- 버튼을 누를 때마다 반응을 기록한다. 자동으로 사라지면 `dismiss`를 보내지 않는다. 버튼을 누른 뒤 실제 백업 연결, 업데이트, 의견 제출이 성공했는지는 이 값으로 알 수 없다. 백업 연결의 결과는 `backup_connect`로 본다(2.8.1 다음 버전부터).
- 설정의 버전 확인과 설문 열기는 홈 카드 반응에서 제외한다. 새 기능 안내 시트는 기존 `feature_intro`를 그대로 쓴다.

| GA4 사용자 측정기준 | 사용자 속성 | 값 |
| --- | --- | --- |
| 현재 목록 보기 | `pref_list_style` | `feed`·`card`·`photo_grid` |
| 현재 목록 미리보기 길이 | `pref_preview_length` | `three`·`five`·`full` |
| 목록 서식 표시 설정 | `pref_list_formatting` | 켜짐 여부 |
| 현재 글꼴 | `pref_font` | 현재 앱 언어에서 선택한 `DiaryFont` ID |
| 현재 본문 글자 크기 | `pref_text_size` | `BodyTextSize` ID |
| 현재 기분 테마 | `pref_mood_theme` | `MoodTheme` ID. 기분 기록과 얼굴 세부 설정 제외 |
| 현재 화면 모드 | `pref_theme_mode` | `system`·`light`·`dark` |
| 현재 테마 색 | `pref_theme_color` | `ThemeColor` ID. 직접 고른 색은 `custom` |
| 날씨 자동 입력 설정 | `pref_auto_weather` | 켜짐 여부 |
| 장소 자동 입력 설정 | `pref_auto_place` | 켜짐 여부 |
| 일기 쓰기 알림 설정 | `pref_reminder` | 켜짐 여부 |
| 연속 기록 알림 설정 | `pref_streak_reminder` | 켜짐 여부 |

켜짐 여부는 `true`·`false`로 보낸다. 선택한 설정을 집계하므로 권한이나 요금제, 글꼴 다운로드 상태에 따라 실제 표시와 다를 수 있다.
알림 시각, 위치, 일기 내용, 사진, 파일 경로, 계정 정보는 보내지 않는다. 사용자 속성은 Crashlytics에 남기지 않는다.

### GA4에서 확인하는 법

- **카드 수요**는 탐색에서 ‘현재 목록 보기’를 행에, ‘활성 사용자’를 값에 둔다. 새 버전 사용자 중 설정값이 있는 사람을 기준으로 본다. `(not set)`을 피드로 세지 않는다. 이 값은 조회 시점의 전체 설치 기기 수와 다르다.
- **보기 전환**은 `list_style_changed`의 ‘변경 전 목록 보기’(`from_style`)와 ‘변경 후 목록 보기’(`to_style`)로 나눠 본다.
- **안내 효과**는 유입경로 탐색에서 `context_tip`의 ‘상황별 도움말 종류’(`tip`)를 `home_list_style`로 좁힌다. ‘안내 반응’(`action`)이 `shown`인 사용자 중 `click`을 거쳐 `list_style_changed`에서 `card`나 `photo_grid`를 선택한 사용자의 비율을 본다. 각 단계 사이에 다른 이벤트를 허용한다.
- 다른 도움말도 `tip`별로 본다. 홈 카드는 이벤트 이름, 새 기능 안내는 ‘새 기능 안내 종류’(`intro`)별로 나눠서 `action`을 비교한다. 누를 버튼이 없는 팁은 노출과 닫기만 센다.

근거는 Firebase의 [Android 사용자 속성](https://firebase.google.com/docs/analytics/android/user-properties)과 [iOS 사용자 속성](https://firebase.google.com/docs/analytics/ios/user-properties), GA4의 [사용자 범위](https://support.google.com/analytics/answer/14239618?hl=ko)와 [이벤트 범위](https://support.google.com/analytics/answer/14239696?hl=ko) 맞춤 측정기준이다.

## 빌드 검사

| 작업 | 막는 것 |
| --- | --- |
| `designTokenCheck` | `shared/feature/**`, `shared/app/**`의 Kotlin에서 `Color(0x`, 숫자 `.dp`·`.sp`, `RoundedCornerShape(숫자`, `MaterialTheme.colorScheme`, `MaterialTheme.typography`, `Text("`(미리보기 파일 제외) |
| `spotlessCheck` | ktlint 형식 |
| `.githooks/commit-msg` | `CLAUDE.md` 커밋 규칙에 맞지 않는 첫 줄 |
