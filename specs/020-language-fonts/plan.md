# 언어별 글꼴 구현 계획

## 요약

설정의 기존 글꼴 화면을 유지한다. 표시 언어로 목록과 선택을 정하고 글꼴 파일은 모든 언어가 공유한다. 스토어에서 받기 전에는 글꼴 이름을 견본으로 보여준다.

## 기술 환경

기존 Kotlin·Compose Multiplatform과 DataStore를 쓴다. Android는 Play Feature Delivery, iOS는 On-Demand Resources를 유지한다. 30개가 늘어 내려받는 글꼴은 36개다. DB와 백업 형식 번호는 유지하고 설정에 선택 항목 하나만 추가한다. 외부 서비스나 권한을 추가하지 않는다.

## Constitution Check

| 원칙 | 설계 전후 확인할 곳 |
|---|---|
| I 기록 보존 | 옛 키와 백업 읽기, 설정 복원 실패와 되돌리기, 사진 해시 비교 |
| II 개인 정보 | 앱 언어만 사용한다. 일기 분석과 외부 전송 없이 기기에서 그린다. |
| III 무료 | 시스템과 41종 모두 무료. 광고와 결제 경로를 건드리지 않는다. |
| IV 비용 | 기존 두 스토어의 배포 경로만 사용한다. |
| V 디자인 | 기존 G1 선택 줄과 미리보기, 받기 진행률, 토스트를 재사용한다. |
| VI 기기 | 폰과 태블릿, 양쪽 OS, 다크 모드, 큰 글자, 혼용 문자 확인 |
| VII 근거 | research.md, 프로토타입 승인, 디자인 점검을 거쳐 구현한다. |

계획과 백업 계약 검토 결과 원칙 예외 없음. 실제 기기와 백업 시험은 구현 후 진행한다.

## 구조

- shared/core/model의 DiaryFont.kt에서 글꼴 식별자와 언어별 목록을 분리한다. shared/core/datastore의 SettingsStore.kt에서 한 번의 쓰기로 언어별 선택과 호환 값을 갱신한다.
- shared/core/designsystem의 DiaryLanguage.kt가 정한 표시 언어로 선택을 읽는다. DiaryTypography.kt, DiaryTypeface.kt와 shared/core/ui의 DiaryBodyText.kt에서 같은 선택을 사용한다. 날짜와 광고에서 공유하는 언어 판별은 바꾸지 않는다.
- shared/feature/settings의 FontSettingsScreen.kt, FontLabels.kt, FontSettingsViewModel.kt에서 언어와 설치 상태를 조합한다. shared/app의 ChosenFontDownload.kt가 다른 언어의 파일을 지우거나 받지 않도록 한다.
- shared/core/backup 및 shared/app의 백업 경계는 contracts/fonts.md를 따른다. 기존 설정의 백업 변경 감지와 롤백도 검증한다.
- specs/020-language-fonts 아래에 조사, 모델, 계약, 수동 시험, 체크리스트와 작업 목록을 둔다.
