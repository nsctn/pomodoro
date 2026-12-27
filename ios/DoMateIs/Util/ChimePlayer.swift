import AVFoundation
import Foundation
import UIKit

/// Mathematically synthesizes the 4 built-in PCM16/WAV chimes (matching Android sample-for-sample),
/// plays custom local audio with safe timeout/fallback, prepares `Library/Sounds/` notification WAVs,
/// and triggers gentle haptic vibration feedback.
final class ChimePlayer: NSObject, AVAudioPlayerDelegate, @unchecked Sendable {
    static let shared = ChimePlayer()

    static let sampleRate: Int = 22_050
    static let maxCustomAlarmSeconds: TimeInterval = 12.0
    static let maxCustomPreviewSeconds: TimeInterval = 8.0
    static let notificationSoundFileName = "domateis_alarm.wav"

    private let cacheLock = NSLock()
    private var pcmCache: [ChimeSound: [Int16]] = [:]

    private var activePlayer: AVAudioPlayer?
    private var stopWorkItem: DispatchWorkItem?
    private var completionCallback: (() -> Void)?
    private var fallbackOnError: (() -> Void)?

    private override init() {
        super.init()
    }

    // MARK: - Public API

    func playCompletionChime(
        soundEnabled: Bool,
        sound: ChimeSound = .zenChime,
        volumePercent: Int = PreferencesManager.defaultVolume,
        customFileURL: URL? = nil,
        onPlaybackFinished: (() -> Void)? = nil
    ) {
        vibrateGently()
        guard soundEnabled else {
            onPlaybackFinished?()
            return
        }

        if let customFileURL, FileManager.default.fileExists(atPath: customFileURL.path) {
            playCustomAudio(
                url: customFileURL,
                volumePercent: volumePercent,
                maxDuration: Self.maxCustomAlarmSeconds,
                onError: { [weak self] in
                    self?.playSynthesized(sound: sound, volumePercent: volumePercent, onFinished: onPlaybackFinished)
                },
                onFinished: onPlaybackFinished
            )
        } else {
            playSynthesized(sound: sound, volumePercent: volumePercent, onFinished: onPlaybackFinished)
        }
    }

    func playPreview(sound: ChimeSound, volumePercent: Int) {
        stopPreview()
        playSynthesized(sound: sound, volumePercent: volumePercent, onFinished: nil)
    }

    func playCustomPreview(
        fileURL: URL,
        volumePercent: Int,
        onError: (() -> Void)? = nil
    ) {
        stopPreview()
        playCustomAudio(
            url: fileURL,
            volumePercent: volumePercent,
            maxDuration: Self.maxCustomPreviewSeconds,
            onError: onError,
            onFinished: nil
        )
    }

    func vibratePreview() {
        stopPreview()
        vibrateGently()
    }

    func stopPreview() {
        DispatchQueue.main.async { [weak self] in
            self?.stopPreviewOnMain()
        }
    }

