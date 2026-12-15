import Foundation
import SwiftUI
import UIKit

// MARK: - Formatting

enum UnraidFormat {
    /// Unraid reports sizes in KiB, but some API versions return bytes. Values at or above
    /// 10^12 are treated as bytes (a 1 TB disk is ~10^9 KiB), matching the legacy app.
    static func bytes(fromKilobytesOrBytes value: Double) -> Double {
        value >= 1e12 ? value : value * 1024
    }

    static func size(_ bytes: Double) -> String {
        ByteCountFormatter.string(fromByteCount: Int64(bytes), countStyle: .file)
    }

    static func size(kilobytes value: Double?) -> String? {
        guard let value, value > 0 else { return nil }
        return size(bytes(fromKilobytesOrBytes: value))
    }

    static func size(_ value: FlexibleString?) -> String? {
        switch value {
        case .number(let number):
            return size(kilobytes: number)
        case .string(let string):
            if let number = Double(string) { return size(kilobytes: number) }
            return string.isEmpty ? nil : string
        case nil:
            return nil
        }
    }

    static func number(_ value: FlexibleString?) -> Double? {
        switch value {
        case .number(let number): number
        case .string(let string): Double(string)
        case nil: nil
        }
    }

    /// Accepts seconds since boot or an ISO-8601 boot timestamp.
    static func uptime(_ value: FlexibleString?, now: Date = Date()) -> String? {
        let seconds: Double
        switch value {
        case .number(let number):
            seconds = number
        case .string(let string):
            if let number = Double(string) {
                seconds = number
            } else if let boot = ISO8601DateFormatter.withFractionalSeconds.date(from: string)
                        ?? ISO8601DateFormatter().date(from: string) {
                seconds = now.timeIntervalSince(boot)
            } else {
                return nil
            }
        case nil:
            return nil
        }
        guard seconds > 0 else { return nil }
        let formatter = DateComponentsFormatter()
        formatter.allowedUnits = seconds >= 86_400 ? [.day, .hour] : [.hour, .minute]
        formatter.unitsStyle = .abbreviated
        formatter.maximumUnitCount = 2
        return formatter.string(from: seconds)
    }

    static func temperature(_ celsius: Double) -> String {
        "\(Int(celsius.rounded())) °C"
    }

    static func percent(_ value: Double?) -> String {
        guard let value else { return "-" }
        return "\(Int(value.rounded()))%"
    }

    /// "disk1" -> "Disk 1", "parity2" -> "Parity 2", "cache" -> "Cache".
    static func diskName(_ raw: String) -> String {
        let letters = raw.prefix { $0.isLetter }
        let digits = raw.dropFirst(letters.count)
        let word = letters.prefix(1).uppercased() + letters.dropFirst()
        return digits.isEmpty ? word : "\(word) \(digits)"
    }
}

private extension ISO8601DateFormatter {
    static let withFractionalSeconds: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter
    }()
}

/// Blue below 85 %, orange below 95 %, red above.
func usageTint(_ fraction: Double) -> Color {
    switch fraction {
    case ..<0.85: .blue
    case ..<0.95: .orange
    default: .red
    }
}

/// Green below 45 °C, orange below 55 °C, red above.
func temperatureTint(_ celsius: Double) -> Color {
    switch celsius {
    case ..<45: .green
    case ..<55: .orange
    default: .red
    }
}

// MARK: - Palette

enum Palette {
    static let heroBlue = [Color(red: 0.23, green: 0.39, blue: 1.0), Color(red: 0.10, green: 0.16, blue: 0.56)]
    static let heroGreen = [Color(red: 0.13, green: 0.50, blue: 0.31), Color(red: 0.05, green: 0.22, blue: 0.14)]
    static let heroOrange = [Color(red: 0.86, green: 0.45, blue: 0.10), Color(red: 0.42, green: 0.17, blue: 0.04)]
    static let heroPurple = [Color(red: 0.36, green: 0.25, blue: 0.85), Color(red: 0.14, green: 0.08, blue: 0.40)]
    static let heroGray = [Color(red: 0.32, green: 0.33, blue: 0.38), Color(red: 0.13, green: 0.13, blue: 0.16)]

