import XCTest

/** 목록 칸에 여러 줄을 붙여넣은 일기를 다시 열어 줄을 바꿔도 앱이 꺼지지 않는지 */
final class ListPasteFlow: DeviceTestCase {
    var field: XCUIElement { app.textViews.firstMatch }

    /** 본문 칸 안 (x, y) 지점을 누름. 단위는 포인트 */
    func tapBody(_ x: CGFloat, _ y: CGFloat) {
        field.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: x, dy: y)).tap()
        sleep(1)
    }

    func closeAd() {
        if element("전면 광고는 하루 한 번이에요").waitForExistence(timeout: 4) { tap("확인") }
        handleSystemAlert()
        let close = element("Close Advertisement")
        if close.waitForExistence(timeout: 15) {
            for _ in 0..<12 where close.exists {
                sleep(2)
                close.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
            }
        }
    }

    func testPasteLinesIntoListThenEnter() {
        app.launch()
        sleep(2)
        handleSystemAlert()
        closeBadgeIntroIfShown()
        tap("일기 쓰기")
        let newEntry = element("새로 쓰기")
        if newEntry.waitForExistence(timeout: 10) {
            newEntry.tap()
            guard newEntry.waitForNonExistence(timeout: 10) else {
                XCTFail("임시 저장 선택창이 닫히지 않음")
                return
            }
        }
        let editable = NSPredicate { [self] _, _ in field.exists && field.isHittable }
        let check = XCTNSPredicateExpectation(predicate: editable, object: nil)
        guard XCTWaiter.wait(for: [check], timeout: 10) == .completed else {
            XCTFail("본문을 누를 수 없음")
            return
        }
        field.tap()

        // 앱 안에서 두 줄 복사(앱 복사는 줄을 br로 이음)
        field.typeText("aa\nbb")
        field.press(forDuration: 1.2)
        tap("전체 선택", timeout: 5)
        sleep(1)
        tap("복사하기", timeout: 5)
        tapBody(field.frame.width - 10, field.frame.height - 5)
        field.typeText("\n")
        tap("목록")
        field.typeText("today")
        // 커서를 다시 누르면 편집 메뉴가 뜸
        field.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: 82, dy: field.frame.height - 15)).press(forDuration: 1.2)
        sleep(1)
        shot("menu")
        tap("붙여넣기", timeout: 5)
        handleSystemAlert(timeout: 2)
        sleep(1)
        shot("pasted")
        tap("저장")
        sleep(1)
        closeAd()
        closeBadgeIfShown()
        // App Store 별점 창
        tapIfExists("지금 안 함", timeout: 4)
        shot("detail-saved")

        // 손대지 않고 닫으면 묻지 않음
        guard tap("수정하기") else { return }
        sleep(2)
        shot("edit-open")
        tap("닫기")
        sleep(1)
        if element("수정한 내용 버리기").exists { XCTFail("손대지 않았는데 버릴지 물음") }
        shot("detail-untouched")

        // 끝, 붙여넣은 목록 칸 가운데에서 줄 바꿈
        guard tap("수정하기") else { return }
        sleep(2)
        tapBody(field.frame.width - 10, field.frame.height - 5)
        field.typeText("\ncc")
        shot("enter-end")
        let lineHeight = field.frame.height / 5
        tapBody(70, lineHeight * 2.5)
        field.typeText("\n")
        shot("enter-middle")
        tap("저장")
        sleep(2)
        closeBadgeIfShown()
        shot("detail-edited")

        // 다시 열어도 같은지
        guard tap("수정하기") else { return }
        sleep(2)
        shot("reopen")
        tap("닫기")
        sleep(1)
        if element("수정한 내용 버리기").exists { XCTFail("다시 연 뒤 손대지 않았는데 버릴지 물음") }

        // 시험 일기 정리
        tap("더보기")
        tap("휴지통으로 옮기기")
        sleep(1)
        tapIfExists("휴지통으로 옮기기", timeout: 2)
        sleep(1)
        shot("trashed")
    }
}
