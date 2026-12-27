import SwiftUI

/// Animated vector splash overlay mirroring Android's `GifSplashOverlay` (1450ms + 300ms fade).
struct SplashOverlayView: View {
    let theme: AppTheme
    let duration: TimeInterval = 1.45
    let onFinished: () -> Void

    @State private var startDate = Date()
    @State private var opacity: Double = 1.0
    @State private var didFinish = false

    private static let coralColor = Color(.sRGB, red: 232.0 / 255.0, green: 116.0 / 255.0, blue: 97.0 / 255.0)
    private static let leafColor = Color(.sRGB, red: 92.0 / 255.0, green: 184.0 / 255.0, blue: 154.0 / 255.0)

    var body: some View {
        ZStack {
            theme.background.color
                .ignoresSafeArea()

            TimelineView(.animation) { timeline in
                let elapsed = timeline.date.timeIntervalSince(startDate)
                let drawDuration = max(duration * 0.78, 0.6)
                let t = min(max(elapsed / drawDuration, 0.0), 1.0)

                Canvas { context, size in
                    let dim = min(size.width, size.height)
                    guard dim > 0 else { return }

                    let cx = size.width / 2.0
                    let cy = size.height * 0.55
                    let radius = dim * 0.28
                    let stroke = radius * 0.175
                    let bounds = CGRect(
                        x: cx - radius,
                        y: cy - radius,
                        width: radius * 2.0,
                        height: radius * 2.0
                    )

                    // 1. Faint guide ring
                    let trackAlpha: Double
                    if t < 0.18 {
                        trackAlpha = (t / 0.18) * 0.35
                    } else if t < 0.65 {
                        trackAlpha = 0.35
                    } else if t < 0.90 {
                        trackAlpha = 0.35 * (1.0 - (t - 0.65) / 0.25)
                    } else {
                        trackAlpha = 0.0
                    }
                    if trackAlpha > 0.005 {
                        context.stroke(
                            Path(ellipseIn: bounds),
                            with: .color(theme.ringTrack.withAlpha(trackAlpha)),
                            style: StrokeStyle(lineWidth: stroke * 0.55)
                        )
                    }

                    // 2. Coral arc (-44 deg sweep +286 deg, easeOutCubic)
                    let arcPhase = min(max((t - 0.04) / 0.64, 0.0), 1.0)
                    let arcEased = easeOutCubic(arcPhase)
                    if arcEased > 0.002 {
                        var arc = Path()
                        arc.addArc(
                            center: CGPoint(x: cx, y: cy),
                            radius: radius,
                            startAngle: .degrees(-44.0),
                            endAngle: .degrees(-44.0 + 286.0 * arcEased),
                            clockwise: false
                        )
                        context.stroke(
                            arc,
                            with: .color(Self.coralColor),
                            style: StrokeStyle(lineWidth: stroke, lineCap: .round)
                        )
                    }

                    // 3. Leading coral dot (-61 deg, easeOutBack)
                    let dotPhase = min(max((t - 0.54) / 0.26, 0.0), 1.0)
                    if dotPhase > 0.002 {
                        let dotScale = max(easeOutBack(dotPhase), 0.0)
                        let dotRad = -61.0 * .pi / 180.0
                        let dotX = cx + radius * CGFloat(cos(dotRad))
                        let dotY = cy + radius * CGFloat(sin(dotRad))
                        let dotR = stroke * 0.52 * CGFloat(dotScale)
                        let dotRect = CGRect(x: dotX - dotR, y: dotY - dotR, width: dotR * 2, height: dotR * 2)
                        context.fill(
                            Path(ellipseIn: dotRect),
                            with: .color(Self.coralColor.opacity(min(dotPhase * 2.0, 1.0)))
                        )
                    }

                    // 4. Sage leaf (easeOutCubic scale + rotation)
                    let leafPhase = min(max((t - 0.64) / 0.32, 0.0), 1.0)
                    if leafPhase > 0.002 {
                        let leafEased = easeOutCubic(leafPhase)
                        let baseX = cx
                        let baseY = cy - radius * 1.13
                        let tipX = cx + radius * 0.44
                        let tipY = cy - radius * 1.57

                        var leaf = Path()
                        leaf.move(to: CGPoint(x: baseX, y: baseY))
                        leaf.addCurve(
                            to: CGPoint(x: tipX, y: tipY),
                            control1: CGPoint(x: baseX - radius * 0.02, y: baseY - radius * 0.28),
                            control2: CGPoint(x: tipX - radius * 0.24, y: tipY - radius * 0.02)
                        )
                        leaf.addCurve(
                            to: CGPoint(x: baseX, y: baseY),
                            control1: CGPoint(x: tipX + radius * 0.02, y: tipY + radius * 0.26),
                            control2: CGPoint(x: baseX + radius * 0.28, y: baseY + radius * 0.02)
                        )
                        leaf.closeSubpath()

                        let scale = 0.62 + 0.38 * leafEased
                        let rotation = -10.0 * (1.0 - leafEased)
                        context.drawLayer { layer in
                            layer.translateBy(x: baseX, y: baseY)
                            layer.rotate(by: .degrees(rotation))
                            layer.scaleBy(x: scale, y: scale)
                            layer.translateBy(x: -baseX, y: -baseY)
                            layer.fill(leaf, with: .color(Self.leafColor.opacity(leafEased)))
                        }
                    }
                }
                .frame(width: 220, height: 220)
            }
        }
        .opacity(opacity)
        .allowsHitTesting(true)
        .onAppear {
            startDate = Date()
            DispatchQueue.main.asyncAfter(deadline: .now() + duration) {
                guard !didFinish else { return }
                withAnimation(.easeOut(duration: 0.30)) {
                    opacity = 0.0
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.31) {
                    guard !didFinish else { return }
                    didFinish = true
                    onFinished()
                }
            }
        }
    }

    private func easeOutCubic(_ t: Double) -> Double {
        let u = 1.0 - t
        return 1.0 - u * u * u
    }

    private func easeOutBack(_ t: Double) -> Double {
        let c1 = 1.55
        let c3 = c1 + 1.0
        let u = t - 1.0
        return 1.0 + c3 * u * u * u + c1 * u * u
    }
}
