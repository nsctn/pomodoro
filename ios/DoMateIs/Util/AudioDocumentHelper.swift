import AVFoundation
import Foundation

/// Imports a user-picked local audio file into Application Support, resolves a clean display name,
/// and prepares a <=12s 22050Hz mono PCM16 WAV copy in `Library/Sounds/` for background notifications.
enum AudioDocumentHelper {
    static let customNotificationWavFileName = "domateis_custom_alarm.wav"

    struct ImportedAudio {
        let fileName: String
        let displayName: String
        let fileURL: URL
    }

    static func customSoundsDirectory() -> URL? {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first?
            .appendingPathComponent("CustomSounds", isDirectory: true)
    }

    static func customSoundURL(forFileName fileName: String?) -> URL? {
        guard let fileName, !fileName.isEmpty, let dir = customSoundsDirectory() else {
            return nil
        }
        return dir.appendingPathComponent(fileName)
    }

    static func customNotificationWavURL() -> URL? {
        ChimePlayer.librarySoundsDirectory()?
            .appendingPathComponent(customNotificationWavFileName)
    }

    static func resolveDisplayName(from url: URL) -> String {
        let base = url.deletingPathExtension().lastPathComponent
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if !base.isEmpty {
            return base
        }
        let full = url.lastPathComponent.trimmingCharacters(in: .whitespacesAndNewlines)
        return full.isEmpty ? NSLocalizedString("sound_custom_fallback_name", comment: "") : full
    }

    static func importAudio(
        from sourceURL: URL,
        replacingOldFileName: String? = nil,
        convertForNotification: Bool = false
    ) throws -> ImportedAudio {
        let didStartAccessing = sourceURL.startAccessingSecurityScopedResource()
        defer {
            if didStartAccessing {
                sourceURL.stopAccessingSecurityScopedResource()
            }
        }

        guard let targetDir = customSoundsDirectory() else {
            throw NSError(domain: "DoMateIs.AudioImport", code: 1)
        }
        let fm = FileManager.default
        try fm.createDirectory(at: targetDir, withIntermediateDirectories: true)

        let ext = sourceURL.pathExtension.isEmpty ? "m4a" : sourceURL.pathExtension.lowercased()
        let newFileName = "\(UUID().uuidString).\(ext)"
        let destinationURL = targetDir.appendingPathComponent(newFileName)
        try fm.copyItem(at: sourceURL, to: destinationURL)

        if let old = replacingOldFileName, !old.isEmpty, old != newFileName {
            let oldURL = targetDir.appendingPathComponent(old)
            try? fm.removeItem(at: oldURL)
        }

        if convertForNotification {
            convertToNotificationWav(sourceURL: destinationURL)
        }

        return ImportedAudio(
            fileName: newFileName,
            displayName: resolveDisplayName(from: sourceURL),
            fileURL: destinationURL
        )
    }

    static func removeCustomSoundFile(fileName: String?) {
        if let url = customSoundURL(forFileName: fileName) {
            try? FileManager.default.removeItem(at: url)
        }
    }

    static func removeCustomNotificationWav() {
        if let wavURL = customNotificationWavURL() {
            try? FileManager.default.removeItem(at: wavURL)
        }
    }

    static func removeCustomSound(fileName: String?) {
        removeCustomSoundFile(fileName: fileName)
        removeCustomNotificationWav()
    }

    /// Converts up to 12 seconds of a local audio file into mono 22050Hz PCM16 WAV for `UNNotificationSound`.
    /// Removes any previously converted WAV first so a failed conversion never leaves stale audio behind.
    @discardableResult
    static func convertToNotificationWav(sourceURL: URL) -> URL? {
        guard let soundsDir = ChimePlayer.librarySoundsDirectory(),
              let outputURL = customNotificationWavURL() else {
            return nil
        }

        try? FileManager.default.removeItem(at: outputURL)

        do {
            try FileManager.default.createDirectory(at: soundsDir, withIntermediateDirectories: true)
            let inputFile = try AVAudioFile(forReading: sourceURL)
            let inputFormat = inputFile.processingFormat

            guard let targetFormat = AVAudioFormat(
                commonFormat: .pcmFormatInt16,
                sampleRate: Double(ChimePlayer.sampleRate),
                channels: 1,
                interleaved: true
            ),
            let converter = AVAudioConverter(from: inputFormat, to: targetFormat) else {
                return nil
            }

            let maxInputFrames = AVAudioFramePosition(
                Double(ChimePlayer.maxCustomAlarmSeconds) * inputFormat.sampleRate
            )
            let framesToRead = min(inputFile.length, maxInputFrames)
            guard framesToRead > 0 else { return nil }

            let maxOutputFrames = AVAudioFrameCount(
                Double(ChimePlayer.maxCustomAlarmSeconds) * targetFormat.sampleRate
            ) + 1024

            var pcmSamples: [Int16] = []
            pcmSamples.reserveCapacity(Int(maxOutputFrames))

            let inputChunkSize: AVAudioFrameCount = 4096
            var remainingInputFrames = framesToRead

            while remainingInputFrames > 0 && pcmSamples.count < Int(maxOutputFrames) {
                let count = AVAudioFrameCount(min(AVAudioFramePosition(inputChunkSize), remainingInputFrames))
                guard let inputBuffer = AVAudioPCMBuffer(pcmFormat: inputFormat, frameCapacity: count) else {
                    break
                }
                try inputFile.read(into: inputBuffer, frameCount: count)
                if inputBuffer.frameLength == 0 { break }
                remainingInputFrames -= AVAudioFramePosition(inputBuffer.frameLength)

                let ratio = targetFormat.sampleRate / inputFormat.sampleRate
                let estimatedOutput = AVAudioFrameCount(Double(inputBuffer.frameLength) * ratio) + 64
                guard let outputBuffer = AVAudioPCMBuffer(pcmFormat: targetFormat, frameCapacity: estimatedOutput) else {
                    break
                }

                var provided = false
                var convertError: NSError?
                converter.convert(to: outputBuffer, error: &convertError) { _, outStatus in
                    if provided {
                        outStatus.pointee = .noDataNow
                        return nil
                    }
                    provided = true
                    outStatus.pointee = .haveData
                    return inputBuffer
                }

                if let channelData = outputBuffer.int16ChannelData {
                    let frameCount = Int(outputBuffer.frameLength)
                    let bufferPointer = UnsafeBufferPointer(start: channelData[0], count: frameCount)
                    pcmSamples.append(contentsOf: bufferPointer)
                }
            }

            guard !pcmSamples.isEmpty else { return nil }
            let limit = Int(Double(ChimePlayer.sampleRate) * ChimePlayer.maxCustomAlarmSeconds)
            if pcmSamples.count > limit {
                pcmSamples.removeSubrange(limit..<pcmSamples.count)
            }
            let wavData = ChimePlayer.encodeWav(pcm: pcmSamples, sampleRate: ChimePlayer.sampleRate, gain: 1.0)
            try wavData.write(to: outputURL, options: .atomic)
            return outputURL
        } catch {
            return nil
        }
    }
}
