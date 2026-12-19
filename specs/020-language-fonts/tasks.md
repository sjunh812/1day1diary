# 언어별 글꼴 작업

## 준비

- [x] T001 기획, 백업 계약과 검증 절차를 specs/020-language-fonts에 기록한다.
- [x] T002 Figma 프로토타입 · 시안 / 프로토타입 · 언어별 글꼴을 만들고 사용자 확정을 기록한다.
- [x] T003 Figma 화면 / 06 · 설정 / 글꼴 (G1)과 글꼴 상태, 디자인 시스템을 갱신하고 design-review.md에 비교 결과를 남긴다. T002 확정 뒤 진행한다.

## US1 언어별 선택

- [x] T004 [US1] shared/core/model의 DiaryFont.kt와 같은 모듈의 StoredIdsTest.kt에서 언어별 목록과 기본값을 검증한다.
- [x] T005 [P] [US1] shared/feature/settings의 FontLabels.kt, FontSettingsScreen.kt와 미리보기, 9개 언어 문구를 갱신한다. shared/core/ui의 DiaryBodyText.kt와 디자인 시스템의 DiaryTypeface.kt에서 크기와 기준선을 맞춘다.
- [x] T006 [US1] shared/app과 shared/core/export에서 적용 글꼴을 일치시키고 PDF와 라이선스 예외를 시험한다.

## US2 선택한 글꼴 받기

- [x] T007 [P] [US2] fonts/, settings.gradle.kts, iosApp/project.yml에 신규 30종과 저작권을 등록하고 프로젝트를 다시 생성한다. shared/feature/settings의 LicensesScreen.kt를 확인한다.
- [x] T008 [US2] shared/feature/settings의 FontSettingsViewModelTest.kt와 shared/app의 ChosenFontDownloadTest.kt로 지연 완료·오프라인·복원 시 요청을 검증하고 해당 구현을 고친다.
- [ ] T009 [US2] 출시 빌드에서 원본 미포함과 실제 스토어 받기를 확인하고 quickstart.md에 결과를 기록한다.

## US3 선택 보존

- [x] T010 [P] [US3] shared/core/datastore의 SettingsStore.kt에 언어별 선택을 보존하고 1.7.4 키 이전을 검증한다.
- [x] T011 [P] [US3] shared/core/backup의 ManifestCodecTest.kt와 shared/app의 BackupSettingsBridgeTest.kt에 옛 백업과 복수 언어 왕복 시험을 추가한 뒤 ManifestCodec.kt, BackupSettingsBridge.kt와 롤백을 갱신한다.
- [x] T012 [US3] docs/backup.md에 따라 두 기기에서 복원, 중단 및 재시도, 전체 사진 해시를 확인한다.

## US4 소개 문구

- [x] T013 [US4] docs/store/listing.md의 18개 설명, site/_data/i18n.yml과 site/llms.txt에서 글꼴 수를 제거한다.
- [ ] T014 [US4] 스크린샷·스토어 문구와 앱 내 표시를 출시 전에 대조한다.

## 마무리

- [ ] T015 양쪽 플랫폼 화면, 백업 왕복, CI 검사, 셀프 리뷰 후 PR을 올린다.

T003 이후 T004와 T007을 시작할 수 있다. T004의 식별자가 정해지면 T010을 진행한다. T005~T008과 T010~T011을 합쳐 T009·T012·T014를 검증한다.
