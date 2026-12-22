# 곧 받을 배지 작업 순서

공통 준비 뒤 US1과 US2는 각각 검증할 수 있다. 마지막에 통합한다.

- [x] T001 Figma 프로토타입 · 곧 받을 배지 제작과 사용자 확정 기록 specs/023-nearby-badges/prototype.md
- [x] T002 Figma 화면 · 홈 상태와 배지 모음 상태, 배지 상세 상태를 확정하고 specs/023-nearby-badges/design-review.md에 점검 결과 기록
- [x] T003 [P] 후보 선정과 단계 경계 시험 shared/core/model/src/commonTest/kotlin/org/sjhstudio/diary/core/model/badge/BadgeBookTest.kt
- [x] T004 후보 계산 shared/core/model/src/commonMain/kotlin/org/sjhstudio/diary/core/model/badge/BadgeBook.kt
- [x] T005 [P] [US1] 기기 이력과 시간 경계 시험 shared/core/datastore/src/commonTest/kotlin/org/sjhstudio/diary/core/datastore/BadgeStoreTest.kt
- [x] T006 [US1] 이력 저장 shared/core/datastore/src/commonMain/kotlin/org/sjhstudio/diary/core/datastore/BadgeStore.kt
- [x] T007 [US1] 성공한 작업과 진행 비교 shared/core/data/src/commonMain/kotlin/org/sjhstudio/diary/core/data/badge/DefaultBadgeRepository.kt 및 shared/app/src/commonMain/kotlin/org/sjhstudio/diary/app/scaffold/AppShellViewModel.kt
- [x] T008 [US1] 표시 우선순위·닫기·상세 연결 shared/app/src/commonMain/kotlin/org/sjhstudio/diary/app/scaffold/AppScaffold.kt 및 shared/feature/home/src/commonMain/kotlin/org/sjhstudio/diary/feature/home/HomeScreen.kt
- [x] T009 [P] [US2] 모음 순서와 접근성 시험 shared/feature/badge/src/iosTest/kotlin/org/sjhstudio/diary/feature/badge/BadgeGridUiTest.kt
- [x] T010 [P] [US2] 안내 카드와 바텀시트와 상세 진행 확인 shared/feature/badge/src/commonMain/kotlin/org/sjhstudio/diary/feature/badge/BadgesScreen.kt 및 shared/feature/badge/src/commonMain/kotlin/org/sjhstudio/diary/feature/badge/BadgeDetailScreen.kt
- [x] T011 9개 언어와 미리보기, 양쪽 기기, 백업 왕복, 전체 검사와 리뷰(미확인 환경은 확인 기록 참고) specs/023-nearby-badges/quickstart.md
- [x] T012 [P] 기기 검증 준비 및 023 시나리오 확인 specs/023-nearby-badges/quickstart.md
- [x] T013 [P] [US1] 홈 안내 카드와 번역 shared/feature/home/src/commonMain/kotlin/org/sjhstudio/diary/feature/home/HomeBadgeHint.kt
