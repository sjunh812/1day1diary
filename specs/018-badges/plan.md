# 계획: 배지 모으기

**스펙**: [spec.md](spec.md) · **브랜치**: `feat/badges` · **작성**: 2026-12-13

## 요약

일기·설정·몇 가지 동작 기록에서 배지 61개의 조건을 순수 함수로 판정하고, 받은 배지를 기기 저장소에 남긴다. 저장 뒤에는 전면 광고 → (기념일과 합친) 배지 카드 순서로 보이고, 돌아보기 탭 점과 두 줄 카드, 배지 모음·상세, 공유를 더한다. 일기 DB는 바꾸지 않는다. 받은 배지는 백업 매니페스트의 선택 필드로 넣고 복원은 합친다. 새 라이브러리는 없다.

## 기술 맥락

CLAUDE.md 아키텍처 그대로(Compose Multiplatform, Room 3, DataStore, Koin, Navigation 3). 판정은 `shared/core/model`의 순수 함수(입력: 일기 요약 목록 + 동작 진행), 저장소는 `shared/core/data`, 받은 배지와 동작 진행은 새 DataStore 파일. 연속 계산은 `Streak.of`를 그대로 쓴다. 공유는 스펙 016 공유 화면과 `ShareRewardAds`를 그대로 쓴다. 배지 그림은 Compose 리소스 PNG(`shared/core/ui`).

## 코드 자리

| 자리 | 무엇 |
| --- | --- |
| `shared/core/model/` 새 `badge/Badge.kt`, `BadgeRules.kt` | 배지 목록(id, 묶음, 단계, 숨김, 기간 한정), 판정 순수 함수 `BadgeRules.evaluate(entries, progress, zone, region)` |
| `shared/core/database/.../EntryDao.kt` | 배지 판정용 요약 흐름(날짜, 저장 시각, 날씨, 장소 이름, 즐겨찾기, 기분, 글자 수·이모지·느낌표·형광펜 여부는 본문에서 계산, 사진 수). 휴지통 제외 |
| `shared/core/datastore/` 새 `BadgeStore.kt` (`badges.preferences_pb`) | 받은 배지 목록(JSON), 새 배지 id, 동작 진행(탐정 날, 고른 테마 색, 수정 저장 수, 여권 나라), 소급 끝남 표시 |
| `shared/core/data/` 새 `badge/BadgeRepository.kt` | 다시 셈(저장·삭제·복원·자정), 새로 받은 배지 돌려주기, 새 점 지우기, 소급, 백업용 내보내기·합치기 |
| `shared/core/backup/.../ManifestCodec.kt` | `Manifest.badges: List<ManifestBadge>?` 선택 필드. 버전 그대로(`ignoreUnknownKeys`) |
| `shared/app/.../backup/BackupSettingsBridge.kt` 또는 새 `BackupBadgeBridge.kt` | 백업 때 넣고 복원 때 합치기(합집합, 받은 날은 이른 쪽) |
| `shared/app/.../scaffold/AppShellViewModel.kt`, `StreakNewsTurn.kt` | `afterAdTurn`에서 기념일 카드를 닫은 뒤 배지 카드를 차례로. 저장 밖 배지는 `DiaryToastState` 토스트 |
| `shared/core/designsystem/.../DiaryNavigation.kt` | `DiaryNavItem.dot` 새 필드, 바·레일 `NavCell`에 점 |
| `shared/feature/insight/InsightScreen.kt` | 제목 아래 두 줄 배지 카드 자리(`badgeSlot`) |
| `shared/feature/` 새 `badge/` 모듈 | 배지 모음(묶음 격자, 계절과 기록 묶음 사이 `adSlot`), 배지 상세, 받는 카드, 화면 모델 |
| `shared/feature/home/StreakShareViewModel.kt` → 새 공용 `ShareRewardFlow` | 광고 보고 공유하는 단계만 꺼내 연속 기록과 배지 공유 화면 모델이 같이 씀. 배지 공유 화면은 `feature/badge`에 따로(research R6) |
| `shared/core/model/Welcome.kt` | `FeatureIntro.BADGES` |
| `shared/core/platform/AnalyticsEvents.kt` | 새 화면 키 `BadgesKey`, `BadgeDetailKey`. 배지 이벤트는 id만(research R8) |
| `shared/core/platform/PlaceFinder.kt` 부르는 곳 | 장소를 가져올 때 받은 `countryCode`를 `BadgeStore` 여권 진행에 넘김 |
| `shared/feature/search`, `shared/feature/settings` | 검색에서 연 일기, 무료 테마 색 고름을 `BadgeRepository`에 알림 |
| 문자열 | 각 모듈 `values*/strings.xml` 아홉 언어 |
| `docs/` | `backup.md`(배지 필드), `business.md`(광고 자리·공유 보상형), `design.md`(새 배지 점, 배지 부품), 헌법 II 예외, `DECISIONS.md` |

## Constitution Check

| 원칙 | 지키는 자리 |
| --- | --- |
| I 기록 | 일기 DB 그대로. 받은 배지는 사라지지 않고 백업에 들어가며 복원은 합치기. `/backup-roundtrip`로 왕복 확인 |
| II 개인정보 | 판정은 기기 안. 본문은 세기만 하고 남기지 않음. 나라 코드는 진행 표시(배지 받음)만, 좌표 남기지 않음. 공유 이미지는 배지 그림·이름·받은 날만(헌법 예외 더함). 분석은 배지 id만 |
| III 무료·광고 | 모두 무료로 받음. 새 광고 자리는 배지 모음의 계절과 기록 묶음 사이 하나(사용자 결정). 상세·작성·받는 카드·배지 상세에 광고 없음 |
| IV 서버 | 없음 |
| V 심플 | 홈 그대로, 기존 시트·토스트·카드 부품, 점 색은 테마 색 |
| VI 기기 | 폰·태블릿(레일 점), Android·iOS 같은 판정 함수 |

판정: 위반 없음. 새 광고 자리와 공유 예외는 사용자가 정했고 문서를 같은 커밋에서 고친다.

## 열린 결정

[research.md](research.md)에 까닭과 함께 둔다. 디자인 단계로 넘기는 것: 카드·모음 세부, 문구, 애매한 배지 다시 그리기.

## 시험

- `commonTest`: 배지마다 받음·안 받음 경계, 시간대·자정·`createdAt` 기준, 휴지통·지운 일기, 받은 배지 유지, 단계 오름, 소급 받은 날, 남반구 계절, 백업 합치기(합집합·이른 날), 옛 매니페스트 읽기, 새 매니페스트를 옛 형식 파서로 읽기, 저장 뒤 순서(광고·리뷰·기념일 → 배지 차례).
- `iosTest`: 모음 격자 큰 글자, 숨은 배지 물음표, 카드 1개·3개·7개, 동작 줄이기.
- 기기: 일기 3,000편 소급 시간, 업데이트 뒤 첫 실행(안내 시트 → 점), 복원 왕복(`/backup-roundtrip`).
