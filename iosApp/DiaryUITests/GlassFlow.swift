import XCTest

/** 유리 탭 바 실기기 시험. 보기만 하고 일기는 바꾸지 않음 */
final class GlassFlow: DeviceTestCase {
    func testFilterSheets() {
        for (look, name) in [(XCUIDevice.Appearance.light, "light"), (.dark, "dark")] {
            launch(appearance: look)
            guard tap("검색") else { return }
            for filter in ["날씨", "기분"] {
                guard tap(filter) else { return }
                XCTAssertTrue(element("여러 개 선택할 수 있어요.").waitForExistence(timeout: 4))
                // 안내 글은 시트가 다 올라오기 전부터 화면 읽기 목록에 보임
                usleep(500_000)
                shot("\(name)-\(filter)")
                // 작은 화면에서는 기분 목록 아래로 내려야 완료가 보임
                let done = element("완료")
                if !done.exists || !done.isHittable {
                    scroll()
                    shot("\(name)-\(filter)-scroll")
                }
                guard tap("완료") else { return }
                XCTAssertTrue(element("완료").waitForNonExistence(timeout: 4))
            }
        }
    }

    func testDateRangeSheet() {
        for (look, name) in [(XCUIDevice.Appearance.light, "light"), (.dark, "dark")] {
            launch(appearance: look)
            guard tap("검색"), tap("기간"), tap("직접 선택") else { return }
            XCTAssertTrue(contains("시작일").waitForExistence(timeout: 4))
            XCTAssertTrue(contains("종료일").exists)
            shot("\(name)-기간")
            // 날짜 칸은 화면 읽기에 월·일·요일을 함께 줌
            guard tapContains("12일") else { return }
            shot("\(name)-시작")
            guard tapContains("18일") else { return }
            shot("\(name)-선택")
            guard tap("닫기") else { return }
            XCTAssertTrue(contains("시작일").waitForNonExistence(timeout: 4))
        }
    }

