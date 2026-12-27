import SwiftUI

/// Analytical rounded-square (squircle) geometry starting at 12 o'clock clockwise,
/// matching Android's `CircularTimerView.buildSquircleTrackPath` and `PathMeasure` behavior.
struct SquircleGeometry {
    let rect: CGRect
    let cornerRadius: CGFloat
    let totalLength: CGFloat

    private let straightHalf: CGFloat
    private let straightFull: CGFloat
    private let arcLength: CGFloat

    init(rect: CGRect, cornerRadiusRatio: Double) {
        self.rect = rect
        let side = min(rect.width, rect.height)
        let cr = min(max(side * CGFloat(cornerRadiusRatio), 0), side / 2.0)
        self.cornerRadius = cr
        self.straightFull = max(side - 2.0 * cr, 0)
        self.straightHalf = straightFull / 2.0
        self.arcLength = (.pi / 2.0) * cr
        self.totalLength = 4.0 * straightFull + 4.0 * arcLength
    }

    struct Sample {
        let point: CGPoint
        /// Unit normal pointing inward from the clockwise perimeter.
        let inwardNormal: CGPoint
    }

    func fullPath() -> Path {
        segmentPath(to: 1.0)
    }

    func pointAndInwardNormal(at fraction: Double) -> Sample {
        let f = min(max(fraction, 0.0), 1.0)
        var d = CGFloat(f) * totalLength

        let left = rect.minX
        let top = rect.minY
        let right = rect.maxX
        let bottom = rect.maxY
        let cx = rect.midX
        let cr = cornerRadius

        // 1. Top-right half edge: (cx, top) -> (right - cr, top)
        if d <= straightHalf {
            return Sample(point: CGPoint(x: cx + d, y: top), inwardNormal: CGPoint(x: 0, y: 1))
        }
        d -= straightHalf

        // 2. Top-right corner arc: -90° -> 0°
        if d <= arcLength && cr > 0 {
            let angle = -CGFloat.pi / 2.0 + (d / cr)
            return Sample(
                point: CGPoint(x: right - cr + cr * cos(angle), y: top + cr + cr * sin(angle)),
                inwardNormal: CGPoint(x: -cos(angle), y: -sin(angle))
            )
        }
        d -= arcLength

        // 3. Right edge: (right, top + cr) -> (right, bottom - cr)
        if d <= straightFull {
            return Sample(point: CGPoint(x: right, y: top + cr + d), inwardNormal: CGPoint(x: -1, y: 0))
        }
        d -= straightFull

        // 4. Bottom-right corner arc: 0° -> 90°
        if d <= arcLength && cr > 0 {
            let angle = d / cr
            return Sample(
                point: CGPoint(x: right - cr + cr * cos(angle), y: bottom - cr + cr * sin(angle)),
                inwardNormal: CGPoint(x: -cos(angle), y: -sin(angle))
            )
        }
        d -= arcLength

        // 5. Bottom edge: (right - cr, bottom) -> (left + cr, bottom)
        if d <= straightFull {
            return Sample(point: CGPoint(x: right - cr - d, y: bottom), inwardNormal: CGPoint(x: 0, y: -1))
        }
        d -= straightFull

        // 6. Bottom-left corner arc: 90° -> 180°
        if d <= arcLength && cr > 0 {
            let angle = CGFloat.pi / 2.0 + (d / cr)
            return Sample(
                point: CGPoint(x: left + cr + cr * cos(angle), y: bottom - cr + cr * sin(angle)),
                inwardNormal: CGPoint(x: -cos(angle), y: -sin(angle))
            )
        }
        d -= arcLength

        // 7. Left edge: (left, bottom - cr) -> (left, top + cr)
        if d <= straightFull {
            return Sample(point: CGPoint(x: left, y: bottom - cr - d), inwardNormal: CGPoint(x: 1, y: 0))
        }
        d -= straightFull

        // 8. Top-left corner arc: 180° -> 270°
        if d <= arcLength && cr > 0 {
            let angle = CGFloat.pi + (d / cr)
            return Sample(
                point: CGPoint(x: left + cr + cr * cos(angle), y: top + cr + cr * sin(angle)),
                inwardNormal: CGPoint(x: -cos(angle), y: -sin(angle))
            )
        }
        d -= arcLength

        // 9. Top-left half edge: (left + cr, top) -> (cx, top)
        let clamped = min(d, straightHalf)
        return Sample(point: CGPoint(x: left + cr + clamped, y: top), inwardNormal: CGPoint(x: 0, y: 1))
    }