    static let tiles: [Color] = [.orange, .indigo, .blue, .teal, .purple, .pink, .green, .cyan, .mint, .brown, .red, .yellow]

    /// A stable color for a name, so a container keeps its color between launches.
    static func tint(for name: String) -> Color {
        let sum = name.unicodeScalars.reduce(0) { ($0 &* 31 &+ Int($1.value)) & 0xFFFF }
        return tiles[sum % tiles.count]
    }

    static let cardBackground = Color(uiColor: .secondarySystemGroupedBackground)
    static let screenBackground = Color(uiColor: .systemGroupedBackground)
}

// MARK: - Layout

/// Scrolling screen with the grouped background and a readable content width.
struct ScreenScroll<Content: View>: View {
    var maxWidth: CGFloat = 720
    @ViewBuilder var content: Content

    init(maxWidth: CGFloat = 720, @ViewBuilder content: () -> Content) {
        self.maxWidth = maxWidth
        self.content = content()
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                content
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 28)
            .frame(maxWidth: maxWidth)
            .frame(maxWidth: .infinity)
        }
        .background(Palette.screenBackground)
    }
}

/// Small-caps section label with an optional trailing note.
struct SectionLabel: View {
    var title: String
    var trailing: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title.uppercased())
                .font(.caption.weight(.semibold))
                .tracking(0.6)
                .foregroundStyle(.secondary)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            if let trailing {
                Text(trailing)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 6)
        .padding(.top, 10)
    }
}

/// Rounded grouped card. Rows inside stack with no spacing; use ``CardDivider`` between them.
struct Card<Content: View>: View {
    @ViewBuilder var content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.cardBackground, in: .rect(cornerRadius: 24, style: .continuous))
    }
}

struct CardDivider: View {
    var inset: CGFloat = 16

    var body: some View {
        Divider().padding(.leading, inset)
    }
}

struct FootnoteText: View {
    var text: String
    var systemImage: String?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            if let systemImage {
                Image(systemName: systemImage).imageScale(.small)
            }
            Text(text)
        }
        .font(.footnote)
        .foregroundStyle(.secondary)
        .padding(.horizontal, 6)
    }
}

// MARK: - Hero cards

/// Full-bleed gradient card used for the headline number on a screen.
struct HeroCard<Content: View>: View {
    var colors: [Color]
    @ViewBuilder var content: Content

    init(colors: [Color], @ViewBuilder content: () -> Content) {
        self.colors = colors
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            content
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing),
            in: .rect(cornerRadius: 26, style: .continuous)
        )
        .foregroundStyle(.white)
        .environment(\.colorScheme, .dark)
    }
}

struct HeroCaption: View {
    var text: String

    var body: some View {
        Text(text.uppercased())
            .font(.caption.weight(.semibold))
            .tracking(0.6)
            .foregroundStyle(.white.opacity(0.7))
    }
}

struct HeroChip: View {
    var text: String
    var systemImage: String
    var tint: Color

    var body: some View {
        Label {
            Text(text).foregroundStyle(.white)
        } icon: {
            Image(systemName: systemImage).foregroundStyle(tint)
        }
        .font(.caption.weight(.semibold))
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(.white.opacity(0.16), in: Capsule())
    }
}

struct HeroStat: View {
    var label: String
    var value: String

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HeroCaption(text: label)
            Text(value)
                .font(.headline)
                .monospacedDigit()
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// Pill-shaped "go deeper" row at the bottom of a hero card.
struct HeroLinkLabel: View {
    var text: String

    var body: some View {
        HStack {
            Text(text).font(.subheadline.weight(.semibold))
            Spacer()
            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.white.opacity(0.8))
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 11)
        .background(.white.opacity(0.16), in: Capsule())
        .contentShape(Capsule())
    }
}

