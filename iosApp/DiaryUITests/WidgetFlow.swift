import XCTest

/**
 * 위젯을 놓고 눌러 보는 시험. 한국어 기기의 "오늘 보기"에서 돌려 홈 화면 아이콘 자리를 바꾸지 않음
 * 놓은 것만 다시 치움. 이미 놓인 위젯이 있으면 건너뜀. 앱 아이콘에는 손대지 않음
 */
final class WidgetFlow: DeviceTestCase {
    /** 추가 창에서 넘기는 횟수. 소·중(·대)이 오늘, 연속 기록, 이번 달, 지난 오늘 차례로 있음 */
    private let pages = [("today", 1), ("streak", 3), ("month", 5), ("memory", 8)]

    private var widgets: XCUIElementQuery {
        springboard.icons.matching(NSPredicate(format: "identifier == '1일 1일기' AND value BEGINSWITH '위젯'"))
    }

    override func setUp() {
        super.setUp()
        continueAfterFailure = false
        app.launch()
        app.terminate()
    }

    func testMediumWidgetsOpenTheirScreens() throws {
        openTodayView()
        try XCTSkipIf(widgets.firstMatch.exists, "오늘 보기에 놓인 위젯이 있음")
        addTeardownBlock { [self] in removeAll() }
        for (name, page) in pages {
            openTodayView()
            add(page)
            openTodayView()
            sleep(2)
            shot("\(name)-widget")
            widgets.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.2)).tap()
            XCTAssertTrue(app.wait(for: .runningForeground, timeout: 10), name)
            sleep(3)
            shot("\(name)-opened")
            app.terminate()
            removeAll()
        }
    }

    private func openTodayView() {
        XCUIDevice.shared.press(.home)
        sleep(1)
        springboard.swipeRight()
        springboard.swipeRight()
        sleep(1)
        // 새 위젯은 맨 아래에 놓임
        for _ in 0..<3 { springboard.swipeUp(velocity: .fast) }
        sleep(1)
    }

    private func edit() {
        springboard.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.9)).press(forDuration: 2)
        // 위젯을 누르면 메뉴가 먼저 나옴
        let menu = springboard.buttons["홈 화면 편집"].firstMatch
        if menu.waitForExistence(timeout: 2) { menu.tap() }
        XCTAssertTrue(springboard.buttons["완료"].firstMatch.waitForExistence(timeout: 5))
    }

    private func add(_ page: Int) {
        edit()
        springboard.buttons["편집"].firstMatch.tap()
        springboard.buttons["위젯 추가"].firstMatch.tap()
        let search = springboard.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 5))
        search.tap()
        search.typeText("1일")
        let found = springboard.descendants(matching: .any)
            .matching(NSPredicate(format: "label BEGINSWITH '1일 1일기' AND identifier != '1일 1일기'")).firstMatch
        XCTAssertTrue(found.waitForExistence(timeout: 5))
        found.tap()
        sleep(1)
        for _ in 0..<page { springboard.swipeLeft(velocity: .fast) }
        sleep(1)
        springboard.buttons.matching(NSPredicate(format: "label CONTAINS '위젯 추가'")).firstMatch.tap()
        sleep(1)
        springboard.buttons["완료"].firstMatch.tap()
        XCTAssertTrue(widgets.firstMatch.waitForExistence(timeout: 5))
    }

    private func removeAll() {
        openTodayView()
        guard widgets.firstMatch.exists else { return }
        edit()
        while widgets.firstMatch.exists {
            widgets.firstMatch.buttons["DeleteButton"].tap()
            let confirm = springboard.alerts.firstMatch
            guard confirm.waitForExistence(timeout: 3), confirm.label.contains("위젯") else { break }
            confirm.buttons["제거"].tap()
            sleep(1)
        }
        springboard.buttons["완료"].firstMatch.tap()
        shot("cleaned")
    }
}
