import SwiftUI
import UniformTypeIdentifiers

/// First-launch alert preference sheet (default: Silent · Vibration) and settings editor.
/// Supports the 4 built-in synthesized chimes, local device audio import via `.fileImporter`,
/// volume preview slider, and safe fallback on corrupt audio files.
struct SoundPreferenceSheet: View {
    let theme: AppTheme
    let prefs: PreferencesManager
    let isFirstLaunch: Bool
    let onSaved: () -> Void

    @Environment(\.dismiss) private var dismiss

    private let initialCustomFileName: String?

    @State private var isSoundSelected: Bool
    @State private var selectedChime: ChimeSound
    @State private var selectedVolume: Double
    @State private var useCustomSound: Bool
    @State private var customFileName: String?
    @State private var customDisplayName: String?
    @State private var stagedImportedFileNames: [String] = []
    @State private var showFileImporter = false
    @State private var errorMessage: String?
    @State private var savedExplicitly = false

    private let twoColumns = [
        GridItem(.flexible(), spacing: 8),
        GridItem(.flexible(), spacing: 8)
    ]

    init(
        theme: AppTheme,
        prefs: PreferencesManager,
        isFirstLaunch: Bool,
        onSaved: @escaping () -> Void
    ) {
        self.theme = theme
        self.prefs = prefs
        self.isFirstLaunch = isFirstLaunch
        self.onSaved = onSaved
        self.initialCustomFileName = prefs.customSoundFileName

        let initialSoundEnabled = (isFirstLaunch && !prefs.onboardingCompleted) ? false : prefs.soundEnabled
        _isSoundSelected = State(initialValue: initialSoundEnabled)
        _selectedChime = State(initialValue: prefs.selectedChime)
        _selectedVolume = State(initialValue: Double(prefs.soundVolume))
        _useCustomSound = State(initialValue: prefs.useCustomSound)
        _customFileName = State(initialValue: prefs.customSoundFileName)
        _customDisplayName = State(initialValue: prefs.customSoundName)
    }

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(spacing: 0) {
                SheetDragHandle(theme: theme)

                // Header
                HStack {
                    Text(NSLocalizedString(isFirstLaunch ? "onboarding_title" : "sound_modal_edit_title", comment: ""))
                        .font(.system(size: 19.5, weight: .medium))
                        .foregroundStyle(theme.textPrimary.color)
                    Spacer()
                    if !isFirstLaunch {
                        SheetCloseButton(theme: theme) { dismiss() }
                    }
                }

                Text(NSLocalizedString("onboarding_subtitle", comment: ""))
                    .font(.system(size: 13))
                    .foregroundStyle(theme.textSecondary.color)
                    .lineSpacing(3)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 4)
                    .padding(.bottom, 14)

                // Silent · Vibration option card
                optionCard(
                    systemImage: "iphone.radiowaves.left.and.right",
                    title: NSLocalizedString("alert_option_silent_title", comment: ""),
                    badge: NSLocalizedString("alert_option_silent_badge", comment: ""),
                    description: NSLocalizedString("alert_option_silent_desc", comment: ""),
                    isActive: !isSoundSelected
                ) {
                    Haptics.tick()
                    isSoundSelected = false
                    ChimePlayer.shared.vibratePreview()
                }

                // Sound Notification option card
                optionCard(
                    systemImage: "speaker.wave.2",
                    title: NSLocalizedString("alert_option_sound_title", comment: ""),
                    badge: nil,
                    description: NSLocalizedString("alert_option_sound_desc", comment: ""),
                    isActive: isSoundSelected
                ) {
                    Haptics.tick()
                    let wasSelected = isSoundSelected
                    isSoundSelected = true
                    if !wasSelected {
                        playCurrentSelectionPreview()
                    }
                }
                .padding(.top, 10)