    func vibrateGently() {
        DispatchQueue.main.async {
            let first = UIImpactFeedbackGenerator(style: .medium)
            first.prepare()
            first.impactOccurred(intensity: 0.7)

            DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
                let second = UIImpactFeedbackGenerator(style: .medium)
                second.prepare()
                second.impactOccurred(intensity: 0.9)
            }
        }
    }

    /// Writes `Library/Sounds/domateis_alarm.wav` for `UNNotificationSound(named:)`.
    /// Returns `nil` when sound is disabled (silent mode).
    @discardableResult
    func prepareNotificationSoundFile(
        soundEnabled: Bool,
        sound: ChimeSound,
        volumePercent: Int,
        customConvertedWavURL: URL?
    ) -> String? {
        guard soundEnabled else { return nil }

        guard let soundsDir = Self.librarySoundsDirectory() else { return nil }
        try? FileManager.default.createDirectory(at: soundsDir, withIntermediateDirectories: true)
        let targetURL = soundsDir.appendingPathComponent(Self.notificationSoundFileName)

        let clampedVolume = min(max(volumePercent, PreferencesManager.minVolume), PreferencesManager.maxVolume)
        let gain = Float(clampedVolume) / 100.0

        if let customConvertedWavURL,
           FileManager.default.fileExists(atPath: customConvertedWavURL.path),
           Self.writeGainScaledWav(from: customConvertedWavURL, to: targetURL, gain: gain) {
            return Self.notificationSoundFileName
        }

        let pcm = cachedPCM(for: sound)
        let wavData = Self.encodeWav(pcm: pcm, sampleRate: Self.sampleRate, gain: gain)
        do {
            try wavData.write(to: targetURL, options: .atomic)
            return Self.notificationSoundFileName
        } catch {
            return nil
        }
    }

    static func librarySoundsDirectory() -> URL? {
        FileManager.default.urls(for: .libraryDirectory, in: .userDomainMask).first?
            .appendingPathComponent("Sounds", isDirectory: true)
    }

    // MARK: - Playback Internals

    private func stopPreviewOnMain() {
        stopWorkItem?.cancel()
        stopWorkItem = nil
        fallbackOnError = nil
        completionCallback = nil

        if let player = activePlayer {
            player.delegate = nil
            player.stop()
            activePlayer = nil
        }
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
        try? session.setActive(true)
    }

    private func playSynthesized(sound: ChimeSound, volumePercent: Int, onFinished: (() -> Void)?) {
        let clampedVolume = min(max(volumePercent, PreferencesManager.minVolume), PreferencesManager.maxVolume)
        let gain = Float(clampedVolume) / 100.0
        let pcm = cachedPCM(for: sound)
        let wavData = Self.encodeWav(pcm: pcm, sampleRate: Self.sampleRate, gain: 1.0)

        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.stopPreviewOnMain()
            self.configureAudioSession()

            do {
                let player = try AVAudioPlayer(data: wavData, fileTypeHint: AVFileType.wav.rawValue)
                player.volume = gain
                player.delegate = self
                self.completionCallback = onFinished
                self.activePlayer = player
                if !player.play() {
                    self.finishAndCleanup(triggerError: false)
                }
            } catch {
                self.finishAndCleanup(triggerError: false)
            }
        }
    }

    private func playCustomAudio(
        url: URL,
        volumePercent: Int,
        maxDuration: TimeInterval,
        onError: (() -> Void)?,
        onFinished: (() -> Void)?
    ) {
        let clampedVolume = min(max(volumePercent, PreferencesManager.minVolume), PreferencesManager.maxVolume)
        let gain = Float(clampedVolume) / 100.0

        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.stopPreviewOnMain()
            self.configureAudioSession()

            do {
                let player = try AVAudioPlayer(contentsOf: url)
                player.volume = gain
                player.delegate = self
                self.completionCallback = onFinished
                self.fallbackOnError = onError
                self.activePlayer = player

                guard player.play() else {
                    self.finishAndCleanup(triggerError: true)
                    return
                }

                let workItem = DispatchWorkItem { [weak self] in
                    self?.finishAndCleanup(triggerError: false)
                }
                self.stopWorkItem = workItem
                DispatchQueue.main.asyncAfter(deadline: .now() + maxDuration, execute: workItem)
            } catch {
                self.fallbackOnError = onError
                self.completionCallback = onFinished
                self.finishAndCleanup(triggerError: true)
            }
        }
    }

    private func finishAndCleanup(triggerError: Bool) {
        let errorHandler = triggerError ? fallbackOnError : nil
        let doneHandler = triggerError ? nil : completionCallback
        stopPreviewOnMain()

        if let errorHandler {
            errorHandler()
        } else {
            doneHandler?()
        }
    }

    func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        DispatchQueue.main.async { [weak self] in
            guard let self, self.activePlayer === player else { return }
            self.finishAndCleanup(triggerError: !flag)
        }
    }

    func audioPlayerDecodeErrorDidOccur(_ player: AVAudioPlayer, error: Error?) {
        DispatchQueue.main.async { [weak self] in
            guard let self, self.activePlayer === player else { return }
            self.finishAndCleanup(triggerError: true)
        }
    }

    // MARK: - Pure Synthesis & WAV Encoding

    private func cachedPCM(for sound: ChimeSound) -> [Int16] {
        cacheLock.lock()
        if let existing = pcmCache[sound] {
            cacheLock.unlock()
            return existing
        }
        cacheLock.unlock()

        let generated = Self.synthesize(sound)
        cacheLock.lock()
        pcmCache[sound] = generated
        cacheLock.unlock()
        return generated
    }

    static func synthesize(_ sound: ChimeSound) -> [Int16] {
        switch sound {
        case .zenChime: return synthesizeZenChime()
        case .crystalBell: return synthesizeCrystalBell()
        case .singingBowl: return synthesizeSingingBowl()
        case .softMarimba: return synthesizeSoftMarimba()
        }
    }

    /// Two-note balanced Zen chord (C5 -> G5).
    private static func synthesizeZenChime() -> [Int16] {
        let durationSec = 1.25
        let numSamples = Int(Double(sampleRate) * durationSec)
        var pcm = [Int16](repeating: 0, count: numSamples)
        let f1 = 523.25
        let f2 = 783.99
        let note2Start = Int(Double(sampleRate) * 0.22)

        for i in 0..<numSamples {
            let t1 = Double(i) / Double(sampleRate)
            let env1 = exp(-3.4 * t1) * (1.0 - exp(-90.0 * t1))
            var sample = sin(2.0 * .pi * f1 * t1) * env1 * 0.48

            if i >= note2Start {
                let t2 = Double(i - note2Start) / Double(sampleRate)
                let env2 = exp(-3.0 * t2) * (1.0 - exp(-90.0 * t2))
                sample += sin(2.0 * .pi * f2 * t2) * env2 * 0.42
            }
            pcm[i] = toPCM16(sample)
        }
        return pcm
    }

    /// Three-note crystal bell arpeggio (E5 -> B5 -> E6).
    private static func synthesizeCrystalBell() -> [Int16] {
        let durationSec = 1.35
        let numSamples = Int(Double(sampleRate) * durationSec)
        var pcm = [Int16](repeating: 0, count: numSamples)
        let notes = [659.25, 987.77, 1318.51]
        let starts = [0, Int(Double(sampleRate) * 0.16), Int(Double(sampleRate) * 0.32)]

        for i in 0..<numSamples {
            var sample = 0.0
            for n in notes.indices where i >= starts[n] {
                let t = Double(i - starts[n]) / Double(sampleRate)
                let env = exp(-4.2 * t) * (1.0 - exp(-140.0 * t))
                let fundamental = sin(2.0 * .pi * notes[n] * t)
                let shimmer = sin(2.0 * .pi * (notes[n] * 2.0) * t) * 0.22
                sample += (fundamental + shimmer) * env * 0.32
            }
            pcm[i] = toPCM16(sample)
        }
        return pcm
    }

    /// Deep warm resonant singing bowl (D4 + A4 + D5).
    private static func synthesizeSingingBowl() -> [Int16] {
        let durationSec = 1.65
        let numSamples = Int(Double(sampleRate) * durationSec)
        var pcm = [Int16](repeating: 0, count: numSamples)
        let f1 = 293.66
        let f2 = 440.00
        let f3 = 587.33

        for i in 0..<numSamples {
            let t = Double(i) / Double(sampleRate)
            let attack = 1.0 - exp(-28.0 * t)
            let decay = exp(-1.85 * t)
            let shimmer = 1.0 + 0.06 * sin(2.0 * .pi * 4.5 * t)
            let wave = sin(2.0 * .pi * f1 * t) * 0.46
                + sin(2.0 * .pi * f2 * t) * 0.28
                + sin(2.0 * .pi * f3 * t) * 0.18
            pcm[i] = toPCM16(wave * attack * decay * shimmer)
        }
        return pcm
    }

    /// Soft wooden marimba chord (F4 -> A4 -> C5 -> F5).
    private static func synthesizeSoftMarimba() -> [Int16] {
        let durationSec = 1.15
        let numSamples = Int(Double(sampleRate) * durationSec)
        var pcm = [Int16](repeating: 0, count: numSamples)
        let notes = [349.23, 440.00, 523.25, 698.46]
        let starts = [
            0,
            Int(Double(sampleRate) * 0.11),
            Int(Double(sampleRate) * 0.22),
            Int(Double(sampleRate) * 0.34)
        ]

        for i in 0..<numSamples {
            var sample = 0.0
            for n in notes.indices where i >= starts[n] {
                let t = Double(i - starts[n]) / Double(sampleRate)
                let env = exp(-7.2 * t) * (1.0 - exp(-180.0 * t))
                let woody = sin(2.0 * .pi * notes[n] * t)
                    + sin(2.0 * .pi * (notes[n] * 4.0) * t) * exp(-18.0 * t) * 0.18
                sample += woody * env * 0.36
            }
            pcm[i] = toPCM16(sample)
        }
        return pcm
    }

    private static func toPCM16(_ sample: Double) -> Int16 {
        let clamped = min(max(sample, -1.0), 1.0)
        return Int16(clamped * Double(Int16.max))
    }

    /// Encodes mono 16-bit PCM samples into a standard 44-byte RIFF/WAVE file buffer.
    static func encodeWav(pcm: [Int16], sampleRate: Int = sampleRate, gain: Float = 1.0) -> Data {
        let numChannels: UInt16 = 1
        let bitsPerSample: UInt16 = 16
        let byteRate = UInt32(sampleRate) * UInt32(numChannels) * UInt32(bitsPerSample / 8)
        let blockAlign = numChannels * (bitsPerSample / 8)
        let dataSize = UInt32(pcm.count * 2)
        let riffSize = 36 + dataSize

        var data = Data(capacity: 44 + Int(dataSize))

        func appendASCII(_ string: String) {
            data.append(contentsOf: string.utf8)
        }

        func appendLE<T: FixedWidthInteger>(_ value: T) {
            var le = value.littleEndian
            withUnsafeBytes(of: &le) { data.append(contentsOf: $0) }
        }

        appendASCII("RIFF")
        appendLE(riffSize)
        appendASCII("WAVE")
        appendASCII("fmt ")
        appendLE(UInt32(16))
        appendLE(UInt16(1)) // PCM
        appendLE(numChannels)
        appendLE(UInt32(sampleRate))
        appendLE(byteRate)
        appendLE(blockAlign)
        appendLE(bitsPerSample)
        appendASCII("data")
        appendLE(dataSize)

        let safeGain = Double(min(max(gain, 0.0), 1.0))
        for sample in pcm {
            let scaled = max(min(Double(sample) * safeGain, Double(Int16.max)), Double(Int16.min))
            appendLE(Int16(scaled))
        }
        return data
    }

    /// Reads an already-converted 16-bit PCM WAV file and writes a volume-scaled copy for notification playback.
    private static func writeGainScaledWav(from sourceURL: URL, to destinationURL: URL, gain: Float) -> Bool {
        guard let inputData = try? Data(contentsOf: sourceURL), inputData.count > 44 else {
            return false
        }
        let safeGain = Double(min(max(gain, 0.0), 1.0))
        var outputData = inputData
        outputData.withUnsafeMutableBytes { rawBuffer in
            guard let base = rawBuffer.baseAddress else { return }
            let headerSize = 44
            let sampleCount = (inputData.count - headerSize) / 2
            let samplePtr = base.advanced(by: headerSize).assumingMemoryBound(to: Int16.self)
            for i in 0..<sampleCount {
                let value = Double(Int16(littleEndian: samplePtr[i])) * safeGain
                let clamped = max(min(value, Double(Int16.max)), Double(Int16.min))
                samplePtr[i] = Int16(clamped).littleEndian
            }
        }
        do {
            try outputData.write(to: destinationURL, options: .atomic)
            return true
        } catch {
            return false
        }
    }
}