    func segmentPath(to fraction: Double) -> Path {
        let f = min(max(fraction, 0.0), 1.0)
        var path = Path()
        guard totalLength > 0, f > 0 else { return path }

        var remaining = CGFloat(f) * totalLength
        let left = rect.minX
        let top = rect.minY
        let right = rect.maxX
        let bottom = rect.maxY
        let cx = rect.midX
        let cr = cornerRadius

        path.move(to: CGPoint(x: cx, y: top))

        // 1. Top-right half edge
        let s1 = min(remaining, straightHalf)
        path.addLine(to: CGPoint(x: cx + s1, y: top))
        remaining -= s1
        if remaining <= 0 { return path }

        // 2. Top-right arc
        if cr > 0 {
            let a = min(remaining, arcLength)
            let endDeg = -90.0 + Double((a / cr) * 180.0 / .pi)
            path.addArc(
                center: CGPoint(x: right - cr, y: top + cr),
                radius: cr,
                startAngle: .degrees(-90.0),
                endAngle: .degrees(endDeg),
                clockwise: false
            )
            remaining -= a
            if remaining <= 0 { return path }
        }

        // 3. Right edge
        let s3 = min(remaining, straightFull)
        path.addLine(to: CGPoint(x: right, y: top + cr + s3))
        remaining -= s3
        if remaining <= 0 { return path }

        // 4. Bottom-right arc
        if cr > 0 {
            let a = min(remaining, arcLength)
            let endDeg = Double((a / cr) * 180.0 / .pi)
            path.addArc(
                center: CGPoint(x: right - cr, y: bottom - cr),
                radius: cr,
                startAngle: .degrees(0.0),
                endAngle: .degrees(endDeg),
                clockwise: false
            )
            remaining -= a
            if remaining <= 0 { return path }
        }

        // 5. Bottom edge
        let s5 = min(remaining, straightFull)
        path.addLine(to: CGPoint(x: right - cr - s5, y: bottom))
        remaining -= s5
        if remaining <= 0 { return path }

        // 6. Bottom-left arc
        if cr > 0 {
            let a = min(remaining, arcLength)
            let endDeg = 90.0 + Double((a / cr) * 180.0 / .pi)
            path.addArc(
                center: CGPoint(x: left + cr, y: bottom - cr),
                radius: cr,
                startAngle: .degrees(90.0),
                endAngle: .degrees(endDeg),
                clockwise: false
            )
            remaining -= a
            if remaining <= 0 { return path }
        }

        // 7. Left edge
        let s7 = min(remaining, straightFull)
        path.addLine(to: CGPoint(x: left, y: bottom - cr - s7))
        remaining -= s7
        if remaining <= 0 { return path }

        // 8. Top-left arc
        if cr > 0 {
            let a = min(remaining, arcLength)
            let endDeg = 180.0 + Double((a / cr) * 180.0 / .pi)
            path.addArc(
                center: CGPoint(x: left + cr, y: top + cr),
                radius: cr,
                startAngle: .degrees(180.0),
                endAngle: .degrees(endDeg),
                clockwise: false
            )
            remaining -= a
            if remaining <= 0 { return path }
        }

        // 9. Top-left half edge
        let s9 = min(remaining, straightHalf)
        path.addLine(to: CGPoint(x: left + cr + s9, y: top))
        if f >= 0.999 {
            path.closeSubpath()
        }
        return path
    }
}

/// Config-driven Pomodoro clock dial rendering `ClockFaceSpec` via SwiftUI `Canvas`.
struct CircularTimerView: View {
    let spec: ClockFaceSpec
    let theme: AppTheme
    let mode: PomodoroMode
    let progress: Double
    let timeText: String
    let subtitleText: String

