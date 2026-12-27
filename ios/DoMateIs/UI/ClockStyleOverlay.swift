import SwiftUI

/// Fullscreen live orbital clock style selector triggered by long-pressing the clock dial.
/// Mirrors Android's `ClockStyleOverlay` with blurred backdrop, dashed halo ring,
/// live zoomed clock preview, style name pill, and miniature dial glyph nodes.
struct ClockStyleOverlay: View {
    let clockFaces: [ClockFaceSpec]
    @Binding var selectedSpec: ClockFaceSpec
    let theme: AppTheme
    let mode: PomodoroMode
    let progress: Double
    let timeText: String
    let subtitleText: String
    let onSpecSelected: (ClockFaceSpec) -> Void
    let onDismiss: () -> Void

    @State private var appeared = false
    @State private var pillOpacity: Double = 1.0

    var body: some View {
        let accent = theme.accent(for: mode)

        GeometryReader { proxy in
            let hostW = proxy.size.width
            let hostH = proxy.size.height
            let minDim = min(hostW, hostH)
            let nodeSize: CGFloat = 52
            let safeMargin: CGFloat = 18
            let gapBetweenClockAndNode: CGFloat = 16
            let maxOrbit = (minDim / 2.0) - (nodeSize / 2.0) - safeMargin
            let baseClockSize: CGFloat = minDim < 500 ? 296 : 260
            let previewDiameter = max(
                min(baseClockSize * 0.76, (maxOrbit - nodeSize / 2.0 - gapBetweenClockAndNode) * 2.0),
                160
            )
            let orbitRadius = (previewDiameter / 2.0) + gapBetweenClockAndNode + (nodeSize / 2.0)
            let cx = hostW / 2.0
            let cy = hostH / 2.0

            ZStack {
                // Scrim (tapping outside applies & dismisses)
                theme.background.withAlpha(140.0 / 255.0)
                    .ignoresSafeArea()
                    .contentShape(Rectangle())
                    .onTapGesture { dismissWithAnimation() }

                // Dashed orbital halo ring
                Circle()
                    .stroke(
                        theme.textSecondary.withAlpha(65.0 / 255.0),
                        style: StrokeStyle(lineWidth: 1.2, dash: [4, 5])
                    )
                    .frame(width: orbitRadius * 2.0, height: orbitRadius * 2.0)
                    .position(x: cx, y: cy)
                    .scaleEffect(appeared ? 1.0 : 0.86)
                    .opacity(appeared ? 1.0 : 0.0)
                    .allowsHitTesting(false)

                // Active style name pill above halo
                Text(selectedSpec.label())
                    .font(.system(size: 14, weight: .medium))
                    .tracking(0.56)
                    .foregroundStyle(theme.textPrimary.color)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 9)
                    .background(
                        Capsule()
                            .fill(theme.surface.color)
                            .overlay(
                                Capsule().strokeBorder(theme.surfaceElevated.color, lineWidth: 1)
                            )
                    )
                    .position(x: cx, y: max(cy - orbitRadius - 52, 64))
                    .opacity(appeared ? pillOpacity : 0.0)
                    .allowsHitTesting(false)

                // Centered live clock preview (tap to apply & close)
                Button {
                    Haptics.tick()
                    dismissWithAnimation()
                } label: {
                    CircularTimerView(
                        spec: selectedSpec,
                        theme: theme,
                        mode: mode,
                        progress: progress,
                        timeText: timeText,
                        subtitleText: subtitleText
                    )
                    .frame(width: previewDiameter, height: previewDiameter)
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))
                .position(x: cx, y: cy)
                .scaleEffect(appeared ? 1.0 : 1.18)
                .accessibilityLabel(NSLocalizedString("clock_overlay_apply_desc", comment: ""))

                // Orbital glyph buttons
                let count = max(clockFaces.count, 1)
                let startAngleDeg = count == 4 ? -45.0 : -90.0
                let stepDeg = 360.0 / Double(count)

                ForEach(Array(clockFaces.enumerated()), id: \.element.id) { index, spec in
                    let angleRad = (startAngleDeg + stepDeg * Double(index)) * .pi / 180.0
                    let nodeX = cx + orbitRadius * CGFloat(cos(angleRad))
                    let nodeY = cy + orbitRadius * CGFloat(sin(angleRad))
                    let isSelected = spec.id == selectedSpec.id

                    Button {
                        Haptics.tick()
                        selectFace(spec)
                    } label: {
                        ClockGlyphView(
                            spec: spec,
                            strokeColor: isSelected ? accent : theme.textSecondary.color
                        )
                        .frame(width: 26, height: 26)
                        .frame(width: nodeSize, height: nodeSize)
                        .background(
                            Circle()
                                .fill(isSelected ? theme.surfaceElevated.color : theme.surface.color)
                                .overlay(
                                    Circle().strokeBorder(
                                        isSelected ? accent : theme.surfaceElevated.color,
                                        lineWidth: isSelected ? 2 : 1
                                    )
                                )
                        )
                    }
                    .buttonStyle(.plain)
                    .scaleEffect(appeared ? (isSelected ? 1.12 : 1.0) : 0.55)
                    .opacity(appeared ? 1.0 : 0.0)
                    .animation(
                        .spring(response: 0.30, dampingFraction: 0.72)
                            .delay(appeared ? 0.0 : 0.055 + Double(index) * 0.032),
                        value: appeared
                    )
                    .animation(.spring(response: 0.24, dampingFraction: 0.68), value: isSelected)
                    .position(x: nodeX, y: nodeY)
                    .accessibilityLabel(spec.label())
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }

                // Bottom hint label
                Text(NSLocalizedString("clock_overlay_hint", comment: ""))
                    .font(.system(size: 12))
                    .foregroundStyle(theme.textSecondary.color)
                    .position(x: cx, y: min(cy + orbitRadius + 56, hostH - 44))
                    .opacity(appeared ? 1.0 : 0.0)
                    .allowsHitTesting(false)
            }
            .frame(width: hostW, height: hostH)
        }
        .onAppear {
            withAnimation(.easeOut(duration: 0.24)) {
                appeared = true
            }
        }
    }

    private func selectFace(_ spec: ClockFaceSpec) {
        guard spec.id != selectedSpec.id else { return }
        withAnimation(.easeOut(duration: 0.08)) {
            pillOpacity = 0.35
        }
        selectedSpec = spec
        onSpecSelected(spec)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.08) {
            withAnimation(.easeOut(duration: 0.14)) {
                pillOpacity = 1.0
            }
        }
    }

    private func dismissWithAnimation() {
        withAnimation(.easeOut(duration: 0.19)) {
            appeared = false
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.20) {
            onDismiss()
        }
    }
}

