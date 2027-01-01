import XCTest

/** 글꼴을 바꾸면 탭 바 이름도 바로 바뀌는지. 끝나면 원래 글꼴로 되돌림 */
final class TabFontFlow: DeviceTestCase {
    func testTabLabelsFollowChosenFont() {
        app.launch()
        sleep(2)
        tap("설정"); sleep(1)
        let row = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH '글꼴, '")).firstMatch
        XCTAssertTrue(row.waitForExistence(timeout: 5))
        let before = String(row.label.dropFirst("글꼴, ".count))
        shot("before")
        // 받지 않은 글꼴은 내려받기부터 거쳐 앱에 든 글꼴만 고름
        for name in ["창원단감둥근체", "Pretendard", before] {
            row.tap(); sleep(1)
            // 새로 나온 글꼴은 이름 뒤에 "새 글꼴"까지 읽음
            app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch.tap(); sleep(2)
            tap("뒤로 가기"); sleep(1)
            shot("tab-font")
            XCTAssertTrue(row.label.hasSuffix(name), row.label)
        }
    }
}