    var body: some View {
        let accent = theme.accent(for: mode)
        let clampedProgress = min(max(progress, 0.0), 1.0)

        GeometryReader { proxy in
            let size = min(proxy.size.width, proxy.size.height)
            let scaleRatio = min(size / 296.0, 1.0)
            let fontSize = CGFloat(spec.timeTextSizeSp) * scaleRatio
            let subtitleSize = 11.5 * max(scaleRatio, 0.82)

            ZStack {
                Canvas { context, canvasSize in
                    let dim = min(canvasSize.width, canvasSize.height)
                    let maxStroke = CGFloat(max(spec.trackStrokeDp, spec.progressStrokeDp))
                    let padding = max(18.0, maxStroke + 8.0)
                    let radius = max((dim - padding * 2.0) / 2.0, 0.0)
                    guard radius > 0 else { return }

                    let cx = canvasSize.width / 2.0
                    let cy = canvasSize.height / 2.0
                    let bounds = CGRect(x: cx - radius, y: cy - radius, width: radius * 2.0, height: radius * 2.0)
                    let squircle = spec.shape == .squircle
                        ? SquircleGeometry(rect: bounds, cornerRadiusRatio: spec.cornerRadiusRatio)
                        : nil

                    // 1. Track path
                    let trackPath = squircle?.fullPath() ?? Path(ellipseIn: bounds)
                    context.stroke(
                        trackPath,
                        with: .color(theme.ringTrack.color),
                        style: StrokeStyle(lineWidth: CGFloat(spec.trackStrokeDp), lineCap: .round)
                    )

                    // 2. Dial ticks
                    if spec.tickStyle != .none {
                        let totalTicks = spec.tickStyle == .watch60 ? 60 : 12
                        let majorStep = spec.tickStyle == .watch60 ? 5 : 1
                        let outerInset = CGFloat(max(spec.trackStrokeDp, spec.progressStrokeDp) * 0.5 + 7.5)
                        let majorLength: CGFloat = 7.0
                        let minorLength: CGFloat = 3.5

                        var majorPath = Path()
                        var minorPath = Path()

                        for i in 0..<totalTicks {
                            let isMajor = (i % majorStep) == 0
                            let length = isMajor ? majorLength : minorLength
                            let start: CGPoint
                            let end: CGPoint

                            if let squircle {
                                let sample = squircle.pointAndInwardNormal(at: Double(i) / Double(totalTicks))
                                start = CGPoint(
                                    x: sample.point.x + sample.inwardNormal.x * (outerInset + length),
                                    y: sample.point.y + sample.inwardNormal.y * (outerInset + length)
                                )
                                end = CGPoint(
                                    x: sample.point.x + sample.inwardNormal.x * outerInset,
                                    y: sample.point.y + sample.inwardNormal.y * outerInset
                                )
                            } else {
                                let angle = -.pi / 2.0 + (2.0 * .pi * Double(i) / Double(totalTicks))
                                let ca = CGFloat(cos(angle))
                                let sa = CGFloat(sin(angle))
                                let outerR = radius - outerInset
                                let innerR = outerR - length
                                start = CGPoint(x: cx + innerR * ca, y: cy + innerR * sa)
                                end = CGPoint(x: cx + outerR * ca, y: cy + outerR * sa)
                            }

                            if isMajor {
                                majorPath.move(to: start)
                                majorPath.addLine(to: end)
                            } else {
                                minorPath.move(to: start)
                                minorPath.addLine(to: end)
                            }
                        }

                        if !minorPath.isEmpty {
                            context.stroke(
                                minorPath,
                                with: .color(theme.textSecondary.withAlpha(48.0 / 255.0)),
                                style: StrokeStyle(lineWidth: 1.0, lineCap: .round)
                            )
                        }
                        if !majorPath.isEmpty {
                            context.stroke(
                                majorPath,
                                with: .color(theme.textSecondary.withAlpha(120.0 / 255.0)),
                                style: StrokeStyle(lineWidth: 1.6, lineCap: .round)
                            )
                        }
                    }

                    // 3. Progress arc/path + optional tip dot
                    if let squircle {
                        if clampedProgress > 0.001 {
                            let path = clampedProgress >= 0.999
                                ? squircle.fullPath()
                                : squircle.segmentPath(to: clampedProgress)
                            context.stroke(
                                path,
                                with: .color(accent),
                                style: StrokeStyle(lineWidth: CGFloat(spec.progressStrokeDp), lineCap: .round)
                            )

                            if spec.showTipDot && spec.tipDotRadiusDp > 0 {
                                let tipFraction = clampedProgress >= 0.999 ? 0.0 : clampedProgress
                                let tip = squircle.pointAndInwardNormal(at: tipFraction).point
                                let r = CGFloat(spec.tipDotRadiusDp)
                                let dotRect = CGRect(x: tip.x - r, y: tip.y - r, width: r * 2, height: r * 2)
                                context.fill(Path(ellipseIn: dotRect), with: .color(accent))
                            }
                        }
                    } else {
                        let sweep = 360.0 * clampedProgress
                        if sweep > 0.5 {
                            var progressArc = Path()
                            progressArc.addArc(
                                center: CGPoint(x: cx, y: cy),
                                radius: radius,
                                startAngle: .degrees(-90.0),
                                endAngle: .degrees(-90.0 + sweep),
                                clockwise: false
                            )
                            context.stroke(
                                progressArc,
                                with: .color(accent),
                                style: StrokeStyle(lineWidth: CGFloat(spec.progressStrokeDp), lineCap: .round)
                            )

                            if spec.showTipDot && spec.tipDotRadiusDp > 0 {
                                let rad = (-90.0 + sweep) * .pi / 180.0
                                let tipX = cx + radius * CGFloat(cos(rad))
                                let tipY = cy + radius * CGFloat(sin(rad))
                                let r = CGFloat(spec.tipDotRadiusDp)
                                let dotRect = CGRect(x: tipX - r, y: tipY - r, width: r * 2, height: r * 2)
                                context.fill(Path(ellipseIn: dotRect), with: .color(accent))
                            }
                        }
                    }
                }

                // 4. Center tabular time text & optional uppercase subtitle
                VStack(spacing: 4 * max(scaleRatio, 0.8)) {
                    Text(timeText)
                        .font(.system(size: fontSize, weight: spec.timeWeight.fontWeight))
                        .monospacedDigit()
                        .tracking(-0.03 * fontSize)
                        .foregroundStyle(theme.textPrimary.color)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)

                    if spec.showSubtitle {
                        Text(subtitleText)
                            .font(.system(size: subtitleSize, weight: .medium))
                            .tracking(0.20 * subtitleSize)
                            .foregroundStyle(theme.textSecondary.color)
                            .lineLimit(1)
                    }
                }
                .offset(y: spec.showSubtitle ? -2 : 0)
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
        }
    }
}
