import XCTest

/// Uses the app the way a person would, and takes a screenshot of every screen.
final class WaveDeckUITests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
        app.launch()
    }

    private func shot(_ name: String) {
        let image = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: image)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        if let folder = ProcessInfo.processInfo.environment["SHOTS"] {
            try? image.pngRepresentation.write(to: URL(fileURLWithPath: folder).appendingPathComponent("\(name).png"))
        }
    }

    private func openTab(_ name: String) { app.buttons[name].firstMatch.tap() }

    func testTunerPlaysAStation() {
        let play = app.buttons["Play"].firstMatch
        XCTAssertTrue(play.waitForExistence(timeout: 10))
        let loaded = expectation(for: NSPredicate(format: "isEnabled == true"), evaluatedWith: play)
        wait(for: [loaded], timeout: 30)
        shot("1-tuner")
        play.tap()
        XCTAssertTrue(app.buttons["Pause"].firstMatch.waitForExistence(timeout: 10))
        sleep(6)
        shot("2-tuner-playing")
        app.buttons["Tune up"].tap()
        XCTAssertTrue(app.buttons["Pause"].firstMatch.waitForExistence(timeout: 10))
    }

    func testRadioListAndFavorites() {
        openTab("Radio")
        let heart = app.buttons["Add to favorites"].firstMatch
        XCTAssertTrue(heart.waitForExistence(timeout: 30))
        heart.tap()
        XCTAssertTrue(app.buttons["Remove from favorites"].firstMatch.waitForExistence(timeout: 5))
        shot("3-radio")
        app.buttons["Remove from favorites"].firstMatch.tap()
    }

    func testMusicPlaysAndAdvances() {
        openTab("Audio")
        shot("4-audio")
        app.buttons.containing(NSPredicate(format: "label CONTAINS 'Highway Beat'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Pause"].firstMatch.waitForExistence(timeout: 10))
        app.buttons["mini-player"].tap()
        let slider = app.sliders["Position"]
        XCTAssertTrue(slider.waitForExistence(timeout: 5))
        let before = slider.value as? String
        sleep(4)
        XCTAssertNotEqual(slider.value as? String, before, "The song should be moving")
        shot("5-player")
        app.buttons["Next"].tap()
        XCTAssertTrue(app.staticTexts["Riyadh Horizon"].firstMatch.waitForExistence(timeout: 5))
    }

    func testVideoOpens() {
        openTab("Video")
        shot("6-video")
        app.buttons.containing(NSPredicate(format: "label CONTAINS 'Neon Night Drive'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Close video"].waitForExistence(timeout: 10))
        sleep(3)
        shot("7-video-playing")
        app.buttons["Close video"].tap()
    }

    /// Seconds until the page is more than a blank or nearly blank picture, or nil.
    private func secondsUntilContent(in app: XCUIApplication, timeout: Double) -> Int? {
        let start = Date()
        let web = app.webViews.firstMatch
        while Date().timeIntervalSince(start) < timeout {
            if web.exists, web.screenshot().pngRepresentation.count > 30_000 {
                return Int(Date().timeIntervalSince(start))
            }
            sleep(2)
        }
        return nil
    }

    func testCloudAppsShowTheirPages() {
        openTab("Cloud")
        shot("8-cloud")
        for (i, name) in ["YouTube", "Spotify", "SoundCloud", "Apple Music"].enumerated() {
            app.buttons.containing(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch.tap()
            XCTAssertTrue(app.buttons["Close \(name)"].waitForExistence(timeout: 10))
            let seconds = secondsUntilContent(in: app, timeout: 90)
            print("PAGE \(name): \(seconds.map(String.init) ?? "blank")")
            XCTAssertNotNil(seconds, "\(name) stayed blank")
            sleep(4)
            shot("2\(i)-\(name)")
            if i == 0 {
                openTab("EQ")
                openTab("Cloud")
            }
            XCTAssertTrue(app.buttons["Close \(name)"].waitForExistence(timeout: 5), "The web app should stay open")
            app.buttons["Close \(name)"].tap()
        }
    }

    /// The same page in Safari, to tell a slow test machine from a fault in WaveDeck.
    func testSafariForComparison() throws {
        guard #available(iOS 16.4, *) else { throw XCTSkip("Needs iOS 16.4") }
        let safari = XCUIApplication(bundleIdentifier: "com.apple.mobilesafari")
        safari.launch()
        safari.open(URL(string: "https://m.youtube.com")!)
        print("PAGE Safari YouTube: \(secondsUntilContent(in: safari, timeout: 90).map(String.init) ?? "blank")")
        sleep(4)
        shot("30-safari-youtube")
        safari.terminate()
    }

    func testGoogleSignInOpens() {
        app.buttons["Settings and account"].tap()
        let button = app.buttons["Continue with Google"]
        XCTAssertTrue(button.waitForExistence(timeout: 15))
        button.tap()
        // iOS asks before opening a sign-in page.
        let ask = XCUIApplication(bundleIdentifier: "com.apple.springboard").buttons["Continue"]
        XCTAssertTrue(ask.waitForExistence(timeout: 20))
        ask.tap()
        sleep(60) // looking at the page while it loads can freeze the test tool
        shot("31-google")
        XCTAssertTrue(app.webViews.textFields.firstMatch.waitForExistence(timeout: 60), "Google should ask for an email")
    }

    func testEqualizer() {
        openTab("EQ")
        let bass = app.descendants(matching: .any)["60 Hz"].firstMatch
        XCTAssertTrue(bass.waitForExistence(timeout: 5))
        app.buttons["Flat"].firstMatch.tap()
        XCTAssertEqual(bass.value as? String, "0.0 decibels")
        shot("10-eq")
        let start = bass.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        start.press(forDuration: 0.1, thenDragTo: start.withOffset(CGVector(dx: 0, dy: -60)))
        XCTAssertNotEqual(bass.value as? String, "0.0 decibels", "Dragging a dot should change its level")
        app.swipeUp()
        shot("11-eq-lower")
    }

    func testSettings() {
        app.buttons["Settings and account"].tap()
        XCTAssertTrue(app.buttons["Continue with Google"].waitForExistence(timeout: 15))
        shot("12-settings")
    }
}