    func testGlass() {
        app.launch()
        sleep(4)
        shot("home")
        scroll(); shot("home-scroll1")
        scroll(); shot("home-scroll2")
        scroll(); scroll(); shot("home-scroll3")

        // 상세로 들어갔다 나오기. 움직임은 녹화로 봄
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.4, dy: 0.45)).tap()
        sleep(2); shot("detail")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.0, dy: 0.5))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)), withVelocity: 350, thenHoldForDuration: 0.1)
        sleep(2); shot("back")

        for tab in ["달력", "돌아보기", "설정"] {
            tapContains(tab)
            sleep(2); shot("tab-\(tab)")
            scroll(); shot("tab-\(tab)-scroll")
        }
    }

    /** 시트가 탭 바를 덮는지, 상세로 오가는 동안 탭 바가 화면과 함께 덮이는지 */
    func testCover() {
        app.launch()
        sleep(4)
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.2, dy: 0.14)).tap()
        sleep(2); shot("sheet")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.12)).tap()
        sleep(1)
        scroll(); scroll()
        during(0.0..<1.2, "push") {
            tapEntry()
        }
        sleep(2); shot("detail")
        during(0.0..<4.0, "swipe") {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.0, dy: 0.5))
                .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)), withVelocity: 120, thenHoldForDuration: 0.1)
        }
        sleep(1); shot("back")
    }

    /** 무료 상태에서 목록 광고가 상단 바와 탭 바 밑을 지나는 모습. 요금제는 실행 인자라 남지 않고, 광고는 누르지 않음 */
    func testAds() {
        app.launchArguments += ["-diaryPlan", "FREE"]
        app.launch()
        sleep(6)
        // 개발 빌드에만 뜨는 광고 검사 창이 스크롤을 막음
        tapIfExists("Dismiss", timeout: 5)
        for step in 1...8 {
            scroll(); sleep(1); shot("ads-\(step)")
        }
    }

    /** 긴 언어의 광고 제목과 버튼. 큰 글자에서는 버튼이 제목 아래로 내려감 */
    func testAdsInGerman() {
        for (name, category) in [("normal", "UICTContentSizeCategoryL"), ("large", "UICTContentSizeCategoryAccessibilityL")] {
            app.launchArguments = ["-diaryPlan", "FREE", "-AppleLanguages", "(de)", "-UIPreferredContentSizeCategoryName", category]
            app.launch()
            sleep(4)
            // 광고가 화면에 들어온 뒤에야 검사 창이 뜸
            scroll(); tapIfExists("Dismiss", timeout: 8)
            for step in 1...4 {
                scroll(); sleep(1); shot("ads-de-\(name)-\(step)")
            }
            app.terminate()
        }
    }

    /** 기기 모양을 잠깐 다크로. 끝나면 원래대로 */
    func testDark() {
        launch(appearance: .dark)
        sleep(4); shot("dark")
        scroll(); scroll(); shot("dark-scroll")
        tapContains("설정"); sleep(2); shot("dark-settings")
    }

    /** 기간 탭을 잡고 미는 동안의 알약. 같은 칸에서 놓아 고른 기간은 그대로 */
    func testPeriodPill() {
        for (look, name) in [(XCUIDevice.Appearance.light, "light"), (.dark, "dark")] {
            launch(appearance: look)
            sleep(4); shot("bar-\(name)"); tapContains("돌아보기"); sleep(2)
            let month = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "월")).firstMatch
            let start = month.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
            during(0..<3, "period-\(name)") {
                start.press(forDuration: 0.5, thenDragTo: start.withOffset(CGVector(dx: 30, dy: 0)), withVelocity: 60, thenHoldForDuration: 1)
            }
        }
    }

    /** 유리 버튼을 누르고 있는 모습. 손가락을 밖으로 끌어 놓아 아무것도 열지 않음 */
    func testPress() {
        for (look, name) in [(XCUIDevice.Appearance.light, "light"), (.dark, "dark")] {
            launch(appearance: look)
            sleep(4)
            for button in ["일기 쓰기", "검색"] {
                let start = app.buttons[button].firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
                during(0..<3, "press-\(button)-\(name)") {
                    start.press(forDuration: 2.5, thenDragTo: start.withOffset(CGVector(dx: -150, dy: 0)), withVelocity: 400, thenHoldForDuration: 0.1)
                }
            }
        }
    }

    /** 화면 읽기가 읽을 이름, 고른 상태, 누르는 크기를 시스템 검사로 봄 */
    func testAccessibility() throws {
        app.launch()
        sleep(4)
        for tab in ["홈", "달력", "돌아보기", "설정"] {
            tapContains(tab); sleep(2)
            for bar in app.tabBars.allElementsBoundByIndex {
                if #available(iOS 26, *) {
                    let minimum = UITabBar().sizeThatFits(bar.frame.size).height
                    XCTAssertGreaterThanOrEqual(bar.frame.height, minimum, "시스템 탭 막대가 잘림")
                }
                print("A11Y \(tab):", bar.buttons.allElementsBoundByIndex.map { "\($0.label)\($0.isSelected ? "*" : "")" })
            }
            try app.performAccessibilityAudit(for: [.sufficientElementDescription, .hitRegion, .trait, .elementDetection]) { issue in
                print("A11Y \(tab) 지적:", issue.compactDescription, issue.element?.label ?? "-", issue.element?.frame ?? .zero)
                return true
            }
        }
    }

    /** 유리 부품이 들어간 화면 훑기. 쓰기는 열었다 그대로 닫음 */
    func testScreens() {
        launch(appearance: .light)
        sleep(4); shot("s01-home")
        screens("")
    }

    func testScreensDark() {
        launch(appearance: .dark)
        sleep(4); shot("s01-home-dark")
        screens("-dark")
    }

    private func screens(_ tail: String) {
        scroll(); sleep(1); shot("s02-home-scroll\(tail)")
        tapIfExists("검색", timeout: 3); sleep(2); shot("s03-search\(tail)")
        back()
        tapEntry()
        sleep(2); shot("s04-detail\(tail)")
        scroll(); sleep(1); shot("s05-detail-scroll\(tail)")
        back()
        tapContains("달력"); sleep(2); shot("s07-calendar\(tail)")
        tapContains("돌아보기"); sleep(2); shot("s08-insight\(tail)")
        scroll(); sleep(1); shot("s09-insight-scroll\(tail)")
        tapContains("설정"); sleep(2); shot("s10-settings\(tail)")
        scroll(); sleep(1); shot("s11-settings-scroll\(tail)")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.4, dy: 0.45)).tap()
        sleep(2); shot("s12-sub\(tail)")
        // 쓰던 글이 있으면 시트가 떠 되돌아갈 수 없어 맨 뒤에 둠
        back(); tapContains("달력"); sleep(1)
        tapIfExists("일기 쓰기", timeout: 3); sleep(3); shot("s13-write\(tail)")
    }

    /** 목록 가운데의 일기를 누름. 두 칸에서는 목록이 왼쪽 위에 있음 */
    private func tapEntry() {
        let spot = app.frame.width >= 840 ? CGVector(dx: 0.25, dy: 0.13) : CGVector(dx: 0.4, dy: 0.4)
        app.coordinate(withNormalizedOffset: spot).tap()
    }

    private func back() {
        tapIfExists("뒤로 가기", timeout: 2)
        sleep(1)
    }

    /** 움직이는 동안의 화면을 다른 줄기에서 잇달아 남김 */
    private func during(_ span: Range<Double>, _ name: String, _ action: () -> Void) {
        let done = DispatchGroup()
        var shots: [XCUIScreenshot] = []
        DispatchQueue.global().async(group: done) {
            let end = Date().addingTimeInterval(span.upperBound)
            while Date() < end { shots.append(XCUIScreen.main.screenshot()) }
        }
        action()
        done.wait()
        for (index, image) in shots.enumerated() {
            let attachment = XCTAttachment(screenshot: image)
            attachment.name = String(format: "move-%@-%02d", name, index)
            attachment.lifetime = .keepAlways
            add(attachment)
        }
    }

    private func scroll() {
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)), withVelocity: .default, thenHoldForDuration: 0.3)
    }
}
