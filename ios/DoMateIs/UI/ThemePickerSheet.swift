import SwiftUI

/// Live-preview Themes & Settings bottom sheet (DIP: options injected from outside).
struct ThemePickerSheet: View {
    let themes: [AppTheme]
    let clockFaces: [ClockFaceSpec]
    @Binding var selectedTheme: AppTheme
    @Binding var selectedClockFace: ClockFaceSpec
    @Binding var selectedPreset: DurationPreset
    let soundSummaryText: String
    @Binding var rotationGesturesEnabled: Bool
    let onThemeSelected: (AppTheme) -> Void
    let onClockFaceSelected: (ClockFaceSpec) -> Void
    let onPresetSelected: (DurationPreset) -> Void
    let onOpenSoundSettings: () -> Void
    let onRotationGesturesToggled: (Bool) -> Void

    @Environment(\.dismiss) private var dismiss

    private let twoColumns = [
        GridItem(.flexible(), spacing: 8),
        GridItem(.flexible(), spacing: 8)
    ]

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(spacing: 0) {
                SheetDragHandle(theme: selectedTheme)

                // Header
                HStack {
                    Text(NSLocalizedString("theme_title", comment: ""))
                        .font(.system(size: 19.5, weight: .medium))
                        .foregroundStyle(selectedTheme.textPrimary.color)
                    Spacer()
                    SheetCloseButton(theme: selectedTheme) { dismiss() }
                }

                // 1. Theme selection
                SheetSectionLabel(
                    title: NSLocalizedString("section_themes", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.top, 6)
                .padding(.bottom, 8)

                LazyVGrid(columns: twoColumns, spacing: 8) {
                    ForEach(themes) { themeOption in
                        let isSelected = themeOption.id == selectedTheme.id
                        Button {
                            Haptics.tick()
                            selectedTheme = themeOption
                            onThemeSelected(themeOption)
                        } label: {
                            HStack(spacing: 10) {
                                Circle()
                                    .fill(themeOption.background.color)
                                    .frame(width: 20, height: 20)
                                    .overlay(
                                        Circle().strokeBorder(themeOption.focusAccent.color, lineWidth: 3)
                                    )
                                Text(themeOption.label())
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(selectedTheme.textPrimary.color)
                                    .lineLimit(1)
                                Spacer(minLength: 0)
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(isSelected ? selectedTheme.surfaceElevated.color : selectedTheme.background.color)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                                            .strokeBorder(
                                                isSelected ? selectedTheme.focusAccent.color : selectedTheme.surfaceElevated.color,
                                                lineWidth: isSelected ? 2 : 1
                                            )
                                    )
                            )
                        }
                        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.97))
                        .accessibilityAddTraits(isSelected ? .isSelected : [])
                    }
                }

                HairlineDivider(theme: selectedTheme, verticalMargin: 14)

                // 2. Clock style
                SheetSectionLabel(
                    title: NSLocalizedString("section_clock_style", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.bottom, 8)

                LazyVGrid(columns: twoColumns, spacing: 8) {
                    ForEach(clockFaces) { face in
                        let isSelected = face.id == selectedClockFace.id
                        Button {
                            guard face.id != selectedClockFace.id else { return }
                            Haptics.tick()
                            selectedClockFace = face
                            onClockFaceSelected(face)
                        } label: {
                            HStack(spacing: 10) {
                                clockShapeBadge(face: face, selected: isSelected)
                                    .frame(width: 18, height: 18)
                                Text(face.label())
                                    .font(.system(size: 13, weight: .medium))
                                    .foregroundStyle(selectedTheme.textPrimary.color)
                                    .lineLimit(1)
                                Spacer(minLength: 0)
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity, minHeight: 48)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(isSelected ? selectedTheme.surfaceElevated.color : selectedTheme.background.color)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                                            .strokeBorder(
                                                isSelected ? selectedTheme.focusAccent.color : selectedTheme.surfaceElevated.color,
                                                lineWidth: isSelected ? 2 : 1
                                            )
                                    )
                            )
                        }
                        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.97))
                        .accessibilityAddTraits(isSelected ? .isSelected : [])
                    }
                }

                HairlineDivider(theme: selectedTheme, verticalMargin: 14)

                // 3. Duration preset
                SheetSectionLabel(
                    title: NSLocalizedString("section_presets", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.bottom, 8)

                HStack(spacing: 8) {
                    ForEach(DurationPreset.allCases) { preset in
                        let isSelected = preset.id == selectedPreset.id
                        Button {
                            guard preset.id != selectedPreset.id else { return }
                            Haptics.tick()
                            selectedPreset = preset
                            onPresetSelected(preset)
                        } label: {
                            VStack(spacing: 2) {
                                Text(preset.localizedTitle)
                                    .font(.system(size: 12.5, weight: .medium))
                                    .foregroundStyle(isSelected ? selectedTheme.onAccent.color : selectedTheme.textPrimary.color)
                                    .lineLimit(1)
                                Text(preset.localizedSubtitle)
                                    .font(.system(size: 11))
                                    .foregroundStyle(isSelected ? selectedTheme.onAccent.color : selectedTheme.textSecondary.color)
                                    .lineLimit(1)
                            }
                            .padding(.horizontal, 8)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(isSelected ? selectedTheme.focusAccent.color : selectedTheme.background.color)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                                            .strokeBorder(selectedTheme.surfaceElevated.color, lineWidth: isSelected ? 0 : 1)
                                    )
                            )
                        }
                        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))
                        .accessibilityAddTraits(isSelected ? .isSelected : [])
                    }
                }

                HairlineDivider(theme: selectedTheme, verticalMargin: 14)

                // 4. Completion alert & volume
                SheetSectionLabel(
                    title: NSLocalizedString("section_sound", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.bottom, 6)

                Button {
                    Haptics.tick()
                    dismiss()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
                        onOpenSoundSettings()
                    }
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(NSLocalizedString("sound_modal_edit_title", comment: ""))
                                .font(.system(size: 14, weight: .medium))
                                .foregroundStyle(selectedTheme.textPrimary.color)
                            Text(soundSummaryText)
                                .font(.system(size: 12))
                                .foregroundStyle(selectedTheme.focusAccent.color)
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(selectedTheme.textSecondary.color)
                    }
                    .padding(.horizontal, 4)
                    .padding(.vertical, 8)
                    .frame(minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.98))

                HairlineDivider(theme: selectedTheme, verticalMargin: 12)

                // 5. Rotation gestures
                SheetSectionLabel(
                    title: NSLocalizedString("section_gestures", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.bottom, 6)

                Button {
                    Haptics.tick()
                    rotationGesturesEnabled.toggle()
                    onRotationGesturesToggled(rotationGesturesEnabled)
                } label: {
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(NSLocalizedString("gestures_title", comment: ""))
                                .font(.system(size: 14, weight: .medium))
                                .foregroundStyle(selectedTheme.textPrimary.color)
                                .multilineTextAlignment(.leading)
                            Text(NSLocalizedString("gestures_desc", comment: ""))
                                .font(.system(size: 11.5))
                                .foregroundStyle(selectedTheme.textSecondary.color)
                                .multilineTextAlignment(.leading)
                        }
                        Spacer(minLength: 4)
                        Text(NSLocalizedString(rotationGesturesEnabled ? "state_on" : "state_off", comment: ""))
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(rotationGesturesEnabled ? selectedTheme.onAccent.color : selectedTheme.textSecondary.color)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 7)
                            .background(
                                Capsule()
                                    .fill(rotationGesturesEnabled ? selectedTheme.focusAccent.color : selectedTheme.surfaceElevated.color)
                            )
                    }
                    .padding(.horizontal, 4)
                    .padding(.vertical, 8)
                    .frame(minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.98))

                HairlineDivider(theme: selectedTheme, verticalMargin: 12)

                // 6. Share & Feedback
                SheetSectionLabel(
                    title: NSLocalizedString("section_support", comment: ""),
                    color: selectedTheme.textSecondary.color
                )
                .padding(.bottom, 8)

                HStack(spacing: 10) {
                    ActionPillButton(
                        theme: selectedTheme,
                        systemImage: "square.and.arrow.up",
                        label: NSLocalizedString("action_share_app", comment: ""),
                        accessibilityLabelText: NSLocalizedString("action_share_app_desc", comment: "")
                    ) {
                        StoreActionHelper.shareApp()
                    }
                    ActionPillButton(
                        theme: selectedTheme,
                        systemImage: "star",
                        label: NSLocalizedString("action_rate_app", comment: ""),
                        accessibilityLabelText: NSLocalizedString("action_rate_app_desc", comment: "")
                    ) {
                        StoreActionHelper.requestAppRating()
                    }
                }

                // Done button
                Button {
                    Haptics.tick()
                    dismiss()
                } label: {
                    Text(NSLocalizedString("close", comment: ""))
                        .font(.system(size: 14.5, weight: .medium))
                        .foregroundStyle(selectedTheme.textPrimary.color)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(Capsule().fill(selectedTheme.surfaceElevated.color))
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.97))
                .padding(.top, 16)
            }
            .padding(.horizontal, 22)
            .padding(.bottom, 22)
            .frame(maxWidth: 480)
            .frame(maxWidth: .infinity)
        }
        .background(selectedTheme.surface.color.ignoresSafeArea())
        .presentationBackground(selectedTheme.surface.color)
        .presentationCornerRadius(28)
        .presentationDragIndicator(.hidden)
        .animation(.easeOut(duration: 0.28), value: selectedTheme.id)
    }

    @ViewBuilder
    private func clockShapeBadge(face: ClockFaceSpec, selected: Bool) -> some View {
        let color = selected ? selectedTheme.focusAccent.color : selectedTheme.textSecondary.color
        let lineWidth: CGFloat = face.progressStrokeDp >= 7.5 ? 3 : 2
        if face.shape == .circle {
            Circle().strokeBorder(color, lineWidth: lineWidth)
        } else {
            RoundedRectangle(cornerRadius: 5, style: .continuous).strokeBorder(color, lineWidth: lineWidth)
        }
    }
}
