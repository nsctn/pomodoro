import XCTest
@testable import DoMateIs

final class ChimeSynthesizerTests: XCTestCase {
    func testAllChimesProduceValidNonSilentPCMAndWav() {
        for sound in ChimeSound.allCases {
            let pcm = ChimePlayer.synthesize(sound)
            XCTAssertGreaterThan(pcm.count, ChimePlayer.sampleRate)

            let maxAmp = pcm.map { abs(Int($0)) }.max() ?? 0
            XCTAssertGreaterThan(maxAmp, 2000, "Expected audible waveform for \(sound.rawValue)")

            let wav = ChimePlayer.encodeWav(pcm: pcm, sampleRate: ChimePlayer.sampleRate, gain: 0.75)
            XCTAssertEqual(wav.count, 44 + pcm.count * 2)
            XCTAssertEqual(String(data: wav.subdata(in: 0..<4), encoding: .ascii), "RIFF")
            XCTAssertEqual(String(data: wav.subdata(in: 8..<12), encoding: .ascii), "WAVE")
            XCTAssertEqual(String(data: wav.subdata(in: 12..<16), encoding: .ascii), "fmt ")
            XCTAssertEqual(String(data: wav.subdata(in: 36..<40), encoding: .ascii), "data")
        }
    }
}
