import XCTest

/** 한글 키보드로 서식과 줄, 목록을 섞어 쓸 때 글자가 갈라지거나 빠지지 않는지 */
final class HangulStyleFlow: DeviceTestCase {
    /** 글자 색을 바꿔도 새 글자가 고른 색을 따르는지 */
    func testColorPickedWhileComposing() throws {
        guard let field = try openEmptyEditor() else { return }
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

    /** 줄과 글머리를 만들고 지운 바로 뒤에 이어 씀 */
    func testLinesAndBulletsWhileComposing() throws {
        guard let field = try openEmptyEditor() else { return }

        for (keys, expected) in [
            ("ㄱㅏ⏎ㄴㅏ⏎ㄷㅏ", "가 나 다"),
            ("ㄱㅏ⏎⏎⌫⌫ㄴㅏ", "가나"),
            ("ㄱㅏ ⌫ㄴㅏ", "가나"),
            ("☰ㄱㅏ⏎ㄴㅏ⏎ㄷㅏ", "• 가 • 나 • 다"),
            ("☰ㄱㅏ⏎⏎ㄴㅏ", "• 가 나"),
            ("☰ㄱㅏ⏎⌫ㄴㅏ", "• 가 나"),
            ("☰ㄱㅏ⏎⌫⌫ㄴㅏ", "• 가나")
        ] {
            clear(field)
            type(keys)
            XCTAssertEqual(written(field), expected, keys)
        }
        shot("lines")
    }

    /** 목록과 체크리스트 둘째 항목 맨 앞에서 지운 뒤 이어 씀. 체크리스트는 Plus라 실행 인자로만 켬 */
    func testWritingAfterRemovingAMark() throws {
        app.launchArguments += ["-diaryPlan", "PLUS"]
        guard let field = try openEmptyEditor() else { return }

        for (button, mark, textStart) in [("목록", "• ", 16.0), ("체크리스트", "☐ ", 22.0)] {
            clear(field)
            tap(button)
            type("ㄱㅏ⏎ㄴㅏ")
            shot("marks-\(button)")
            // 표시 바로 뒤. 더 왼쪽은 글머리 앞이거나 체크 표시
            field.coordinate(withNormalizedOffset: .zero)
                .withOffset(CGVector(dx: textStart, dy: field.frame.height - 15)).tap()
            type("⌫ㄷㅏ")
            shot("removed-\(button)")
            XCTAssertEqual(written(field), mark + "가 다나")
            // 비우기는 커서 앞만 지워 글 끝으로 보냄
            field.coordinate(withNormalizedOffset: .zero)
                .withOffset(CGVector(dx: field.frame.width - 10, dy: field.frame.height - 5)).tap()
        }
    }

    /** 쓰던 낱말이 다른 앱을 다녀온 뒤 친 글자에 덮이지 않음 */
    func testWordStaysAfterLeavingTheApp() throws {
        guard let field = try openEmptyEditor() else { return }

        type("ㅎㅏㄴㄷㅗ")
        XCUIDevice.shared.press(.home)
        app.activate()
        XCTAssertTrue(field.waitForExistence(timeout: 10))
        if !app.keyboards.firstMatch.waitForExistence(timeout: 5) { field.tap() }
        type("ㅈㅛ")
        XCTAssertEqual(written(field), "한도죠")
        shot("back-to-writing")
    }

    /** 연결한 키보드의 위아래 키로 짧은 줄에 가서 이어 씀 */
    func testArrowKeysReachShortLines() throws {
        guard let field = try openEmptyEditor() else { return }

        type("ㄱㅏㄴㅏㄷㅏ⏎ㅎㅏ⏎ㅁㅏㅂㅏㅅㅏ")
        app.typeKey(.upArrow, modifierFlags: [])
        field.typeText("1")
        XCTAssertEqual(written(field), "가나다 하1 마바사")
        app.typeKey(.downArrow, modifierFlags: [])
        app.typeKey(.upArrow, modifierFlags: [])
        app.typeKey(.upArrow, modifierFlags: [])
        field.typeText("2")
        XCTAssertEqual(written(field), "가나2다 하1 마바사")
        shot("arrows")
        for _ in 0..<2 { app.typeKey(.downArrow, modifierFlags: []) }
        app.typeKey(.end, modifierFlags: [])
    }

    /** 오려두거나 붙여넣으면 메뉴가 닫혀 글을 가리지 않는지 */
    func testMenuClosesAfterPicking() throws {
        guard let field = try openEmptyEditor() else { return }

        type("ㅎㅏㄹㅜ")
        field.press(forDuration: 1.2)
        tap("전체 선택")
        pick("오려두기")
        XCTAssertEqual(written(field), "")

        field.press(forDuration: 1.2)
        pick("붙여넣기")
        type("ㄱㅏ")
        XCTAssertEqual(written(field), "하루가")
        XCTAssertFalse(menuItem("붙여넣기").exists)
        shot("menu-closed")
    }

    private func pick(_ item: String) {
        let target = menuItem(item)
        XCTAssertTrue(target.waitForExistence(timeout: 10), "못 찾음: \(item)")
        target.tap()
        XCTAssertTrue(target.waitForNonExistence(timeout: 3), "메뉴가 남음: \(item)")
    }

    // 아이패드 키보드에도 [붙여넣기]가 있어 편집 메뉴만 봄
    private func menuItem(_ item: String) -> XCUIElement { app.menuItems[item].firstMatch }

    /** 쓰던 일기는 그대로 두고 빈 본문을 엶. 시험 글은 끝나면 비워 남기지 않음 */
    private func openEmptyEditor() throws -> XCUIElement? {
        app.launch()
        sleep(2)
        handleSystemAlert()
        closeBadgeIntroIfShown()
        guard tap("일기 쓰기") else { return nil }
        tapIfExists("새로 쓰기", timeout: 3)
        let field = app.textViews.firstMatch
        guard field.waitForExistence(timeout: 5), written(field).isEmpty else {
            XCTFail("빈 본문이 아님")
            return nil
        }
        field.tap()
        addTeardownBlock { [self] in
            clear(field)
            tap("닫기")
        }
        try showHangulKeyboard()
        return field
    }

    /** 줄 사이는 편집기가 공백으로 들고 있음 */
    private func written(_ field: XCUIElement) -> String {
        (field.value as? String ?? "").replacingOccurrences(of: "\n", with: " ")
    }

    private func clear(_ field: XCUIElement) {
        for _ in 0..<40 where !written(field).isEmpty {
            // 방향키를 쓴 뒤에는 화면 키보드가 내려가 있음
            if app.keyboards.keys["삭제"].exists { type("⌫") } else { field.typeText(XCUIKeyboardKey.delete.rawValue) }
        }
        XCTAssertEqual(written(field), "")
    }

    private func type(_ keys: String) {
        for key in keys {
            switch key {
            case "☰": tap("목록")
            case "⏎": app.keyboards.buttons.matching(NSPredicate(format: "identifier ==[c] 'return' OR label IN %@", ["return", "줄바꿈", "이동"])).firstMatch.tap()
            case "⌫": app.keyboards.keys["삭제"].firstMatch.tap()
            case " ": app.keyboards.keys.matching(NSPredicate(format: "identifier ==[c] 'space' OR label ==[c] 'space' OR label IN %@", [" ", "스페이스", "간격"])).firstMatch.tap()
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
}
