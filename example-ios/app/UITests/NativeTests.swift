// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import XCTest

/// 系统菜单、系统玻璃和系统页面切换。按屏幕上的相对位置操作，每步截图，并确认应用没有退出。
final class NativeTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
    }

    private func open(_ route: String, _ extra: String...) {
        app.launchArguments = ["-start_route", route, "-AppleLanguages", "(zh-Hans)", "-appearance.glass", "true"] + extra
        app.launch()
        sleep(5)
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

    func testMenu() {
        open("dropdown")
        for round in 1...4 {
            point(0.24, 0.29).tap()
            sleep(2)
            shoot("n\(round)-menu")
            point(0.93, 0.13).tap()
            sleep(2)
            shoot("n\(round)-menu-closed")
        }
    }
}
