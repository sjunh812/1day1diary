import XCTest

/** 한글 키보드로 쓰는 중에 글자 색을 바꿔도 새 글자가 고른 색을 따르는지. 쓰던 일기가 있으면 건너뜀 */
final class HangulStyleFlow: DeviceTestCase {
    func testColorPickedWhileComposing() throws {
        app.launch()
        sleep(2)
        handleSystemAlert()
        closeBadgeIntroIfShown()
        guard tap("일기 쓰기") else { return }
        if element("쓰던 일기가 있어요").waitForExistence(timeout: 3) {
            tap("닫기")
            throw XCTSkip("쓰던 일기가 있어 건너뜀")
        }
        let field = app.textViews.firstMatch
        guard field.waitForExistence(timeout: 5) else { XCTFail("본문 입력 칸 없음"); return }
        field.tap()
        addTeardownBlock { [self] in discard() }
        try showHangulKeyboard()
        tap("글자 색")

        // 글 맨 처음에서 자모를 지움
        type("ㅎ")
        tap("빨강")
        type("⌫ㅎㅏㄴㅏ")
        XCTAssertEqual(field.value as? String, "하나")
        shot("red")

        // 받침이 되돌아옴
        tap("파랑")
        type("⌫ㄱㅏ")
        XCTAssertEqual(field.value as? String, "한가")
        shot("red-blue")

        // 공백 뒤에서 자모를 지움
        type(" ㅎ")
        tap("빨강")
        type("⌫ㄴㅏ")
        XCTAssertEqual(field.value as? String, "한가 나")
        shot("red-blue-red")
    }

    private func type(_ keys: String) {
        for key in keys {
            switch key {
            case "⌫": app.keyboards.keys["삭제"].firstMatch.tap()
            case " ": app.keyboards.keys.matching(NSPredicate(format: "label IN %@", [" ", "스페이스", "간격"])).firstMatch.tap()
            default: app.keyboards.keys[String(key)].firstMatch.tap()
            }
        }
    }

    private func showHangulKeyboard() throws {
        for _ in 0..<4 where !app.keyboards.keys["ㅎ"].waitForExistence(timeout: 2) {
            let next = app.buttons["다음 키보드"].firstMatch
            guard next.exists else { break }
            next.tap()
        }
        if !app.keyboards.keys["ㅎ"].exists { throw XCTSkip("두벌식 키보드 없음") }
    }

    /** 시험 글만 버림. 앞에서 쓰던 일기가 없는 것을 확인했음 */
    private func discard() {
        tap("닫기")
        guard tap("일기 쓰기"), element("쓰던 일기가 있어요").waitForExistence(timeout: 5) else { return }
        shot("draft")
        tap("이 글 버리기")
        tap("버리기")
        sleep(1)
        tapIfExists("닫기")
        shot("discarded")
    }
}
