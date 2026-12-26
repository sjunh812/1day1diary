import XCTest

/**
 * 파일로 백업하기. 앱 안에 다 만든 뒤 저장할 곳을 고름
 * 저장한 파일은 "나의 iPhone"에 남으므로 돌린 사람이 파일 앱에서 지움
 */
final class FileBackupFlow: DeviceTestCase {
    private let make = "파일 만들기"
    private let choose = "저장할 곳 고르기"
    private let saved = "파일을 저장했어요"
    private let unsure = "백업 파일을 저장했는지 확인하지 못했어요"

    func testCancelAndSaveTwice() {
        continueAfterFailure = false
        app.launch()
        openFileBackup()

        // 고르지 않고 닫아도 만든 파일로 다시 고름
        tap(make)
        closePicker()
        XCTAssertTrue(element(choose).waitForExistence(timeout: 5))
        shot("made")

        tap(choose)
        save()
        finish("saved")

        // 같은 날 또 저장해도 이름이 겹치지 않음. iOS 27.2는 [대치]를 거절함(OSStatus -5000)
        tapContains("파일로 백업하기")
        tap(make)
        save()
        XCTAssertFalse(replaceButton.waitForExistence(timeout: 3), "예전 백업을 대치할지 물음")
        finish("saved-again")
    }

    /** 고르지 않고 나갔다 오면 처음부터 다시 만듦 */
    func testLeaveWithoutChoosing() {
        continueAfterFailure = false
        app.launch()
        openFileBackup()
        tap(make)
        closePicker()
        XCTAssertTrue(element(choose).waitForExistence(timeout: 5))
        tap("뒤로 가기")
        tapContains("파일로 백업하기")
        XCTAssertTrue(element(make).waitForExistence(timeout: 5))
        XCTAssertFalse(element(choose).exists)
    }

    /** 저장 창이 뜬 채 꺼지면 저장했는지 모른다고 한 번 알리고, 저장한 뒤 꺼지면 알리지 않음 */
    func testStopWhileChoosingAndAfterSaving() {
        continueAfterFailure = false
        app.launch()
        openFileBackup()
        tap(make)
        XCTAssertTrue(saveButton.waitForExistence(timeout: 60), "저장 창이 열리지 않음")
        app.terminate()
        app.launch()
        XCTAssertTrue(contains(unsure).waitForExistence(timeout: 10), "저장했는지 확인해달라는 안내가 없음")
        shot("unsure")

        app.terminate()
        app.launch()
        openFileBackup()
        XCTAssertFalse(contains(unsure).exists, "같은 안내가 또 뜸")
        tap(make)
        save()
        XCTAssertTrue(element(saved).waitForExistence(timeout: 30), "저장이 끝나지 않음")
        app.terminate()
        app.launch()
        XCTAssertFalse(contains("백업 파일을 저장").waitForExistence(timeout: 5), "저장했는데 다시 알림")
        shot("saved-then-stopped")
    }

    /** 저장 창이 떠 있을 때 잠기면 창을 닫음. 그대로 두면 잠금을 풀지 않고 일기를 내보낼 수 있음 */
    func testLockClosesPicker() throws {
        continueAfterFailure = false
        app.launch()
        tap("설정")
        tapRow("잠금")
        XCTAssertTrue(element("잠금 사용").waitForExistence(timeout: 5))
        try XCTSkipIf(lockOn, "이미 잠금을 쓰는 기기")
        addTeardownBlock { [self] in turnOffLock() }
        tap("잠금 사용")
        enterPin()
        enterPin()
        handleSystemAlert()
        tap("바로")

        // 설정 목록을 맨 위에서 다시 봄
        app.launch()
        enterPin()
        openFileBackup()
        tap(make)
        XCTAssertTrue(saveButton.waitForExistence(timeout: 60), "저장 창이 열리지 않음")
        XCUIDevice.shared.press(.home)
        sleep(2)
        app.activate()
        XCTAssertTrue(element("1").waitForExistence(timeout: 5), "잠기지 않음")
        shot("locked")
        XCTAssertFalse(saveButton.exists, "잠금 화면 위에 저장 창이 남음")

        enterPin()
        XCTAssertTrue(saveButton.waitForExistence(timeout: 10), "잠금을 푼 뒤 저장 창이 다시 열리지 않음")
        shot("unlocked")
        closePicker()
    }

    private func enterPin() {
        for digit in ["1", "2", "3", "4"] { tap(digit) }
        sleep(1)
    }

    private func turnOffLock() {
        app.launch()
        if element("1").waitForExistence(timeout: 3) { enterPin() }
        tap("설정")
        tapRow("잠금")
        guard element("잠금 사용").waitForExistence(timeout: 5), lockOn else { return }
        tap("잠금 사용")
        if element("1").waitForExistence(timeout: 2) { enterPin() }
        shot("lock-off")
    }

    private var lockOn: Bool { element("잠금 사용").value as? String == "1" }
    private var saveButton: XCUIElement { app.buttons.matching(NSPredicate(format: "label IN %@", ["저장", "이동"])).firstMatch }
    /** 기기에 따라 없을 수 있음 */
    private var closeButton: XCUIElement { app.buttons.matching(NSPredicate(format: "label IN %@", ["취소", "닫기"])).firstMatch }
    private var replaceButton: XCUIElement { app.buttons["대치"].firstMatch }

    private func openFileBackup() {
        tap("설정")
        tapRow("백업과 복원")
        tapRow("파일로 백업하기")
        XCTAssertTrue(element(make).waitForExistence(timeout: 5))
    }

    private func save() {
        XCTAssertTrue(saveButton.waitForExistence(timeout: 60), "저장 창이 열리지 않음")
        sleep(1)
        shot("picker")
        saveButton.tap()
    }

    private func closePicker() {
        XCTAssertTrue(saveButton.waitForExistence(timeout: 60), "저장 창이 열리지 않음")
        sleep(1)
        shot("picker-to-close")
        if closeButton.exists {
            closeButton.tap()
        } else {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.1))
                .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.9)))
        }
        XCTAssertTrue(saveButton.waitForNonExistence(timeout: 5))
    }

    private func finish(_ name: String) {
        XCTAssertTrue(element(saved).waitForExistence(timeout: 30), "저장이 끝나지 않음")
        shot(name)
        tap("확인")
    }
}