// MARK: - Bits

/// Rounded-square SF Symbol tile used as a row's leading icon.
struct IconTile: View {
    var systemImage: String
    var tint: Color
    var size: CGFloat = 34

    var body: some View {
        Image(systemName: systemImage)
            .font(.system(size: size * 0.46, weight: .semibold))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(tint.gradient, in: RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
            .accessibilityHidden(true)
    }
}

/// Letter tile for containers, colored from the name.
struct MonogramTile: View {
    var name: String
    var size: CGFloat = 38

    private var letter: String {
        name.first(where: { $0.isLetter || $0.isNumber }).map { String($0).uppercased() } ?? "?"
    }

    var body: some View {
        Text(letter)
            .font(.system(size: size * 0.48, weight: .bold, design: .rounded))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(Palette.tint(for: name).gradient, in: RoundedRectangle(cornerRadius: size * 0.28, style: .continuous))
            .accessibilityHidden(true)
    }
}

struct StatusDot: View {
    var isOn: Bool

    var body: some View {
        Circle()
            .fill(isOn ? Color.green : Color.secondary)
            .frame(width: 7, height: 7)
            .accessibilityHidden(true)
    }
}

struct TemperaturePill: View {
    var celsius: Double

    var body: some View {
        let tint = temperatureTint(celsius)
        Text("\(Int(celsius.rounded()))°")
            .font(.footnote.weight(.semibold))
            .monospacedDigit()
            .foregroundStyle(tint)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(tint.opacity(0.18), in: Capsule())
            .accessibilityLabel(UnraidFormat.temperature(celsius))
    }
}

struct UsageBar: View {
    var fraction: Double
    var tint: Color
    var track: Color = Color.primary.opacity(0.1)
    var height: CGFloat = 6

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule()
                    .fill(tint)
                    .frame(width: max(height, proxy.size.width * min(max(fraction, 0), 1)))
            }
        }
        .frame(height: height)
        .animation(.smooth, value: fraction)
        .accessibilityHidden(true)
    }
}

/// Bars for the last few samples; the newest one is drawn at full strength.
struct Sparkline: View {
    var values: [Double]
    var tint: Color
    var count = 10

    var body: some View {
        let samples = Array(values.suffix(count))
        let padded = Array(repeating: 0.0, count: max(0, count - samples.count)) + samples
        GeometryReader { proxy in
            HStack(alignment: .bottom, spacing: 3) {
                ForEach(Array(padded.enumerated()), id: \.offset) { index, value in
                    RoundedRectangle(cornerRadius: 2, style: .continuous)
                        .fill(tint.opacity(index == padded.count - 1 ? 1 : 0.4))
                        .frame(height: max(3, proxy.size.height * min(max(value, 0), 1)))
                        .frame(maxWidth: .infinity)
                }
            }
            .frame(maxHeight: .infinity, alignment: .bottom)
        }
        .animation(.smooth, value: values)
        .accessibilityHidden(true)
    }
}

struct MetricTile: View {
    var title: String
    var systemImage: String
    var tint: Color
    var value: String
    var unit: String
    var detail: String?
    var history: [Double]

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 5) {
                Image(systemName: systemImage).foregroundStyle(tint)
                Text(title).foregroundStyle(.secondary).lineLimit(1)
            }
            .font(.footnote.weight(.semibold))

            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(value)
                    .font(.system(.title, design: .rounded).weight(.bold))
                    .monospacedDigit()
                    .contentTransition(.numericText())
                Text(unit)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.secondary)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)

            Sparkline(values: history, tint: tint)
                .frame(height: 22)

            Text(detail ?? " ")
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Palette.cardBackground, in: .rect(cornerRadius: 22, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityValue([value + unit, detail].compactMap { $0 }.joined(separator: ", "))
    }
}

