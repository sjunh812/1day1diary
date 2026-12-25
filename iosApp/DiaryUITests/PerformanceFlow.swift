import XCTest

/**
 * 앱 시작, 홈 스크롤, 탭 옮기기, 달 넘기기, 일기 열고 닫기, 글자 치기를 잼
 * 재는 동안에는 화면 요소를 찾지 않음. 접근성 트리를 만드느라 앱이 느려짐
 */
@available(iOS 26.0, *)
final class PerformanceFlow: DeviceTestCase {
    private static let longLines = 60

    func testLaunch() {
        measure(metrics: [XCTApplicationLaunchMetric(waitUntilResponsive: true)], options: options(10)) {
            app.launch()
        }
    }

    @MainActor func testHomeScroll() {
        openHome()
        let low = point(0.5, 0.75), high = point(0.5, 0.25)
        measure(metrics: metrics, options: options(5)) {
            for _ in 0..<6 { low.press(forDuration: 0, thenDragTo: high, withVelocity: .fast, thenHoldForDuration: 0) }
            for _ in 0..<6 { high.press(forDuration: 0, thenDragTo: low, withVelocity: .fast, thenHoldForDuration: 0) }
        }
    }

    @MainActor func testTabs() {
        openHome()
        // 새 배지가 있으면 "돌아보기, 새 배지"
        let tabs = [element("달력"), contains("돌아보기"), element("설정"), element("홈")].map { center($0) }
        measure(metrics: metrics, options: options(5)) {
            for tab in tabs {
                tab.tap()
                Thread.sleep(forTimeInterval: 0.6)
            }
        }
    }

    @MainActor func testMonths() {
        openHome()
        tap("달력")
        Thread.sleep(forTimeInterval: 2)
        let left = point(0.15, 0.4), right = point(0.85, 0.4)
        measure(metrics: metrics, options: options(5)) {
            for (from, to) in [(left, right), (right, left)] {
                for _ in 0..<4 {
                    from.press(forDuration: 0, thenDragTo: to, withVelocity: .fast, thenHoldForDuration: 0)
                    Thread.sleep(forTimeInterval: 0.6)
                }
            }
        }
    }

    @MainActor func testOpenEntry() {
        openHome()
        let row = point(0.6, 0.55), edge = point(0, 0.5), inside = point(0.8, 0.5)
        measure(metrics: metrics, options: options(5)) {
            row.tap()
            Thread.sleep(forTimeInterval: 0.8)
            edge.press(forDuration: 0, thenDragTo: inside, withVelocity: .fast, thenHoldForDuration: 0)
            Thread.sleep(forTimeInterval: 0.8)
        }
    }

    @MainActor func testTypeShort() { typing("") }

    @MainActor func testTypeLongText() { typing(lines("a long plain line for typing\n")) }

    /** 첫 줄만 표시를 치면 다음 줄부터 편집기가 이어 붙임 */
    @MainActor func testTypeLongChecklist() { typing("☐ " + lines("item for typing\n")) }

    @MainActor private var metrics: [XCTMetric] { [XCTHitchMetric(application: app), XCTCPUMetric(application: app), XCTMemoryMetric(application: app)] }

    private func options(_ count: Int) -> XCTMeasureOptions {
        let options = XCTMeasureOptions()
        options.iterationCount = count
        return options
    }

    private func lines(_ line: String) -> String { String(repeating: line, count: Self.longLines) }

    private func openHome() {
        continueAfterFailure = false
        app.launch()
        XCTAssertTrue(element("달력").waitForExistence(timeout: 15))
        handleSystemAlert(timeout: 2)
        if element("배지 보러 가기").exists { tap("닫기") }
        Thread.sleep(forTimeInterval: 2)
    }

    /** 쓰던 글은 그대로 두고 새 글에서만 침. 시험 글은 비우고 닫음 */
    @MainActor private func typing(_ body: String) {
        openHome()
        tap("일기 쓰기")
        // 새로 쓰기는 저장 자리를 따로 만들어 쓰던 글이 그대로 남음
        tapIfExists("새로 쓰기", timeout: 3)
        let field = app.textViews.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        XCTAssertEqual(field.value as? String ?? "", "")
        field.tap()
        addTeardownBlock { [self] in
            testRemoveLeftDrafts()
        }
        if !body.isEmpty { field.typeText(body) }
        let key = app.keyboards.keys["ㅇ"]
        XCTAssertTrue(key.waitForExistence(timeout: 5))
        let spot = center(key)
        measure(metrics: metrics, options: options(5)) {
            for _ in 0..<20 { spot.tap() }
        }
        // 자판을 실제로 쳤는지 확인. 값에는 이름만 남김
        Thread.sleep(forTimeInterval: 2)
        let grown = (field.value as? String ?? "").count - body.count
        print("PERF 늘어난 글자 \(grown)")
    }

    /** 시험이 남긴 글만 버림. 가장 최근 글이 시험 글이 아니면 손대지 않음 */
    @MainActor func testRemoveLeftDrafts() {
        let testText = NSPredicate(format: "label CONTAINS 'for typing' OR label MATCHES '(?s)^ㅇ{20,}.*'")
        for _ in 0..<6 {
            openHome()
            tap("일기 쓰기")
            guard element("이어 쓰기").waitForExistence(timeout: 3) else { return }
            guard app.staticTexts.matching(testText).firstMatch.exists else { return }
            tap("이 글 버리기")
            tap("버리기")
            print("PERF 시험 글 1건 버림")
            Thread.sleep(forTimeInterval: 1)
        }
    }

    private func point(_ x: Double, _ y: Double) -> XCUICoordinate { app.coordinate(withNormalizedOffset: CGVector(dx: x, dy: y)) }

    private func center(_ element: XCUIElement) -> XCUICoordinate {
        let frame = element.frame, screen = app.frame
        return point(frame.midX / screen.width, frame.midY / screen.height)
    }
}
