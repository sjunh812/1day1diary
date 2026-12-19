# 개발자 모드 구현 계획

설정의 개발자 모드를 두 플랫폼에서 같은 모습으로 연다. 검색과 분류, 미리보기 조건은 공통 Compose 화면이 맡고, 실제 시험 도구는 각 개발 빌드가 제공한다.

## 구조와 경계

- shared/app의 SettingsEntries.kt에서 플랫폼별 등록 여부로 진입을 제한한다. Android는 DebugApplication.kt에서 DevMenu를 등록하고, iOS는 IosStartup.kt에서 개발 빌드일 때만 DeveloperTools를 등록한다. 출시 빌드에서는 외부 진입점도 두지 않는다.
- ScreenCatalogActivity.kt의 예시 데이터를 공통 미리보기로 분리한다. Android의 기존 명령 이름을 유지한다. 실제 설정과 기기 사진을 사용하는 명령은 안전한 예시 목록에 섞지 않는다.
- OnboardingScreen.kt의 장 목록을 재사용한다. 시작 장과 넓은 화면 소개 여부를 지정하고 실제 앱의 기본값은 유지한다. 미리보기는 앱에서 사용 중인 테마를 따른다.
- Android의 DevModeActivity.kt는 시험 도구를 제공한다. iOS는 IosDebugPlan.kt, IosDebugUpdate.kt의 실행 인자를 유지한다. 스토어와 알림은 각 플랫폼이 지원하는 기능만 연결한다.

## 헌법 점검

I·II 예시 자료만 쓴다. 초기화와 견본 생성은 확인 뒤에만 실행한다. III·IV 광고와 무료 기능, 서버, 의존성 변경은 없다. V·VI 기존 설정 행과 검색 칸을 쓰고 휴대폰과 넓은 화면, 양쪽 개발 빌드를 확인한다. VII 근거는 research.md에 기록했다.