/// Leading tile, title, status line and trailing accessory: the row used across every list.
struct EntityRow<Leading: View, Trailing: View>: View {
    var title: String
    var subtitle: String?
    var isOn: Bool?
    var dimmed = false
    @ViewBuilder var leading: Leading
    @ViewBuilder var trailing: Trailing

    init(
        title: String,
        subtitle: String? = nil,
        isOn: Bool? = nil,
        dimmed: Bool = false,
        @ViewBuilder leading: () -> Leading,
        @ViewBuilder trailing: () -> Trailing
    ) {
        self.title = title
        self.subtitle = subtitle
        self.isOn = isOn
        self.dimmed = dimmed
        self.leading = leading()
        self.trailing = trailing()
    }

    var body: some View {
        HStack(spacing: 12) {
            leading.opacity(dimmed ? 0.45 : 1)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(dimmed ? .secondary : .primary)
                    .lineLimit(1)
                if let subtitle, !subtitle.isEmpty {
                    HStack(spacing: 5) {
                        if let isOn { StatusDot(isOn: isOn) }
                        Text(subtitle)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                }
            }
            Spacer(minLength: 8)
            trailing
        }
        .padding(.leading, 14)
        .padding(.trailing, 14)
        .padding(.vertical, 10)
        .contentShape(Rectangle())
    }
}

extension EntityRow where Trailing == EmptyView {
    init(title: String, subtitle: String? = nil, isOn: Bool? = nil, dimmed: Bool = false, @ViewBuilder leading: () -> Leading) {
        self.init(title: title, subtitle: subtitle, isOn: isOn, dimmed: dimmed, leading: leading) { EmptyView() }
    }
}

/// Round start/stop style button; Liquid Glass on iOS 26.
struct GlassIconButton: View {
    var systemImage: String
    var label: String
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage)
                .font(.system(size: 13, weight: .bold))
                .frame(width: 20, height: 20)
        }
        .glassButton()
        .buttonBorderShape(.circle)
        .accessibilityLabel(label)
    }
}

private struct GlassButtonModifier: ViewModifier {
    var prominent: Bool

    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            if prominent {
                content.buttonStyle(.glassProminent)
            } else {
                content.buttonStyle(.glass)
            }
        } else {
            if prominent {
                content.buttonStyle(.borderedProminent)
            } else {
                content.buttonStyle(.bordered)
            }
        }
    }
}

extension View {
    /// Liquid Glass button on iOS 26, bordered button before it.
    func glassButton(prominent: Bool = false) -> some View {
        modifier(GlassButtonModifier(prominent: prominent))
    }

    /// Navigation subtitle under the large title (iOS 26 and later).
    @ViewBuilder
    func navigationSubtitleIfAvailable(_ subtitle: String?) -> some View {
        if #available(iOS 26.0, *), let subtitle, !subtitle.isEmpty {
            self.navigationSubtitle(subtitle)
        } else {
            self
        }
    }
}

/// The app icon artwork, with a drawn fallback when the asset catalog isn't compiled (Linux dev builds).
struct AppLogo: View {
    var size: CGFloat

