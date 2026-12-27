import SwiftUI

/// Minimalist geometric DoMateIs brand mark matching Android's `ic_brand_mark.xml`
/// (coral focus arc, leading dot, and sage leaf).
struct BrandMarkView: View {
    static let coralColor = Color(.sRGB, red: 232.0 / 255.0, green: 116.0 / 255.0, blue: 97.0 / 255.0)
    static let leafColor = Color(.sRGB, red: 92.0 / 255.0, green: 184.0 / 255.0, blue: 154.0 / 255.0)

    var body: some View {
        Canvas { context, size in
            let s = min(size.width, size.height)
            guard s > 0 else { return }

            let scale = s / 48.0
            let ox = (size.width - s) / 2.0
            let oy = (size.height - s) / 2.0
            func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
                CGPoint(x: ox + x * scale, y: oy + y * scale)
            }

            let center = pt(24.0, 26.4)
            let radius = 14.5 * scale

            // 1. Coral arc (-44 deg sweep +286 deg clockwise in top-left screen coords)
            var arc = Path()
            arc.addArc(
                center: center,
                radius: radius,
                startAngle: .degrees(-44.0),
                endAngle: .degrees(242.0),
                clockwise: false
            )
            context.stroke(
                arc,
                with: .color(Self.coralColor),
                style: StrokeStyle(lineWidth: 3.4 * scale, lineCap: .round)
            )

            // 2. Leading coral dot at -61 deg
            let dotRad = -61.0 * Double.pi / 180.0
            let dotR = 1.75 * scale
            let dotCenter = CGPoint(
                x: center.x + radius * cos(dotRad),
                y: center.y + radius * sin(dotRad)
            )
            let dotRect = CGRect(
                x: dotCenter.x - dotR,
                y: dotCenter.y - dotR,
                width: dotR * 2,
                height: dotR * 2
            )
            context.fill(Path(ellipseIn: dotRect), with: .color(Self.coralColor))

            // 3. Sage leaf (exact bezier from GifSplashOverlay)
            let base = CGPoint(x: center.x, y: center.y - radius * 1.13)
            let tip = CGPoint(x: center.x + radius * 0.44, y: center.y - radius * 1.57)
            var leaf = Path()
            leaf.move(to: base)
            leaf.addCurve(
                to: tip,
                control1: CGPoint(x: base.x - radius * 0.02, y: base.y - radius * 0.28),
                control2: CGPoint(x: tip.x - radius * 0.24, y: tip.y - radius * 0.02)
            )
            leaf.addCurve(
                to: base,
                control1: CGPoint(x: tip.x + radius * 0.02, y: tip.y + radius * 0.26),
                control2: CGPoint(x: base.x + radius * 0.28, y: base.y + radius * 0.02)
            )
            leaf.closeSubpath()
            context.fill(leaf, with: .color(Self.leafColor))
        }
        .accessibilityHidden(true)
    }
}
