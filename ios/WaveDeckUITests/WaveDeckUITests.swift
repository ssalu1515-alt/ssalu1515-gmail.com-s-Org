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

    func testCloudOpensAWebApp() {
        openTab("Cloud")
        shot("8-cloud")
        app.buttons.containing(NSPredicate(format: "label CONTAINS 'YouTube'")).firstMatch.tap()
        XCTAssertTrue(app.buttons["Close YouTube"].waitForExistence(timeout: 10))
        let content = app.webViews.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS[c] 'YouTube'"))
        XCTAssertTrue(content.element(boundBy: 0).waitForExistence(timeout: 60), "YouTube should load")
        sleep(5)
        shot("9-youtube")
        openTab("EQ")
        openTab("Cloud")
        XCTAssertTrue(app.buttons["Close YouTube"].waitForExistence(timeout: 5), "The web app should stay open")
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
