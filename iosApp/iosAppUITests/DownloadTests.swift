import XCTest

/// Runs the real app in the simulator. CI serves the test video on localhost:8099.
final class DownloadTests: XCTestCase {
    /// Video and sound arrive as separate files, as on YouTube, so this also covers joining them.
    func testSavesVideoWithSeparateSound() {
        download("http://localhost:8099/clip.mpd", expecting: "Saved to Files")
    }

    func testShowsReadableError() {
        download("http://localhost:8099/missing.mp4", expecting: "404")
    }

    private func download(_ link: String, expecting result: String) {
        let app = XCUIApplication()
        app.launch()
        let field = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS 'Video link'")).firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 60), app.debugDescription)
        field.tap()
        sleep(2)
        app.typeText(link)
        app.descendants(matching: .any).matching(NSPredicate(format: "label == 'Download'")).firstMatch.tap()

        let message = app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", result)).firstMatch
        let found = message.waitForExistence(timeout: 180)
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.lifetime = .keepAlways
        add(screenshot)
        XCTAssertTrue(found, app.debugDescription)
    }
}
