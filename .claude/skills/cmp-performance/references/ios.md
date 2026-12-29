# iOS 실기기

`xcrun devicectl list devices`와 `xcrun xctrace list devices`로 iPhone 16 Plus를 확인한다. Xcode 대상에는 실제 UDID를 지정한다. 잠금 해제·신뢰·개발자 모드·UI 자동화와 기존 앱을 보존할 수 있는 서명을 확인한다. 스토어 앱을 임의로 교체하지 않는다.

## XCTest

`iosApp/uitest.yml`과 `iosApp/DiaryUITests`의 진입 경로를 확인한다. 기존 화면 시험의 전체 실행 시간에는 대기와 캡처가 섞인다. 전용 시험이 없으면 분리한 시험용 작업 폴더의 두 빌드에 똑같은 시험을 둔다. 다음은 첫 화면이 뜨고 메인 스레드가 입력을 받을 때까지 재는 예다.

```swift
import XCTest

final class LaunchPerformance: XCTestCase {
    @MainActor
    func testReady() {
        let app = XCUIApplication()
        let options = XCTMeasureOptions()
        options.iterationCount = 10
        measure(metrics: [XCTApplicationLaunchMetric(waitUntilResponsive: true)], options: options) {
            app.launch()
        }
    }
}
```

측정 전에 같은 첫 화면으로 열리는지 확인한다. 첫 실행 안내·잠금·알림 진입을 홈과 섞지 않는다. iOS의 `ReportDrawnWhen`은 아무 일도 하지 않는다. 홈 목록이 실제로 준비된 시각은 별도 구간으로 잰다.

저장소 루트에서 실행한다. `result`는 회차마다 새로운 로컬 `.xcresult` 경로, `json`은 대응하는 JSON 경로다. Xcode와 Kotlin/Native 프레임워크가 모두 Release인지 확인한다. 서명·설정 파일이 없으면 이유를 보고한다. Debug 수치로 대신하지 않는다.

```sh
(cd iosApp && xcodegen generate --spec uitest.yml)
~/.local/bin/build-care run xcodebuild test \
  -project iosApp/iosAppUITest.xcodeproj -scheme DiaryUITests -configuration Release \
  -destination "platform=iOS,id=$udid" -derivedDataPath iosApp/build \
  -only-testing:DiaryUITests/LaunchPerformance/testReady -resultBundlePath "$result"
xcrun xcresulttool get test-results summary --path "$result"
xcrun xcresulttool get test-results metrics --path "$result" > "$json"
```

시험 성공, 실제 실행 횟수와 측정값을 확인한다. 동작별로 시작과 종료를 명시한다. `XCTClockMetric`에 자동화 대기가 섞이면 같은 동작을 앱의 고정된 signpost 구간으로 따로 잰다. 스크롤은 `XCTOSSignpostMetric.scrollingAndDecelerationMetric`이 해당 CMP 화면의 실제 스크롤을 잡는지 확인한다. 값이 없으면 Instruments에서 같은 구간을 직접 잰다. 누락을 0으로 기록하지 않는다.

## Instruments

측정과 분리해서 실행한다. 앱의 PID를 기기에서 확인하고 실제 기기·프로세스만 지정한다. `trace`는 새 `.trace` 경로다.

```sh
xcrun xctrace list templates
xcrun xctrace record --device "$udid" --template 'Time Profiler' \
  --attach "$pid" --time-limit 20s --output "$trace"
```

- 시작은 App Launch, 끊김은 Animation Hitches에서 실제 움직인 구간의 지연 시간과 초당 지연 시간(ms/s)을 확인한다. Time Profiler의 메인 스레드 호출 스택과 대조한다. 같은 빌드의 dSYM으로 심볼을 확인한다.
- 메모리는 Allocations와 Leaks에서 화면 진입 전·최댓값·반복해서 닫은 뒤의 잔류량을 비교한다. Swift/Objective-C 객체의 수명과 Kotlin/Native GC, 이미지·그래픽 메모리를 구분한다.
- GC 중단이 의심될 때만 진단 빌드에 `kotlin.native.binary.enableSafepointSignposts=true`를 적용한다. Instruments에서 `org.kotlinlang.native.runtime`의 `safepoint` 구간과 멈춘 프레임이 겹치는지 본다. 진단 설정을 제거하고 다시 잰다.

[앱 시작 지표](https://developer.apple.com/documentation/xctest/xctapplicationlaunchmetric) · [XCTest로 끊김 측정](https://developer.apple.com/videos/play/wwdc2020/10077/) · [Kotlin/Native 메모리 분석](https://kotlinlang.org/docs/native-memory-manager.html)
