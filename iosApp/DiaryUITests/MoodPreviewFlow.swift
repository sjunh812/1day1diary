import XCTest

/** 새 시뮬레이터에서 미리보기와 적용, 사용 중, Plus 안내 확인 */
final class MoodPreviewFlow: DeviceTestCase {
    func testMoodThemePreview() throws {
        #if targetEnvironment(simulator)
        app.launchArguments = ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-diaryPlan", "FREE"]
        app.launch()
        handleSystemAlert(timeout: 2)
        tapIfExists("건너뛰기", timeout: 5)
        tapIfExists("닫기")
        tap("설정")
        tapRow("기분 테마")
        tap("도형")
        XCTAssertTrue(element("적용하기").waitForExistence(timeout: 5))
        shot("apply")
        tap("닫기")
        tap("기본")
        XCTAssertTrue(element("사용 중").waitForExistence(timeout: 5))
        tap("닫기")
        tap("도형")
        tap("적용하기")
        XCTAssertTrue(contains("스티커 효과").waitForExistence(timeout: 5))
        tap("도형")
        XCTAssertTrue(element("사용 중").waitForExistence(timeout: 5))
        shot("current")
        tap("닫기")
        tap("클레이 얼굴, Plus")
        XCTAssertTrue(element("Plus 알아보기").waitForExistence(timeout: 5))
        shot("locked")
        tap("닫기")
        selectMoodTheme("기본", apply: "적용하기", current: "사용 중", close: "닫기")
        selectMoodTheme("기본", apply: "적용하기", current: "사용 중", close: "닫기")
        #else
        throw XCTSkip("일회용 시뮬레이터 전용")
        #endif
    }
}