/// Miniature preview glyph of a `ClockFaceSpec` inside each orbital node.
private struct ClockGlyphView: View {
    let spec: ClockFaceSpec
    let strokeColor: Color

    var body: some View {
        Canvas { context, size in
            let pad: CGFloat = 3.5
            let bounds = CGRect(x: pad, y: pad, width: size.width - pad * 2, height: size.height - pad * 2)
            let cx = size.width / 2.0
            let cy = size.height / 2.0
            let r = min(size.width, size.height) / 2.0 - pad
            let strokeWidth: CGFloat = spec.progressStrokeDp >= 7.5 ? 2.6 : 1.8

            let outline: Path
            switch spec.shape {
            case .circle:
                outline = Path(ellipseIn: bounds)
            case .squircle:
                let cr = max(bounds.width * CGFloat(spec.cornerRadiusRatio), 4.0)
                outline = Path(roundedRect: bounds, cornerRadius: cr, style: .continuous)
            }
            context.stroke(
                outline,
                with: .color(strokeColor),
                style: StrokeStyle(lineWidth: strokeWidth, lineCap: .round)
            )

            let tickCount: Int
            switch spec.tickStyle {
            case .watch60: tickCount = 8
            case .quarters12: tickCount = 4
            case .none: tickCount = 0
            }

            if tickCount > 0 {
                let outerR = r - 2.6
                let innerR = outerR - 2.4
                var ticks = Path()
                for i in 0..<tickCount {
                    let angle = -.pi / 2.0 + (2.0 * .pi * Double(i) / Double(tickCount))
                    let ca = CGFloat(cos(angle))
                    let sa = CGFloat(sin(angle))
                    ticks.move(to: CGPoint(x: cx + innerR * ca, y: cy + innerR * sa))
                    ticks.addLine(to: CGPoint(x: cx + outerR * ca, y: cy + outerR * sa))
                }
                context.stroke(
                    ticks,
                    with: .color(strokeColor),
                    style: StrokeStyle(lineWidth: 1.2, lineCap: .round)
                )
            }

            if spec.showTipDot {
                let dr: CGFloat = 2.2
                let dotRect = CGRect(x: cx - dr, y: bounds.minY - dr, width: dr * 2, height: dr * 2)
                context.fill(Path(ellipseIn: dotRect), with: .color(strokeColor))
            }
        }
        .accessibilityHidden(true)
    }
}
