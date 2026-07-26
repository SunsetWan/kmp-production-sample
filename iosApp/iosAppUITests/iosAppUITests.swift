/*
 Purpose:
 Provides the XCTest UI-test harness for launching the iOS app and measuring launch performance.

 Architecture / Dependencies:
 Drives the built iosApp process through XCUIApplication. The current generated smoke and
 performance cases establish the target lifecycle but do not yet assert feature behavior.

 用途：
 提供 iOS UI 测试入口，用于启动完整应用进程并测量启动性能。

 架构与依赖：
 测试通过 XCTest 的 XCUIApplication 驱动已构建的 iosApp；现有代码仅搭好冒烟测试
 与性能测量生命周期，尚未对具体业务流程编写断言。
 */

import XCTest

class appNameUITests: XCTestCase {

    override func setUp() {
        // Put setup code here. This method is called before the invocation of each test method in the class.

        // In UI tests it is usually best to stop immediately when a failure occurs.
        continueAfterFailure = false

        // In UI tests it’s important to set the initial state - such as interface orientation - required for your tests before they run. The setUp method is a good place to do this.
    }

    override func tearDown() {
        // Put teardown code here. This method is called after the invocation of each test method in the class.
    }

    func testExample() {
        // UI tests must launch the application that they test.
        let app = XCUIApplication()
        app.launch()

        // Use recording to get started writing UI tests.
        // Use XCTAssert and related functions to verify your tests produce the correct results.
    }

    func testLaunchPerformance() {
        if #available(macOS 10.15, iOS 13.0, tvOS 13.0, *) {
            // This measures how long it takes to launch your application.
            measure(metrics: [XCTOSSignpostMetric.applicationLaunch]) {
                XCUIApplication().launch()
            }
        }
    }
}