                // Optional chime, device audio & volume section
                if isSoundSelected {
                    VStack(spacing: 0) {
                        SheetSectionLabel(
                            title: NSLocalizedString("sound_optional_header", comment: ""),
                            color: theme.textSecondary.color
                        )
                        .padding(.bottom, 8)

                        // 2x2 chime grid
                        LazyVGrid(columns: twoColumns, spacing: 8) {
                            ForEach(ChimeSound.allCases) { chime in
                                let active = !useCustomSound && chime == selectedChime
                                Button {
                                    Haptics.tick()
                                    useCustomSound = false
                                    selectedChime = chime
                                    ChimePlayer.shared.playPreview(sound: chime, volumePercent: Int(selectedVolume))
                                } label: {
                                    Text(chime.localizedTitle)
                                        .font(.system(size: 12.5, weight: .medium))
                                        .foregroundStyle(active ? theme.onAccent.color : theme.textPrimary.color)
                                        .lineLimit(1)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 10)
                                        .frame(maxWidth: .infinity, minHeight: 48)
                                        .background(
                                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                                .fill(active ? theme.focusAccent.color : theme.background.color)
                                                .overlay(
                                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                                        .strokeBorder(theme.surfaceElevated.color, lineWidth: active ? 0 : 1)
                                                )
                                        )
                                }
                                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))
                                .accessibilityAddTraits(active ? .isSelected : [])
                            }
                        }

                        // Custom device audio row
                        let customActive = useCustomSound && !(customFileName?.isEmpty ?? true)
                        HStack(spacing: 4) {
                            Button {
                                Haptics.tick()
                                ChimePlayer.shared.stopPreview()
                                showFileImporter = true
                            } label: {
                                Text(customRowTitle(customActive: customActive))
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(customActive ? theme.onAccent.color : theme.textPrimary.color)
                                    .lineLimit(1)
                                    .truncationMode(.tail)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(.leading, 14)
                                    .padding(.vertical, 12)
                                    .frame(minHeight: 48)
                                    .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)

                            if customActive {
                                Button {
                                    Haptics.tick()
                                    // Defer deleting the saved file & notification WAV until Save is pressed.
                                    useCustomSound = false
                                    customFileName = nil
                                    customDisplayName = nil
                                    ChimePlayer.shared.playPreview(sound: selectedChime, volumePercent: Int(selectedVolume))
                                } label: {
                                    Image(systemName: "xmark")
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundStyle(theme.onAccent.color)
                                        .frame(width: 48, height: 48)
                                        .contentShape(Circle())
                                }
                                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.90))
                                .accessibilityLabel(NSLocalizedString("sound_custom_clear", comment: ""))
                            }
                        }
                        .background(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .fill(customActive ? theme.focusAccent.color : theme.background.color)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .strokeBorder(theme.surfaceElevated.color, lineWidth: customActive ? 0 : 1)
                                )
                        )
                        .padding(.top, 10)

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 11.5))
                                .foregroundStyle(theme.focusAccent.color)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.top, 6)
                        }

                        // Volume row
                        VStack(spacing: 4) {
                            HStack(spacing: 10) {
                                Text(NSLocalizedString("sound_volume_label", comment: ""))
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(theme.textPrimary.color)
                                Spacer()
                                Text(formatPercent(Int(selectedVolume)))
                                    .font(.system(size: 13, weight: .medium))
                                    .monospacedDigit()
                                    .foregroundStyle(theme.focusAccent.color)
                                Button {
                                    Haptics.tick()
                                    playCurrentSelectionPreview()
                                } label: {
                                    Text(NSLocalizedString("sound_preview_action", comment: ""))
                                        .font(.system(size: 12, weight: .medium))
                                        .foregroundStyle(theme.textPrimary.color)
                                        .padding(.horizontal, 16)
                                        .padding(.vertical, 10)
                                        .frame(minWidth: 48, minHeight: 48)
                                        .background(Capsule().fill(theme.surfaceElevated.color))
                                }
                                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.94))
                            }

                            Slider(
                                value: $selectedVolume,
                                in: Double(PreferencesManager.minVolume)...Double(PreferencesManager.maxVolume),
                                step: 1,
                                onEditingChanged: { editing in
                                    if !editing {
                                        playCurrentSelectionPreview()
                                    }
                                }
                            )
                            .tint(theme.focusAccent.color)
                            .frame(minHeight: 48)
                            .accessibilityLabel(NSLocalizedString("sound_volume_label", comment: ""))
                        }
                        .padding(.top, 12)
                    }
                    .padding(.top, 14)
                    .transition(.opacity.combined(with: .move(edge: .top)))
                }

                if isFirstLaunch {
                    Text(NSLocalizedString("onboarding_perm_hint", comment: ""))
                        .font(.system(size: 11.5))
                        .foregroundStyle(theme.textSecondary.color)
                        .lineSpacing(2.5)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 4)
                        .padding(.top, 14)
                }

                // Confirm button
                Button {
                    Haptics.tick()
                    persistAndNotify()
                    dismiss()
                } label: {
                    Text(NSLocalizedString(isFirstLaunch ? "onboarding_confirm" : "sound_save_action", comment: ""))
                        .font(.system(size: 14.5, weight: .medium))
                        .foregroundStyle(theme.onAccent.color)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .background(Capsule().fill(theme.focusAccent.color))
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.97))
                .padding(.top, 18)
            }
            .padding(.horizontal, 22)
            .padding(.bottom, 22)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .background(theme.surface.color.ignoresSafeArea())
        .presentationBackground(theme.surface.color)
        .presentationCornerRadius(28)
        .presentationDragIndicator(.hidden)
        .interactiveDismissDisabled(isFirstLaunch)
        .fileImporter(
            isPresented: $showFileImporter,
            allowedContentTypes: [.audio],
            allowsMultipleSelection: false
        ) { result in
            handleFileImport(result)
        }
        .onDisappear {
            ChimePlayer.shared.stopPreview()
            if isFirstLaunch && !savedExplicitly {
                persistAndNotify()
            } else if !savedExplicitly {
                // Dismissed without saving: remove only newly staged imports, keep saved audio intact.
                for staged in stagedImportedFileNames {
                    AudioDocumentHelper.removeCustomSoundFile(fileName: staged)
                }
            }
        }
        .animation(.easeOut(duration: 0.2), value: isSoundSelected)
    }

    private func optionCard(
        systemImage: String,
        title: String,
        badge: String?,
        description: String,
        isActive: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(isActive ? theme.focusAccent.color : theme.surfaceElevated.color)
                        .frame(width: 36, height: 36)
                    Image(systemName: systemImage)
                        .font(.system(size: 15, weight: .medium))
                        .foregroundStyle(isActive ? theme.onAccent.color : theme.textSecondary.color)
                }

                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 8) {
                        Text(title)
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(theme.textPrimary.color)
                        if let badge {
                            Text(badge)
                                .font(.system(size: 10.5, weight: .medium))
                                .foregroundStyle(theme.focusAccent.color)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 2)
                                .background(Capsule().fill(theme.surfaceElevated.color))
                        }
                    }
                    Text(description)
                        .font(.system(size: 12))
                        .foregroundStyle(theme.textSecondary.color)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .fill(isActive ? theme.surfaceElevated.color : theme.background.color)
                    .overlay(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .strokeBorder(
                                isActive ? theme.focusAccent.color : theme.surfaceElevated.color,
                                lineWidth: isActive ? 2 : 1
                            )
                    )
            )
        }
        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.98))
        .accessibilityAddTraits(isActive ? .isSelected : [])
    }

    private func customRowTitle(customActive: Bool) -> String {
        if customActive {
            let name = (customDisplayName?.isEmpty == false ? customDisplayName! : nil)
                ?? NSLocalizedString("sound_custom_fallback_name", comment: "")
            return String(format: NSLocalizedString("sound_custom_selected", comment: ""), name)
        }
        return NSLocalizedString("sound_custom_pick", comment: "")
    }

    private func formatPercent(_ value: Int) -> String {
        let isTurkish = Locale.current.language.languageCode?.identifier == "tr"
        return isTurkish ? "%\(value)" : "\(value)%"
    }

    private func playCurrentSelectionPreview() {
        let vol = Int(selectedVolume)
        if useCustomSound, let url = AudioDocumentHelper.customSoundURL(forFileName: customFileName) {
            ChimePlayer.shared.playCustomPreview(fileURL: url, volumePercent: vol) {
                errorMessage = NSLocalizedString("sound_custom_error", comment: "")
                useCustomSound = false
                ChimePlayer.shared.playPreview(sound: selectedChime, volumePercent: vol)
            }
        } else {
            ChimePlayer.shared.playPreview(sound: selectedChime, volumePercent: vol)
        }
    }

    private func handleFileImport(_ result: Result<[URL], Error>) {
        errorMessage = nil
        guard case .success(let urls) = result, let pickedURL = urls.first else {
            return
        }
        do {
            let imported = try AudioDocumentHelper.importAudio(
                from: pickedURL,
                replacingOldFileName: nil,
                convertForNotification: false
            )
            stagedImportedFileNames.append(imported.fileName)
            customFileName = imported.fileName
            customDisplayName = imported.displayName
            useCustomSound = true
            playCurrentSelectionPreview()
        } catch {
            errorMessage = NSLocalizedString("sound_custom_error", comment: "")
            useCustomSound = false
            ChimePlayer.shared.playPreview(sound: selectedChime, volumePercent: Int(selectedVolume))
        }
    }

    private func persistAndNotify() {
        guard !savedExplicitly else { return }
        savedExplicitly = true
        prefs.soundEnabled = isSoundSelected
        prefs.selectedChime = selectedChime
        prefs.soundVolume = Int(selectedVolume)

        let finalFileName = (useCustomSound && !(customFileName?.isEmpty ?? true)) ? customFileName : nil

        // Clean up any staged files that were not chosen.
        for staged in stagedImportedFileNames where staged != finalFileName {
            AudioDocumentHelper.removeCustomSoundFile(fileName: staged)
        }

        // Remove the previously saved file only when it differs from the newly saved selection.
        if let initial = initialCustomFileName, !initial.isEmpty, initial != finalFileName {
            AudioDocumentHelper.removeCustomSoundFile(fileName: initial)
        }

        // Sync the background notification WAV atomically with the committed selection.
        if let finalFileName, let url = AudioDocumentHelper.customSoundURL(forFileName: finalFileName) {
            if finalFileName != initialCustomFileName || AudioDocumentHelper.customNotificationWavURL().map({ !FileManager.default.fileExists(atPath: $0.path) }) == true {
                AudioDocumentHelper.convertToNotificationWav(sourceURL: url)
            }
        } else {
            AudioDocumentHelper.removeCustomNotificationWav()
        }

        prefs.useCustomSound = (finalFileName != nil)
        prefs.customSoundFileName = finalFileName
        prefs.customSoundName = finalFileName != nil ? customDisplayName : nil
        prefs.onboardingCompleted = true
        onSaved()
    }
}
