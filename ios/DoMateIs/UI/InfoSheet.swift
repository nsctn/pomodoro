import SwiftUI

/// Editorial sheet explaining the origin of DoMateIs, the Pomodoro technique,
/// quick gestures, privacy principles, and Share/Rate actions.
struct InfoSheet: View {
    let theme: AppTheme
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(spacing: 0) {
                SheetDragHandle(theme: theme)

                // Header
                HStack(spacing: 10) {
                    BrandMarkView()
                        .frame(width: 32, height: 32)
                    Text(NSLocalizedString("info_dialog_title", comment: ""))
                        .font(.system(size: 19.5, weight: .medium))
                        .foregroundStyle(theme.textPrimary.color)
                    Spacer()
                    SheetCloseButton(theme: theme) { dismiss() }
                }
                .padding(.bottom, 10)

                // 1. Origin
                section(
                    title: NSLocalizedString("info_section_origin", comment: ""),
                    lines: [NSLocalizedString("info_origin_body", comment: "")],
                    textColor: theme.textPrimary.color
                )

                HairlineDivider(theme: theme, verticalMargin: 14)

                // 2. How to use
                section(
                    title: NSLocalizedString("info_section_how", comment: ""),
                    lines: [
                        NSLocalizedString("info_step_1", comment: ""),
                        NSLocalizedString("info_step_2", comment: ""),
                        NSLocalizedString("info_step_3", comment: "")
                    ],
                    textColor: theme.textPrimary.color
                )

                HairlineDivider(theme: theme, verticalMargin: 14)

                // 3. Quick gestures
                section(
                    title: NSLocalizedString("info_section_tips", comment: ""),
                    lines: [NSLocalizedString("info_tips_body", comment: "")],
                    textColor: theme.textSecondary.color
                )

                HairlineDivider(theme: theme, verticalMargin: 14)

                // 4. Privacy & Offline
                section(
                    title: NSLocalizedString("info_section_privacy", comment: ""),
                    lines: [NSLocalizedString("info_privacy_body", comment: "")],
                    textColor: theme.textSecondary.color
                )

                HairlineDivider(theme: theme, verticalMargin: 14)

                // 5. Share & Rate
                HStack(spacing: 10) {
                    ActionPillButton(
                        theme: theme,
                        systemImage: "square.and.arrow.up",
                        label: NSLocalizedString("action_share_app", comment: ""),
                        accessibilityLabelText: NSLocalizedString("action_share_app_desc", comment: "")
                    ) {
                        StoreActionHelper.shareApp()
                    }
                    ActionPillButton(
                        theme: theme,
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
                        .foregroundStyle(theme.textPrimary.color)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(Capsule().fill(theme.surfaceElevated.color))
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
    }

    private func section(title: String, lines: [String], textColor: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            SheetSectionLabel(title: title, color: theme.focusAccent.color)
            ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                Text(line)
                    .font(.system(size: 13.5))
                    .foregroundStyle(textColor)
                    .lineSpacing(3.5)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }
}
