# CMP 병목별 확인 방법

가설마다 원인을 확인할 방법과 그 가설이 틀렸다고 볼 조건을 정한다. 예를 들어 홈에서 사진이 있는 줄만 끊기면 같은 위치에서 이미지 디코딩·업로드와 목록 재배치를 나눠 잰다. 원인을 분리하려고 일부 기능을 끈 실험은 개선 결과에 넣지 않는다.

| 증상 | 추적할 코드와 측정 | 바꾸기 전후에 지킬 동작 |
| --- | --- | --- |
| 앱을 켠 뒤 오래 기다림 | `Startup.kt`와 `IosStartup.kt`에서 저장소 준비, 잠금·설정 읽기, Koin 초기화, 글꼴 준비, 첫 목록 표시를 구간별로 잰다. 비동기 작업도 첫 프레임과 자원을 다투는지 본다. | 잠금 전에 일기가 보이거나 기본 테마가 스치지 않아야 한다. 전환 시점이나 준비 신호를 앞당겨 측정을 끝내지 않는다. |
| 스크롤과 탭 전환 | `HomeScreen.kt`, `HomeStyles.kt`, `AppScaffold.kt`에서 composition·layout·draw별 시간과 호출 수를 본다. 자주 변하는 상태를 어디서 읽는지, 목록 키와 `contentType`, 화면을 벗어난 뒤 남은 수집 작업을 추적한다. | 행의 정체성, 선택·스크롤 복원, 애니메이션과 접근성 순서를 유지한다. 항목 수나 미리보기 길이를 줄이지 않는다. |
| 일기가 많을 때 검색·목록이 느림 | `EntryRowPagingSource.kt`에서 DB 조회와 쪽 변환을 따로 잰다. `EntryRows.kt`의 서식 해석, 사진 일괄 조회, 무효화 횟수와 쿼리 수를 본다. 같은 크기의 시험 DB에서 `EXPLAIN QUERY PLAN`으로 스캔·임시 정렬을 확인한다. | 새로고침·취소·재시도, 정렬과 검색 결과, 사진 상태, 페이지 경계의 중복·누락을 확인한다. |
| 입력이 늦거나 키보드가 끊김 | `DiaryRichEditor.kt`, `WriteEditor.kt`, `WriteViewModel.kt`에서 글자 입력부터 표시, HTML 변환, 임시 저장 시작과 완료를 나눠 잰다. 긴 글과 한글 조합 중 할당량을 비교한다. | 커서·선택·서식·붙여넣기와 저장 시점, 복귀 후 마지막 입력을 확인한다. 쓰기를 취소하거나 임시 저장 간격을 늘리지 않는다. |
| 사진을 열면 버벅이거나 메모리가 늘어남 | `DiaryPhotoCell.kt`에서 실제 이미지 요청을 따라간다. 플랫폼별 디코딩, 메모리 복사와 GPU 업로드, 캐시 적중 여부를 구분한다. 같은 사진을 열고 닫으며 최댓값과 닫은 뒤 남는 양을 다시 잰다. | 원본·확대 화질과 방향, 자르기, 사진 순서, 삭제·복원 후 캐시 갱신을 확인한다. 원본이나 사용자 자료를 캐시에만 두지 않는다. |

## Compose 코드 점검

Android 공식 스킬 `jetpack-compose-performance`를 읽는다. Claude Code는 `~/.claude/skills`, Codex는 `~/.codex/skills` 아래의 같은 이름 폴더에서 `SKILL.md`를 찾는다. 대상 경로의 컴포저블과 Modifier, 목록 모델을 아래 일곱 항목으로 점검한다. 문제를 보고하거나 고치기 전에 해당 스킬의 `references/`에서 적용 조건과 예외를 확인한다.

| 항목과 참고 파일 | 확인할 비용과 회귀 위험 |
| --- | --- |
| 상태·안정성 `state-and-stability.md` | 같은 상태를 읽은 뒤 다시 써서 다음 프레임을 유발하는지 확인한다. Strong Skipping의 참조 비교와 큰 목록의 구조 비교 비용을 각각 살핀다. |
| 배치 `layouts.md` | 측정한 좌표를 상태에 써서 다시 배치하거나 행마다 하위 구성을 만드는지 본다. 위치를 바꾸면 터치 영역과 읽기 순서가 그대로인지 확인한다. |
| 지연 목록 `lazy-layouts.md` | 행마다 전체 목록을 검색하거나 같은 Flow를 수집하는지, 미리 만든 행이 화면에 보이기 전에 이벤트를 보내는지 본다. |
| 애니메이션 `animation.md` | 위치·투명도 변화가 상위 화면 전체를 매 프레임 다시 그리게 하는지 본다. 전환 취소와 반대 방향 전환까지 비교한다. |
| 부수 효과 `effects-and-threading.md` | 키가 바뀔 때 시작·취소·해제 순서와 횟수, 오래된 콜백 호출을 기록한다. `LaunchedEffect`가 화면을 그린 다음 실행된다고 가정하지 않는다. |
| 그리기 `graphics-performance.md` | 매 프레임 만드는 Path·Brush·이미지 버퍼의 비용을 잰다. 캐시가 크기·배율·테마 변경을 놓치지 않는지 확인한다. |
| 사용자 정의 Modifier `android/develop/ui/compose/custom-modifiers.md` | `Modifier.Node` 재사용 시 값 갱신과 해제, 제스처 취소, 접근성 정보가 유지되는지 확인한다. |

공식 예제를 적용하기 전에 `gradle/libs.versions.toml`과 실제 의존성에서 API와 플랫폼 지원 여부를 확인한다. 예를 들어 Compose 1.13 이상을 전제하는 `computedStateOf`를 이 프로젝트의 1.12 계열에 그대로 넣지 않는다. 공통 코드에는 Android 전용 API를 넣지 않는다.

## 수정 원칙

- 다시 그린 횟수만으로 판단하지 않는다. 값이 필요한 가장 늦은 단계에서 읽어도 의미가 같을 때만 읽는 위치를 옮긴다. `remember`가 의존하는 값이 모두 키에 있는지 확인한다. `derivedStateOf`는 입력보다 결과가 드물게 바뀌고 계산 비용을 줄일 때 검토한다.
- Compose 컴파일러 보고서와 실제 실행 기록을 맞춰본다. 변경 가능한 값을 `@Stable`, `@Immutable` 또는 `compose_compiler_config.conf`로 감춰 갱신을 누락시키지 않는다.
- Flow를 만들고 수집하는 위치와 수명, 방출 횟수, 변환·디스패처 전환 비용을 잰다. 읽기와 쓰기를 구분하고 `launchWrite`의 저장 보장과 실패 전달을 지킨다. 일회성 이벤트를 합치거나 버리지 않는다.
- Android에서만 느리면 ART·프로필·RenderThread를, iOS에서만 느리면 UIKit 연동·Kotlin/Native와 Swift 사이 복사·GC·Metal을 확인한다. 양쪽 모두 느리면 공통 처리 시간을 먼저 잰다. 같은 증상이라도 원인이 같은지 각 기기의 추적으로 확인한다.

[Compose 처리 단계](https://developer.android.com/develop/ui/compose/performance/phases) · [성능 개선 방법](https://developer.android.com/develop/ui/compose/performance/bestpractices) · [안정성 확인](https://developer.android.com/develop/ui/compose/performance/stability/fix)
