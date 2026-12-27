import SwiftUI
import UIKit

/// Haptic feedback helper matching Android's `CLOCK_TICK` and `LONG_PRESS` cues.
enum Haptics {
    @MainActor
    static func tick() {
        let generator = UISelectionFeedbackGenerator()
        generator.selectionChanged()
    }

    @MainActor
    static func longPress() {
        let generator = UIImpactFeedbackGenerator(style: .medium)
        generator.impactOccurred(intensity: 0.8)
    }
}

/// Tactile scale button style (90ms press down, 140ms release).
struct TactilePressButtonStyle: ButtonStyle {
    var pressedScale: CGFloat = 0.96

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? pressedScale : 1.0)
            .animation(
                .easeOut(duration: configuration.isPressed ? 0.09 : 0.14),
                value: configuration.isPressed
            )
    }
}

/// Hairline horizontal divider matching Android `UiEffects.hairlineDivider`.
struct HairlineDivider: View {
    let theme: AppTheme
    var verticalMargin: CGFloat = 12

    var body: some View {
        Rectangle()
            .fill(theme.surfaceElevated.withAlpha(theme.isLight ? 120.0 / 255.0 : 160.0 / 255.0))
            .frame(height: 0.8)
            .padding(.vertical, verticalMargin)
    }
}

/// Top grab handle for custom bottom sheets.
struct SheetDragHandle: View {
    let theme: AppTheme

    var body: some View {
        Capsule()
            .fill(theme.surfaceElevated.color)
            .frame(width: 38, height: 4)
            .padding(.top, 10)
            .padding(.bottom, 14)
    }
}

/// Calm uppercase section header used across sheets.
struct SheetSectionLabel: View {
    let title: String
    let color: Color

    var body: some View {
        Text(title.uppercased())
            .font(.system(size: 11, weight: .medium))
            .tracking(1.32)
            .foregroundStyle(color)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Bordered action pill button with SF Symbol icon + label (>=48pt touch target).
struct ActionPillButton: View {
    let theme: AppTheme
    let systemImage: String
    let label: String
    let accessibilityLabelText: String
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tick()
            action()
        } label: {
            HStack(spacing: 8) {
                Image(systemName: systemImage)
                    .font(.system(size: 15, weight: .medium))
                    .foregroundStyle(theme.focusAccent.color)
                Text(label)
                    .font(.system(size: 13.5, weight: .medium))
                    .foregroundStyle(theme.textPrimary.color)
                    .lineLimit(1)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(
                        theme.surfaceElevated.withAlpha(theme.isLight ? 110.0 / 255.0 : 150.0 / 255.0),
                        lineWidth: 1
                    )
            )
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))
        .accessibilityLabel(accessibilityLabelText)
    }
}

/// Circular `×` close button with 48pt minimum touch target.
struct SheetCloseButton: View {
    let theme: AppTheme
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tick()
            action()
        } label: {
            Image(systemName: "xmark")
                .font(.system(size: 15, weight: .medium))
                .foregroundStyle(theme.textSecondary.color)
                .frame(width: 48, height: 48)
                .contentShape(Circle())
        }
        .buttonStyle(TactilePressButtonStyle(pressedScale: 0.90))
        .accessibilityLabel(NSLocalizedString("action_close", comment: ""))
    }
}
