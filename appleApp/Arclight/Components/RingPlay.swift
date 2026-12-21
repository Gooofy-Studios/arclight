import Shared
import SwiftUI

enum RingMark {
    case play, pause, check, faintCheck
}

struct RingPlay: View {
    let size: CGFloat
    var progress: Double = 0
    var mark: RingMark = .play

    var body: some View {
        Ring(size: size, progress: progress) { RingMarkView(mark: mark, size: size) }
    }
}

struct RingLabel: View {
    let text: String
    let size: CGFloat
    var progress: Double = 0
    var textSize: CGFloat = 11
    @Environment(\.theme) private var theme

    var body: some View {
        Ring(size: size, progress: progress) {
            Text(text)
                .font(.custom(TextToken.caption.fontFamily, fixedSize: textSize))
                .fontWeight(.bold)
                .monospacedDigit()
                .foregroundStyle(theme.colors.ringMark)
        }
    }
}

private struct Ring<Mark: View>: View {
    private static var rimOpacity: Double { 0.3 }

    let size: CGFloat
    let progress: Double
    @ViewBuilder let mark: () -> Mark
    @Environment(\.theme) private var theme
    @Environment(\.ringSweep) private var sweep

    var body: some View {
        let stroke = max(2.5, size * 0.045)
        let diameter = size - (stroke + 2) * 2
        let lit = min(max(progress, sweep), 1)
        ZStack {
            Circle().fill(theme.colors.ringFill).frame(width: diameter, height: diameter)
            Circle().stroke(theme.colors.ringTrack, lineWidth: stroke).frame(width: diameter, height: diameter)
            Circle()
                .stroke(theme.colors.ringArc.opacity(Self.rimOpacity), lineWidth: stroke)
                .frame(width: diameter, height: diameter)
                .shadow(color: theme.colors.ringGlow, radius: size * 0.05)
                .opacity(lit > 0 ? 0 : 1)
            Circle()
                .trim(from: 0, to: lit)
                .stroke(theme.colors.ringArc, style: StrokeStyle(lineWidth: stroke, lineCap: .round))
                .rotationEffect(.degrees(-90))
                .frame(width: diameter, height: diameter)
                .shadow(color: theme.colors.ringGlow, radius: size * 0.03)
                .opacity(lit > 0 ? 1 : 0)
            mark()
        }
        .frame(width: size, height: size)
    }
}

struct PillPlayButton: View {
    let width: CGFloat
    let height: CGFloat
    let progress: Double
    let mark: RingMark
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        let stroke = max(2.5, height * 0.045)
        Button(action: action) {
            ZStack {
                Capsule().fill(theme.colors.ringFill)
                Capsule().stroke(theme.colors.ringTrack, lineWidth: stroke)
                if progress > 0 {
                    PillOutline()
                        .trim(from: 0, to: min(progress, 1))
                        .stroke(theme.colors.ringArc, style: StrokeStyle(lineWidth: stroke, lineCap: .round))
                        .shadow(color: theme.colors.ringGlow, radius: height * 0.03)
                }
                RingMarkView(mark: mark, size: height)
            }
            .padding(stroke / 2)
            .frame(width: width, height: height)
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(mark == .play ? "Play" : "Pause")
    }
}

struct GoldPlayLabel: View {
    let label: PlayLabel
    let progress: Double
    @Environment(\.theme) private var theme
    @Environment(\.ringSweep) private var sweep

    private static var edgeGap: CGFloat { 3 }
    private static var edgeWidth: CGFloat { 2.5 }

    var body: some View {
        HStack(spacing: 10) {
            IconImage(.play, size: 18)
            Text(label.title).textStyle(.button)
            if let detail = label.detail {
                Text(detail).textStyle(.body).opacity(0.72).lineLimit(1)
            }
        }
        .foregroundStyle(theme.colors.onAccent)
        .padding(.horizontal, Space.xl)
        .frame(maxWidth: .infinity, minHeight: Control.button)
        .background(theme.colors.accent, in: Capsule())
        .shadow(color: theme.colors.ringGlow.opacity(sweep), radius: 4 + 14 * sweep)
        .pressGlitchTarget()
        .padding(Self.edgeGap)
        .overlay { progressEdge(lit: min(max(progress, sweep), 1)) }
        .contentShape(Capsule())
    }

    private func progressEdge(lit: Double) -> some View {
        ZStack {
            Capsule().stroke(theme.colors.ringTrack, lineWidth: Self.edgeWidth)
            PillOutline()
                .trim(from: 0, to: lit)
                .stroke(theme.colors.ringArc, style: StrokeStyle(lineWidth: Self.edgeWidth * (1 + sweep * 0.4), lineCap: .round))
                .shadow(color: theme.colors.ringGlow, radius: 4 + 4 * sweep)
                .opacity(lit > 0 ? 1 : 0)
        }
        .padding(Self.edgeWidth / 2)
    }
}

private struct RingMarkView: View {
    let mark: RingMark
    let size: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        switch mark {
        case .play:
            PlayTriangle()
                .fill(theme.colors.ringMark)
                .overlay(PlayTriangle().stroke(theme.colors.ringMark, style: StrokeStyle(lineWidth: size * 0.03, lineJoin: .round)))
                .frame(width: size * 0.35, height: size * 0.4)
                .offset(x: size * 0.035)
        case .check:
            IconImage(.check, size: size * 0.42).foregroundStyle(theme.colors.ringMark)
        case .faintCheck:
            IconImage(.check, size: size * 0.42).foregroundStyle(theme.colors.ringMark.opacity(0.35))
        case .pause:
            HStack(spacing: size * 0.08) {
                ForEach(0..<2, id: \.self) { _ in
                    RoundedRectangle(cornerRadius: 2).fill(theme.colors.ringMark).frame(width: size * 0.07, height: size * 0.34)
                }
            }
        }
    }
}

private nonisolated struct PillOutline: Shape {
    func path(in rect: CGRect) -> Path {
        let radius = rect.height / 2
        return Path { path in
            path.move(to: CGPoint(x: rect.midX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX - radius, y: rect.minY))
            path.addArc(center: CGPoint(x: rect.maxX - radius, y: rect.midY), radius: radius, startAngle: .degrees(-90), endAngle: .degrees(90), clockwise: false)
            path.addLine(to: CGPoint(x: rect.minX + radius, y: rect.maxY))
            path.addArc(center: CGPoint(x: rect.minX + radius, y: rect.midY), radius: radius, startAngle: .degrees(90), endAngle: .degrees(270), clockwise: false)
            path.closeSubpath()
        }
    }
}

private nonisolated struct PlayTriangle: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.midY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            path.closeSubpath()
        }
    }
}
