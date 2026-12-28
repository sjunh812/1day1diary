# 계획: 홈 화면 위젯

**스펙**: [spec.md](spec.md) · **브랜치**: `feat/home-widgets` · **작성**: 2026-12-28

## 요약

위젯에 보일 숫자와 문구를 공유 Kotlin에서 날짜별로 모두 정하고, 안드로이드는 Glance로 바로 그린다. 아이폰은 앱이 App Group에 쓴 요약을 WidgetKit이 읽어 그린다. 위젯은 일기를 읽기만 하고, 일기 DB와 백업 형식은 그대로다. 위젯을 누르면 잠금과 이전을 거쳐 쓰기, 상세, 캘린더로 간다.

## 기술 맥락

`CLAUDE.md` 아키텍처 그대로다. 새 라이브러리는 Glance 1.2.0 하나이고 Apache 2.0이다. 아이폰 확장은 시스템 프레임워크만 쓴다. 까닭은 [research.md](research.md)에 있다.

## 코드 자리

| 자리 | 무엇 |
| --- | --- |
| 새 모듈 `shared/core/widget` | `WidgetDay`·`WidgetLook`, 날짜별로 만드는 `WidgetDayBuilder`(순수 함수), 저장소를 읽는 `WidgetRepository`, 바뀌면 다시 만드는 `WidgetUpdater`, 플랫폼 쪽 `WidgetHost`(다시 그리기, 놓인 위젯 묻기). 문구 9개 언어 |
| `shared/core/widget/src/commonMain` | `WidgetSnapshotWriter`(요약, 그림, 사진 쓰기와 지우기) |
| `shared/core/ui/.../MoodFaceBitmaps.kt`(새 파일) | 얼굴을 화면 없이 비트맵으로 그리기 |
| `shared/core/database/.../EntryDao.kt` | 떨어진 날 여럿의 기분을 읽는 `dayMoodsOn`. 글은 있던 `previewTexts`로 읽어 스키마는 그대로다 |
| `shared/core/platform/.../AppFiles.kt` | 아이폰 App Group의 위젯 폴더. 안드로이드는 null |
| `shared/core/platform/.../AnalyticsEvents.kt` | `widget_placed`, `widget_opened`, `WidgetSettingsKey` |
| `shared/core/model/.../Welcome.kt` | `FeatureIntro.WIDGETS` |
| `shared/core/data/.../FeatureIntros.kt` | 위젯을 이미 놓았으면 안내를 건너뜀 |
| `shared/app/.../navigation/AppLaunch.kt` | `LaunchRequest`와 갈 곳 정하기 |
| `shared/app/.../navigation/ScreenKeys.kt` | `WidgetSettingsKey`, `WriteKey.mood` |
| `shared/feature/write` | `WriteTarget.New.mood`, 손대지 않은 담긴 기분은 초안으로 남기지 않기 |
| `shared/feature/settings` | "화면" 묶음의 "위젯" 줄, `SettingsPane.WIDGETS`, 새 `WidgetSettingsScreen.kt`, 추가하는 방법 시트 |
| `shared/feature/welcome/.../FeatureIntroSheet.kt` | 위젯 안내의 그림과 문구 |
| `composeApp/src/main/.../widget/`(새 폴더) | Glance 위젯 넷과 수신기, 자정 예약, 홈 화면에 추가 |
| `composeApp/src/main/res/xml`, `xml-v36` | 위젯 정보 열 개(종류마다 2×2와 4×2, 오늘 4×1, 이번 달 4×4) |
| `composeApp/.../MainActivity.kt` | 위젯 인텐트 받기 |
| `iosApp/DiaryWidgets/`(새 폴더) | 위젯 묶음, 타임라인, 네 화면, 언어 파일 |
| `iosApp/project.yml`, 엔타이틀먼트 둘 | 확장 타깃과 App Group |
| `iosApp/iosApp/iOSApp.swift` | 위젯 주소 받기, 다시 그리기 다리 |
| `.github/workflows/release.yml` | 프로필 둘로 서명 |
| `docs/` | 헌법과 `CLAUDE.md`(원칙 II 예외, 위젯 줄), `DECISIONS.md`, `design.md`(위젯 규격), `release.md`(비밀값), 스펙 001 통계 표, 스펙 004의 위젯 팁 줄 |

## Constitution Check

| 원칙 | 지키는 자리 |
| --- | --- |
| I 기록 | 읽기만 한다. DB 파일을 옮기지 않고 스키마와 백업 형식을 바꾸지 않는다. 위젯이 실패해도 저장 결과는 그대로다(FR-022) |
| II 개인정보 | 기기 안에서만 돈다. 앱 잠금이면 만들 때부터 뺀다. 통계는 종류와 크기만. 지난 오늘 위젯에 글과 사진이 보이는 것은 새 예외라 헌법과 `CLAUDE.md`를 함께 고쳤다(사용자 결정 2026-12-28) |
| III 무료·광고 | 네 가지 모두 무료. 새 광고 자리 없음 |
| IV 서버 | 없음 |
| V 심플 | 앱의 색, 간격, 얼굴을 그대로 쓴다. 시스템 글꼴만 다르다 |
| VI 기기 | 두 운영체제가 같은 계산을 쓴다. 태블릿과 iPad 크기를 함께 본다 |
| VII 근거 | 다른 앱 23개를 직접 봤고 플랫폼 문서를 확인했다 |

판정: 걸리는 원칙이 없다. 원칙 II의 예외는 2026-12-28에 헌법에 적었다. 개발은 프로토타입을 확정한 뒤에 한다.

## 시험

- **공유 코드**(`commonTest`): 연속 0·2·3일째, 오늘 씀·안 씀, 월말과 월초, 2월 29일, 하루 여러 편, 기분 없는 일기, 앞날 일기, 휴지통, 앱 잠금 때 기분·글·사진 0건, 30일 뒤까지 날마다 앱과 같은 값, 시간대 바뀜.
- **요청**: 오늘 일기 있음·없음, 지운 일기, 쓰는 중, 초안 있음, 잠금과 이전 앞에서 기다리기, 최근 앱에서 다시 열기.
- **아이폰 파일**: 쓰다 멈춤, 공간 부족, 잠금을 켤 때 지우기, 백업 제외. 확장이 읽는 쪽은 실기기 시험 `WidgetFlow`로 본다.
- **화면**: 위젯마다 크기 × 라이트·다크 × 상태, 9개 언어, 글자 200%, 색조·투명 모드.
- **기기**: 에뮬레이터 두 대(폰, 태블릿)와 시뮬레이터 두 대(iPhone, iPad). S25와 iPhone에서 자정, 재부팅, 저장 뒤 갱신 시간.
- **속도**: 일기 3,000편에서 저장과 앱 시작을 앞뒤로 잰다(SC-005).

## 차례

만들기 쉬운 순서가 아니라 위험한 순서로 한다. 아이폰 서명과 App Group, 안드로이드 Glance 시작을 가장 먼저 확인하고, 그다음 공유 계산, 위젯 네 가지, 앱 안 화면이다. 일정이 밀리면 지난 오늘, 이번 달(중) 순서로 뺀다.
