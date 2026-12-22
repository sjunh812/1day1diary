import XCTest

/**
 * 배지 안내 시트·모음·상세·공유 화면을 보는 실기기 시험
 * 보기만 함. 공유는 창을 열기 전에 뒤로 감
 */
final class BadgeFlow: DeviceTestCase {
    func testBadgeScreens() {
        app.launch()
        sleep(3)
        shot("launch")
        // 업데이트 뒤 처음이면 배지 안내 시트
        if element("배지 보러 가기").waitForExistence(timeout: 3) {
            shot("intro")
            tap("배지 보러 가기")
        } else {
            // 새 배지 점이 있으면 탭 이름 뒤에 알림이 붙음
            tapContains("돌아보기")
            sleep(1)
            shot("insight")
            tapContains("모은 배지")
        }
        sleep(2)
        shot("collection")
        app.swipeUp()
        shot("collection-2")
        app.swipeUp()
        shot("collection-3")
        app.swipeUp()
        app.swipeUp()
        shot("collection-hidden")

        app.swipeDown()
        app.swipeDown()
        app.swipeDown()
        app.swipeDown()
        app.swipeDown()
        tapContains("매일 쓰기")
        sleep(2)
        shot("detail")
        app.swipeUp()
        shot("detail-2")
        if element("공유하기").waitForExistence(timeout: 2) {
            tap("공유하기")
            sleep(2)
            shot("share-card")
            tapIfExists("스티커")
            sleep(1)
            shot("share-sticker")
            tapIfExists("뒤로 가기")
        }
    }

    /** 새 배지가 있을 때 칩 모서리 점. 다크·큰 글자를 먼저 보고, 모음을 열면 칩과 탭 점이 사라지는지 봄 */
    func testChipNews() {
        XCUIDevice.shared.appearance = .dark
        app.launchArguments = ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL"]
        app.launch()
        tapContains("돌아보기")
        sleep(2)
        shot("chip-dark-large")
        app.terminate()

        XCUIDevice.shared.appearance = .light
        app.launchArguments = []
        app.launch()
        tapContains("돌아보기")
        sleep(2)
        shot("chip-news")
        tapContains("모은 배지")
        sleep(2)
        shot("collection")
        tap("뒤로 가기")
        sleep(2)
        shot("chip-cleared")
    }
}
