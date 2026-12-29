import XCTest

/**
 * 실기기 화면 시험의 바탕. 한국어 기기에서 화면 문구로 찾아 누름
 * 단계마다 화면을 남겨 사람이 봄(`scripts/ios/device-test-shots.sh`)
 */
class DeviceTestCase: XCTestCase {
    let app = XCUIApplication()
    let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
    var step = 0
    /** 하단 탭 자리를 재는 홈 탭 이름. 다른 언어로 찍는 시험은 그 언어로 바꿈 */
    var homeTab: String { "홈" }

    override func setUp() {
        continueAfterFailure = true
    }

    /** 기기 모드가 먼저 바뀌므로 앱 배경이 바뀐 뒤에만 다음 화면으로 이동 */
    func launch(appearance: XCUIDevice.Appearance) {
        let original = XCUIDevice.shared.appearance
        addTeardownBlock { XCUIDevice.shared.appearance = original }
        app.launch()
        XCUIDevice.shared.appearance = appearance
        let previous = continueAfterFailure
        continueAfterFailure = false
        defer { continueAfterFailure = previous }
        let rendered = NSPredicate { [self] _, _ in
            headerMatches(appearance)
        }
        let check = XCTNSPredicateExpectation(predicate: rendered, object: nil)
        XCTAssertEqual(XCTWaiter.wait(for: [check], timeout: 12), .completed, "앱의 화면 모드를 확인할 수 없음")
    }

    /** 사진과 광고가 없는 상단의 밝기. 모드 전환 중 회색 화면은 제외 */
    private func headerMatches(_ appearance: XCUIDevice.Appearance) -> Bool {
        guard let image = XCUIScreen.main.screenshot().image.cgImage,
              let header = image.cropping(to: CGRect(x: 0, y: 0, width: image.width, height: image.height / 10)),
              let context = CGContext(data: nil, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 1,
                                      space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)
        else { return false }
        context.interpolationQuality = .high
        context.draw(header, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        guard let level = context.data?.load(as: UInt8.self) else { return false }
        return appearance == .dark ? level < 85 : level > 170
    }

    func element(_ label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
    }

    func contains(_ text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
    }

    @discardableResult
    func tap(_ label: String, timeout: TimeInterval = 10) -> Bool {
        press(element(label), label, timeout)
    }

    @discardableResult
    func tapContains(_ text: String, timeout: TimeInterval = 10) -> Bool {
        press(contains(text), text, timeout)
    }

    func tapIfExists(_ label: String, timeout: TimeInterval = 2) {
        let target = element(label)
        if target.waitForExistence(timeout: timeout) { target.tap() }
    }

    func selectMoodTheme(_ title: String, apply: String, current: String, close: String) {
        let previous = continueAfterFailure
        continueAfterFailure = false
        defer { continueAfterFailure = previous }
        tap(title)
        let button = element(apply)
        if button.waitForExistence(timeout: 5) {
            button.tap()
            XCTAssertTrue(button.waitForNonExistence(timeout: 5))
            // 목록에서 같은 테마를 다시 열어 저장 결과까지 확인
            tap(title)
        }
        XCTAssertTrue(element(current).waitForExistence(timeout: 5), "기분 테마 적용 확인 실패: \(title)")
        tap(close)
        XCTAssertTrue(element(current).waitForNonExistence(timeout: 5))
    }

    func shot(_ name: String) {
        step += 1
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = String(format: "%02d-%@", step, name)
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    /** 이름으로 시작하는 버튼(값이 붙은 줄·스위치) */
    func row(_ prefix: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@ AND (elementType == %d OR elementType == %d)", prefix,
            XCUIElement.ElementType.button.rawValue, XCUIElement.ElementType.switch.rawValue)).firstMatch
    }

    func tapRow(_ prefix: String) {
        let target = row(prefix)
        // 목록은 보이는 줄만 만들어 작은 화면에서는 내려야 생김
        var tries = 0
        while !target.waitForExistence(timeout: tries == 0 ? 5 : 1), tries < 12 { dragUp(); tries += 1 }
        guard target.exists else { XCTFail("못 찾음: \(prefix)"); shot("missing-\(prefix)"); return }
        // 떠 있는 탭 뒤에 걸친 줄은 눌러도 탭이 선택되므로 먼저 위로 올림
        let home = element(homeTab)
        if home.exists, target.frame.midY >= home.frame.minY { dragUp() }
        while !target.isHittable, tries < 20 { dragUp(); tries += 1 }
        target.tap()
    }

    /** 끝에서 손을 멈췄다 떼어 관성 없이 내림. 관성이 남은 목록을 누르면 멈추기만 하고 줄은 눌리지 않음 */
    private func dragUp() {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.35)),
                   withVelocity: .default, thenHoldForDuration: 0.3)
    }

    /** 홈에서 받은 배지를 처음 소개하는 안내 */
    func closeBadgeIntroIfShown() {
        let intro = element("배지 보러 가기")
        guard intro.waitForExistence(timeout: 5) else { return }
        shot("badge-intro")
        tap("닫기")
        XCTAssertTrue(intro.waitForNonExistence(timeout: 5))
    }

    /** 저장한 일기로 새 배지를 받으면 상세 위에 뜨는 축하 창 */
    func closeBadgeIfShown() {
        guard element("배지 보기").waitForExistence(timeout: 4) else { return }
        shot("badge-earned")
        tap("확인")
    }

    /** 시스템 창. 로그인 허용은 계속, 추적·알림은 덜 쓰는 쪽 */
    func handleSystemAlert(timeout: TimeInterval = 4) {
        let alert = springboard.alerts.firstMatch
        guard alert.waitForExistence(timeout: timeout) else { return }
        shot("system-alert")
        let labels = ["계속", "Continue", "앱에 추적 금지 요청", "앱에 추적하지 않도록 요청", "Ask App Not to Track", "허용 안 함", "Don't Allow"]
        if let label = labels.first(where: { alert.buttons[$0].exists }) {
            alert.buttons[label].firstMatch.tap()
        } else {
            alert.buttons.element(boundBy: 0).tap()
        }
    }

    private func press(_ target: XCUIElement, _ name: String, _ timeout: TimeInterval) -> Bool {
        guard target.waitForExistence(timeout: timeout) else {
            XCTFail("못 찾음: \(name)")
            shot("missing-\(name)")
            return false
        }
        target.tap()
        return true
    }
}
