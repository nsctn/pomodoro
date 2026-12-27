import XCTest
@testable import DoMateIs

final class ConfigRepositoryTests: XCTestCase {
    func testLoadsBundledThemesAndClockFaces() {
        let appBundle = Bundle(for: ThemeRepository.self)
        let themes = ThemeRepository.loadFromBundle(appBundle)
        let faces = ClockFaceRepository.loadFromBundle(appBundle)

        XCTAssertEqual(themes.count, 6)
        XCTAssertEqual(themes.first?.id, "midnight_ink")
        XCTAssertEqual(themes.first?.label(for: Locale(identifier: "tr")), "Gece Mürekkebi")
        XCTAssertEqual(themes.first?.label(for: Locale(identifier: "en")), "Midnight Ink")
        XCTAssertEqual(themes.first?.label(for: Locale(identifier: "de")), "Midnight Ink")

        XCTAssertEqual(faces.count, 4)
        XCTAssertEqual(faces.first?.id, "watch_classic")
        XCTAssertEqual(faces[2].shape, .squircle)
        XCTAssertEqual(faces[2].cornerRadiusRatio, 0.28, accuracy: 0.001)
    }

    func testClockFaceClampsOutOfRangeValues() {
        let json = """
        {
          "schemaVersion": 1,
          "clockFaces": [
            {
              "id": "extreme",
              "shape": "unknown_shape",
              "cornerRadiusRatio": 2.5,
              "trackStrokeDp": 0.1,
              "progressStrokeDp": 99.0,
              "tickStyle": "bad_style",
              "tipDotRadiusDp": -5.0,
              "timeTextSizeSp": 120.0,
              "timeWeight": "ultra"
            }
          ]
        }
        """.data(using: .utf8)!

        let faces = ClockFaceRepository.parse(data: json)
        XCTAssertEqual(faces.count, 1)
        let face = faces[0]
        XCTAssertEqual(face.shape, .circle)
        XCTAssertEqual(face.tickStyle, .watch60)
        XCTAssertEqual(face.timeWeight, .light)
        XCTAssertEqual(face.cornerRadiusRatio, 0.48, accuracy: 0.0001)
        XCTAssertEqual(face.trackStrokeDp, 1.0, accuracy: 0.0001)
        XCTAssertEqual(face.progressStrokeDp, 16.0, accuracy: 0.0001)
        XCTAssertEqual(face.tipDotRadiusDp, 0.0, accuracy: 0.0001)
        XCTAssertEqual(face.timeTextSizeSp, 76.0, accuracy: 0.0001)
    }

    func testInvalidThemeJSONReturnsEmptyArray() {
        let broken = "{ not json".data(using: .utf8)!
        XCTAssertTrue(ThemeRepository.parse(data: broken).isEmpty)
        XCTAssertTrue(ClockFaceRepository.parse(data: broken).isEmpty)
    }

    func testBooleanNumericFieldsFallBackToDefaults() {
        let json = """
        {
          "schemaVersion": 1,
          "clockFaces": [
            {
              "id": "bool_fields",
              "trackStrokeDp": true,
              "progressStrokeDp": false,
              "timeTextSizeSp": true
            }
          ]
        }
        """.data(using: .utf8)!

        let faces = ClockFaceRepository.parse(data: json)
        XCTAssertEqual(faces.count, 1)
        XCTAssertEqual(faces[0].trackStrokeDp, 3.5, accuracy: 0.0001)
        XCTAssertEqual(faces[0].progressStrokeDp, 6.5, accuracy: 0.0001)
        XCTAssertEqual(faces[0].timeTextSizeSp, 60.0, accuracy: 0.0001)
    }
}
