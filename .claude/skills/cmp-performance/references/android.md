# Android 실기기

## 설치 전에

1. `adb devices -l`로 갤럭시 S25를 확인하고 이후 모든 명령에 `-s "$serial"`을 붙인다. 다른 세션이 쓰는 기기, 에뮬레이터와 울트라는 제외한다.
2. 설치된 앱의 버전, 서명, 개발 빌드 여부와 원래 APK를 확인한다. 사용자 기기에서 처음 덮어 설치할 대상은 메모리 규칙대로 `DEBUGGABLE`인 앱만 허용한다. 서명이 맞고 원상복구가 가능할 때만 `adb -s "$serial" install -r`로 측정용 앱과 시험 APK를 각각 설치한다. 이후 교체는 이번에 설치한 동일 서명의 시험 빌드끼리만 한다. 스토어 앱을 지우거나 서명 오류를 우회하지 않는다.
3. **Android 13 이하에서는 컴파일 상태 초기화가 앱 삭제와 재설치를 일으킬 수 있다.** 이 프로젝트의 시작·쓰기 벤치마크는 API 34 이상에서만 쓴다. 이전 버전은 `CompilationMode.Ignore()`를 쓰는 경로만 검토한다. 일반 기기에서 `connected*AndroidTest`, `generateBaselineProfile`, 이전 시험용 스크립트를 실행하지 않는다.

## 측정

같은 설정으로 A와 B를 빌드한다. `benchmarkRelease`는 축소·최적화한 앱에 시험 광고와 측정용 설정을 쓴다. 측정 대상 APK에서 디버깅이 꺼졌는지, R8 최적화와 Baseline Profile 조건이 같은지 확인한다. 원래 출시판과의 차이를 기록한다.

```sh
adb -s "$serial" shell getprop ro.product.model
adb -s "$serial" shell getprop ro.build.version.sdk
adb -s "$serial" shell dumpsys package org.sjhstudio.diary | grep -E 'versionCode=|versionName=|flags='
~/.local/bin/build-care run ./gradlew :composeApp:assembleBenchmarkRelease :benchmarks:assembleBenchmarkRelease
```

`benchmarks/src/main/kotlin/org/sjhstudio/diary/benchmarks/`에서 시험 조건을 확인한다. 한 번에 한 메서드만 지정한다.

| 동작 | 시험 | 해석 |
| --- | --- | --- |
| 앱 시작 | `StartupBenchmark#coldStartupWithProfile` 또는 `#coldStartupWithoutProfile`, 각 10회 | 첫 프레임과 `timeToFullDisplayMs` 중앙값을 따로 본다. 홈의 `ReportDrawnWhen`은 첫 목록 로딩이 끝나면 호출된다. 오류·빈 목록과 정상 홈을 섞지 않는다. |
| 홈 스크롤 | `ScrollBenchmark#homeList`, 5회 | 실제로 목록이 양방향으로 움직이는지, 사진 비율과 이동 거리가 같은지 확인한다. |
| 쓰기 첫 진입 | `WriteOpenBenchmark#baselineProfile` 또는 `#noPrecompile`, 각 10회 | 임시 저장본이 없는 시험 환경에서만 실행한다. 이 시험은 편집기가 뜨는 동안의 프레임을 잰다. 탭부터 입력까지의 시간은 별도로 잰다. |

아래는 사전 확인과 설치를 마친 뒤 실행하는 예다. 벤치마크가 앱 프로세스를 종료할 수 있으므로 진행 중인 편집이 없어야 한다. 스크롤 시험은 달력 탭이 보이면 가장 긴 스크롤 영역을 고른다. 한국어·영어·일본어 중 하나로 설정하고 홈 탭 선택, 첫 행과 실제로 움직이는 영역을 따로 확인한다. 다른 목록을 넘긴 회차는 버린다.

```sh
case_name='ScrollBenchmark#homeList'
adb -s "$serial" shell am instrument -w \
  -e class "org.sjhstudio.diary.benchmarks.$case_name" \
  org.sjhstudio.diary.benchmarks/androidx.test.runner.AndroidJUnitRunner
```

성공한 시험 수와 출력 경로를 확인한다. 다음 실행이 JSON을 덮어쓰므로 매회 새 `*-benchmarkData.json`과 해당 Perfetto 추적 파일을 `adb -s "$serial" pull`로 즉시 가져온다. 실패·건너뜀·이전 결과는 제외한다. 측정 경고를 억지로 끄지 않는다.

## Android 공식 스킬로 원인 추적

Claude Code는 `~/.claude/skills`, Codex는 `~/.codex/skills`에서 필요한 스킬의 `SKILL.md`를 읽는다. 이미 얻은 추적 파일부터 사용한다. 기본 대상은 `org.sjhstudio.diary`다.

1. **추가 계측**이 필요하면 `android-profiler`의 `references/env_setup.md`에 따라 `SKILL_ROOT`를 지정한다. 기록은 `recording/recording_orchestrator.md`, 분석은 `analysis/analysis_orchestrator.md`에서 증상에 맞는 절차를 찾는다. 시스템 추적, CPU 호출 스택, 메모리 할당 분석은 목적별로 나눠 실행한다. 개인 자료가 있는 기기에서는 힙 덤프를 뜨지 않는다.
2. **Perfetto 추적 파일**은 `perfetto-trace-analysis`를 참고한다. 전체 지표에서 문제가 생긴 프레임까지 좁힌다. 해당 구간의 `thread_state`에서 실행 중(Running), CPU 배정 대기(Runnable), 차단 상태를 구분한다. 대기가 길면 잠금을 쥔 스레드나 Binder 응답, 디스크 작업까지 따라간다. 확인한 시각·스레드·구간과 근거를 로컬에 기록한다.
3. **추가 쿼리**는 `perfetto-sql`의 표준 라이브러리에서 스키마를 확인한 뒤 로컬에서 실행한다. `upid`·`utid`로 연결하고 분석 범위와 겹치는 구간만 집계한다. 끝나지 않은 구간(`dur = -1`)은 추적 종료 시각까지로 계산한다. 중첩된 구간에서 같은 시간을 두 번 더하지 않는다.

도구가 대상 기기를 한 대로 한정할 수 없거나 원본 자료를 외부에 보내야 한다면 그 방법은 쓰지 않는다. 설치된 스킬의 예제도 이 프로젝트의 실기기·개인정보·기존 동작 보존 기준을 지켜야 한다.

## 원인 구분

- `frameOverrunMs`의 P95·P99와 양수인 프레임 비율을 본다. 음수는 마감까지 남은 여유다. 고정 16ms로 판정하지 않는다. `frameDurationCpuMs`와 실제 프레임 수를 같이 확인한다. 커서만 깜빡이는 대기 구간은 따로 잰다.
- Perfetto의 FrameTimeline에서 지연된 프레임을 고른 뒤 UI 스레드, RenderThread, GPU 완료 시각과 스케줄링을 맞춰본다. CPU 실행 시간과 잠금·디스크·다른 스레드를 기다린 시간을 구분한다. Compose 추적이나 StrictMode는 원인을 찾을 때만 사용한다.
- 시작 경로가 바뀌면 `/release-prep`의 프로필 생성 절차를 별도로 검토한다. 생성용 기기의 값은 성능 판정에서 제외한다. 같은 프로필 조건으로 코드를 비교하고 프로필 자체의 효과는 별도로 잰다.

[Android 측정 지표](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics) · [컴파일 모드](https://developer.android.com/reference/androidx/benchmark/macro/CompilationMode) · [Compose 추적](https://developer.android.com/develop/ui/compose/tooling/tracing)
