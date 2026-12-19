import XCTest

final class DeveloperFlow: DeviceTestCase {
    func testOnboardingPreview() {
        app.launchArguments += ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR"]
        app.launch()
        sleep(4)
        shot("launch")
        tapIfExists("건너뛰기")
        handleSystemAlert(timeout: 2)
        guard tap("설정") else { return }
        app.swipeUp()
        if !element("개발자 모드").waitForExistence(timeout: 1) { app.swipeUp() }
        sleep(1)
        shot("settings")
        guard tap("개발자 모드") else { return }
        sleep(1)
        shot("developer")
        guard tap("온보딩"), tap("기록 이전"), tap("넓은 화면") else { return }
        sleep(1)
        shot("pages")
        guard tap("날씨와 장소") else { return }
        sleep(2)
        shot("page")
        guard tap("건너뛰기") else { return }
        XCTAssertTrue(element("처음부터 보기").waitForExistence(timeout: 5))
    }
}