    var body: some View {
        Group {
            if let image = UIImage(named: "AppLogo") {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
            } else {
                Image(systemName: "server.rack")
                    .font(.system(size: size * 0.42, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(LinearGradient(colors: Palette.heroBlue, startPoint: .top, endPoint: .bottom))
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size * 0.225, style: .continuous))
        .shadow(color: .orange.opacity(0.25), radius: 24, y: 8)
        .accessibilityHidden(true)
    }
}

// MARK: - Storage rows

struct DiskRow: View {
    var disk: Disk
    let localization: LocalizationService

    private var kind: String { (disk.type ?? "").lowercased() }

    private var icon: (String, Color) {
        switch kind {
        case "parity": ("checkmark.shield.fill", .blue)
        case "cache": ("bolt.fill", .orange)
        case "flash", "boot": ("memorychip.fill", .gray)
        default: ("internaldrive.fill", .gray)
        }
    }

    private var usedFraction: Double? {
        guard let size = disk.fsSize, size > 0, let used = disk.fsUsed else { return nil }
        return used / size
    }

    /// Unraid disk status: DISK_OK is healthy; anything else (DISK_DSBL, DISK_INVALID, DISK_NP...) is shown.
    private var health: (text: String, tint: Color, ok: Bool)? {
        guard let status = disk.status?.uppercased(), !status.isEmpty else { return nil }
        if status.contains("OK") { return ("OK", .green, true) }
        let text = status.replacingOccurrences(of: "DISK_", with: "").replacingOccurrences(of: "_", with: " ").capitalized
        return (text, status.hasSuffix("NP") ? .secondary : .red, false)
    }

    var body: some View {
        HStack(spacing: 12) {
            IconTile(systemImage: icon.0, tint: icon.1)
            VStack(alignment: .leading, spacing: 3) {
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(UnraidFormat.diskName(disk.name))
                        .font(.body.weight(.semibold))
                    if let health {
                        if health.ok {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.caption)
                                .foregroundStyle(.green)
                                .accessibilityLabel(localization.text("native.healthy"))
                        } else {
                            Text(health.text)
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(health.tint)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(health.tint.opacity(0.15), in: Capsule())
                        }
                    }
                    Spacer()
                    if let usedFraction {
                        Text(UnraidFormat.percent(usedFraction * 100))
                            .font(.footnote)
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                    }
                }
                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                if let usedFraction {
                    UsageBar(fraction: usedFraction, tint: usageTint(usedFraction), height: 5)
                        .padding(.top, 3)
                }
            }
            if let temp = disk.temp, temp > 0 {
                TemperaturePill(celsius: temp)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }

    private var subtitle: String {
        var parts = [UnraidFormat.size(disk.size), disk.fsType, disk.device].compactMap { $0 }.filter { !$0.isEmpty }
        if let usedFraction, let size = disk.fsSize {
            let used = UnraidFormat.size(kilobytes: size * usedFraction) ?? ""
            parts.insert("\(used) \(localization.text("dashboard.used").lowercased())", at: 0)
        }
        return parts.joined(separator: " · ")
    }
}

struct ShareRow: View {
    var share: Share
    let localization: LocalizationService

    private var usedFraction: Double? {
        guard let used = share.used, let free = share.free, used + free > 0 else { return nil }
        return used / (used + free)
    }

    var body: some View {
        HStack(spacing: 12) {
            IconTile(systemImage: "folder.fill", tint: .cyan)
            VStack(alignment: .leading, spacing: 3) {
                HStack(alignment: .firstTextBaseline) {
                    Text(share.name)
                        .font(.body.weight(.semibold))
                    Spacer()
                    if let used = UnraidFormat.size(kilobytes: share.used) {
                        Text(used)
                            .font(.footnote)
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                    }
                }
                if let comment = share.comment, !comment.isEmpty {
                    Text(comment)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
                if let usedFraction {
                    UsageBar(fraction: usedFraction, tint: .cyan, height: 5)
                        .padding(.top, 3)
                }
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .accessibilityElement(children: .combine)
    }
}

struct MetricRow: View {
    var title: String
    var value: String

    var body: some View {
        HStack {
            Text(title)
            Spacer()
            Text(value)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.trailing)
                .lineLimit(2)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .accessibilityElement(children: .combine)
    }
}

struct ErrorBanner: View {
    var message: String

    var body: some View {
        Label(message, systemImage: "exclamationmark.triangle.fill")
            .font(.callout)
            .foregroundStyle(.red)
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.red.opacity(0.12), in: .rect(cornerRadius: 18, style: .continuous))
            .accessibilityElement(children: .combine)
    }
}

struct DemoBanner: View {
    var message: String

    var body: some View {
        Label(message, systemImage: "play.circle.fill")
            .font(.callout)
            .foregroundStyle(.blue)
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.blue.opacity(0.12), in: .rect(cornerRadius: 18, style: .continuous))
            .accessibilityElement(children: .combine)
    }
}
