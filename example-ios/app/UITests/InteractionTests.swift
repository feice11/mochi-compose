// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import XCTest

/// 按屏幕上的相对位置点击示例页面，每步截图存到 SCREENSHOT_DIR，并确认应用没有退出。
final class InteractionTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
    }

    private func open(_ route: String, _ extra: String...) {
        app.launchArguments = ["-start_route", route, "-AppleLanguages", "(zh-Hans)"] + extra
        app.launch()
        sleep(4)
    }

    private func point(_ x: CGFloat, _ y: CGFloat) -> XCUICoordinate {
        app.coordinate(withNormalizedOffset: CGVector(dx: x, dy: y))
    }

    private func shoot(_ name: String) {
        XCTAssertEqual(app.state, .runningForeground, name)
        guard let folder = ProcessInfo.processInfo.environment["SCREENSHOT_DIR"] else { return }
        let url = URL(fileURLWithPath: folder).appendingPathComponent("\(name).png")
        try? XCUIScreen.main.screenshot().pngRepresentation.write(to: url)
    }

    func testDropdown() {
        open("dropdown")
        point(0.24, 0.29).tap()
        sleep(2)
        shoot("dropdown-open")
        point(0.5, 0.95).tap()
        sleep(2)
        shoot("dropdown-closed")
    }

    func testGlassDropdown() {
        open("dropdown", "-appearance.glass", "true")
        point(0.24, 0.29).tap()
        for second in [1, 3, 6, 10] {
            sleep(second == 1 ? 1 : 3)
            shoot("glass-dropdown-\(second)s")
        }
    }

    func testGlassOverlays() {
        open("dialog", "-appearance.glass", "true")
        point(0.18, 0.27).tap()
        sleep(3)
        shoot("glass-dialog")
        open("sheet", "-appearance.glass", "true")
        point(0.16, 0.235).tap()
        sleep(3)
        shoot("glass-sheet")
        open("edit-menu", "-appearance.glass", "true")
        point(0.3, 0.55).press(forDuration: 1.2)
        sleep(3)
        shoot("glass-edit-menu")
    }

    func testDialog() {
        open("dialog")
        point(0.18, 0.27).tap()
        sleep(2)
        shoot("dialog-open")
    }

    func testSheet() {
        open("sheet")
        point(0.16, 0.235).tap()
        sleep(2)
        shoot("sheet-half")
        point(0.5, 0.6).press(forDuration: 0.05, thenDragTo: point(0.5, 0.1))
        sleep(2)
        shoot("sheet-full")
    }

    func testPushAndEdgeBack() {
        open("push")
        point(0.4, 0.277).tap()
        sleep(2)
        shoot("push-opened")
        point(0.0, 0.5).press(forDuration: 0.05, thenDragTo: point(0.9, 0.5))
        sleep(2)
        shoot("push-back")
    }

    func testKeyboard() {
        open("textinput")
        point(0.5, 0.51).tap()
        sleep(2)
        app.typeText("mochi")
        sleep(1)
        shoot("keyboard")
    }

    func testScrollAndTabs() {
        open("home")
        point(0.5, 0.75).press(forDuration: 0.05, thenDragTo: point(0.5, 0.2))
        sleep(2)
        shoot("home-scrolled")
        point(0.46, 0.918).tap()
        sleep(2)
        shoot("home-second-tab")
    }
}
