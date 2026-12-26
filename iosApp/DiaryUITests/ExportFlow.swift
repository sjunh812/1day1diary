import XCTest

/**
 * 일기 내보내기를 실기기에서 보는 시험
 * Plus는 실행 인자로만 켜서 기기 요금제는 그대로. 공유 창은 열어만 보고 만든 파일은 보내지 않음
 */
final class ExportFlow: DeviceTestCase {
    func testExportFiles() {
        app.launchArguments = ["-diaryPlan", "PLUS"]
        app.launch()
        sleep(2)

        // 새 기능 안내가 뜨면 그 버튼으로, 아니면 설정에서 들어감
        if element("일기 내보내기").waitForExistence(timeout: 3) {
            shot("intro")
            tap("일기 내보내기")
        } else {
            tap("설정")
            sleep(1)
            tap("내보내기")
        }
        sleep(2)
        shot("export")

        tap("텍스트")
        tap("전체")
        sleep(1)
        shot("text-all")
        tapContains("편 내보내기")
        waitFinished("text-done")
        checkShareSheet()
        // 다 만든 화면에서 뒤로 가면 고르던 화면
        tap("뒤로 가기")
        sleep(1)

        tap("PDF")
        // 작은 화면에서는 꾸미기 줄이 아래 고정 버튼 뒤에 있음
        app.swipeUp()
        sleep(1)
        guard tap("책처럼 꾸미기") else { return }
        app.swipeUp()
        sleep(1)
        shot("book")
        tapRow("표지")
        sleep(1)
        shot("cover-sheet")
        guard tap("완료") else { return }
        sleep(1)
        tapContains("편 내보내기")
        waitFinished("book-done")
        tap("뒤로 가기")
        sleep(1)
        shot("back-to-form")
    }

    // 공유 창을 화면 스레드 밖에서 열면 앱이 꺼짐
    private func checkShareSheet() {
        tap("공유하기")
        let sheet = app.descendants(matching: .any)["ActivityListView"].firstMatch
        XCTAssertTrue(sheet.waitForExistence(timeout: 10), "공유 창이 열리지 않음")
        shot("share")
        // 창 바깥을 눌러 닫음
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.2)).tap()
        sleep(1)
        XCTAssertEqual(app.state, .runningForeground)
        XCTAssertTrue(element("공유하기").exists, "완료 화면으로 돌아오지 않음")
    }

    // 만드는 중 화면을 남기고 끝날 때까지 기다림
    private func waitFinished(_ name: String) {
        usleep(700_000)
        shot("\(name)-working")
        let done = contains("만들었어요")
        let failed = contains("못했어요")
        let started = Date()
        while !done.exists && !failed.exists && Date().timeIntervalSince(started) < 300 {
            sleep(1)
        }
        XCTAssertTrue(done.exists, "끝나지 않음: \(name)")
        shot(name)
    }
}
