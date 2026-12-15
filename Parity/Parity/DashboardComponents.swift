import Foundation
import SwiftUI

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

/// Blue below 70 %, orange below 90 %, red above.
func usageTint(_ fraction: Double) -> Color {
    switch fraction {
    case ..<0.7: .blue
    case ..<0.9: .orange
    default: .red
    }
}

func temperatureTint(_ celsius: Double) -> Color {
    switch celsius {
    case ..<45: .secondary
    case ..<55: .orange
    default: .red
    }
}

// MARK: - Components

/// Rounded-square SF Symbol tile used as a row's leading icon.
struct IconTile: View {
    var systemImage: String
    var tint: Color
    var size: CGFloat = 34

    var body: some View {
        Image(systemName: systemImage)
            .font(.system(size: size * 0.47, weight: .semibold))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(tint.gradient, in: RoundedRectangle(cornerRadius: size * 0.26, style: .continuous))
            .accessibilityHidden(true)
    }
}

struct RingGauge: View {
    var fraction: Double
    var tint: Color
    var lineWidth: CGFloat = 9

    var body: some View {
        ZStack {
            Circle()
                .stroke(tint.opacity(0.18), lineWidth: lineWidth)
            Circle()
                .trim(from: 0, to: min(max(fraction, 0), 1))
                .stroke(tint.gradient, style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
                .rotationEffect(.degrees(-90))
            Text(UnraidFormat.percent(fraction * 100))
                .font(.system(.title3, design: .rounded).weight(.semibold))
                .monospacedDigit()
                .contentTransition(.numericText())
        }
        .animation(.smooth, value: fraction)
    }
}

struct UsageGaugeCard: View {
    var title: String
    var fraction: Double
    var detail: String?
    var tint: Color

    var body: some View {
        VStack(spacing: 10) {
            RingGauge(fraction: fraction, tint: tint)
                .frame(width: 84, height: 84)
            VStack(spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                if let detail {
                    Text(detail)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 6)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityValue([UnraidFormat.percent(fraction * 100), detail].compactMap { $0 }.joined(separator: ", "))
    }
}

struct CapacityBar: View {
    var fraction: Double

    var body: some View {
        ProgressView(value: min(max(fraction, 0), 1))
            .tint(usageTint(fraction))
            .scaleEffect(x: 1, y: 1.6, anchor: .center)
            .accessibilityHidden(true)
    }
}

struct DiskRow: View {
    var disk: Disk
    let localization: LocalizationService

    private var kind: String { (disk.type ?? "").lowercased() }

    private var icon: (String, Color) {
        switch kind {
        case "parity": ("checkmark.shield.fill", .purple)
        case "cache": ("bolt.fill", .orange)
        case "flash", "boot": ("memorychip.fill", .gray)
        default: ("internaldrive.fill", .blue)
        }
    }

    private var usedFraction: Double? {
        guard let size = disk.fsSize, size > 0, let used = disk.fsUsed else { return nil }
        return used / size
    }

    var body: some View {
        HStack(spacing: 12) {
            IconTile(systemImage: icon.0, tint: icon.1)
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline) {
                    Text(UnraidFormat.diskName(disk.name))
                        .font(.body.weight(.semibold))
                    Spacer()
                    if let temp = disk.temp, temp > 0 {
                        Label(UnraidFormat.temperature(temp), systemImage: "thermometer.medium")
                            .labelStyle(.titleAndIcon)
                            .font(.subheadline.weight(.medium))
                            .monospacedDigit()
                            .foregroundStyle(temperatureTint(temp))
                    }
                }
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if let usedFraction {
                    CapacityBar(fraction: usedFraction)
                        .padding(.top, 2)
                }
            }
        }
        .padding(.vertical, 2)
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
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline) {
                    Text(share.name)
                        .font(.body.weight(.semibold))
                    Spacer()
                    if let used = UnraidFormat.size(kilobytes: share.used) {
                        Text(used)
                            .font(.subheadline)
                            .monospacedDigit()
                            .foregroundStyle(.secondary)
                    }
                }
                if let comment = share.comment, !comment.isEmpty {
                    Text(comment)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if let usedFraction {
                    CapacityBar(fraction: usedFraction)
                        .padding(.top, 2)
                }
            }
        }
        .padding(.vertical, 2)
        .accessibilityElement(children: .combine)
    }
}

/// Leading icon + name + subtitle + status, with a trailing start/stop button.
struct ServiceRow: View {
    var name: String
    var subtitle: String?
    var detail: String?
    var systemImage: String
    var isRunning: Bool
    var stateText: String
    var startLabel: String
    var stopLabel: String
    var action: (_ start: Bool) -> Void

    var body: some View {
        HStack(spacing: 12) {
            IconTile(systemImage: systemImage, tint: isRunning ? .green : .gray, size: 40)
            VStack(alignment: .leading, spacing: 3) {
                Text(name)
                    .font(.body.weight(.semibold))
                    .lineLimit(1)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
                HStack(spacing: 5) {
                    Circle()
                        .fill(isRunning ? Color.green : Color.secondary)
                        .frame(width: 7, height: 7)
                    Text([stateText, detail].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }
            Spacer(minLength: 8)
            Button {
                action(!isRunning)
            } label: {
                Image(systemName: isRunning ? "stop.fill" : "play.fill")
                    .font(.system(size: 14, weight: .bold))
                    .frame(width: 34, height: 34)
                    .foregroundStyle(isRunning ? Color.red : Color.green)
                    .background((isRunning ? Color.red : Color.green).opacity(0.14), in: Circle())
            }
            .buttonStyle(.borderless)
            .accessibilityLabel(isRunning ? stopLabel : startLabel)
        }
        .padding(.vertical, 2)
    }
}

/// Two counters shown above the Docker and VM lists.
struct RunningSummary: View {
    var runningTitle: String
    var running: Int
    var stoppedTitle: String
    var stopped: Int

    var body: some View {
        HStack(spacing: 12) {
            counter(runningTitle, running, .green)
            counter(stoppedTitle, stopped, .secondary)
        }
        .listRowInsets(EdgeInsets())
        .listRowBackground(Color.clear)
    }

    private func counter(_ title: String, _ value: Int, _ tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text("\(value)")
                .font(.system(.title, design: .rounded).weight(.bold))
                .foregroundStyle(tint)
                .monospacedDigit()
            Text(title)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Grouped cards for wide layouts

/// An inset-grouped style section for layouts that place several sections side by side.
struct CardSection<Content: View>: View {
    var title: String?
    @ViewBuilder var content: Content

    init(title: String? = nil, @ViewBuilder content: () -> Content) {
        self.title = title
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let title {
                Text(title)
                    .font(.headline)
                    .padding(.leading, 16)
            }
            VStack(spacing: 0) { content }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .background(Color(uiColor: .secondarySystemGroupedBackground), in: .rect(cornerRadius: 26))
        }
        .frame(maxWidth: .infinity, alignment: .topLeading)
    }
}

/// Rows with list-style padding and inset separators, for use inside ``CardSection``.
struct CardRows<Data: RandomAccessCollection, ID: Hashable, Row: View>: View {
    let data: Data
    let id: KeyPath<Data.Element, ID>
    let row: (Data.Element) -> Row

    init(_ data: Data, id: KeyPath<Data.Element, ID>, @ViewBuilder row: @escaping (Data.Element) -> Row) {
        self.data = data
        self.id = id
        self.row = row
    }

    var body: some View {
        let items = Array(data)
        ForEach(Array(items.enumerated()), id: \.offset) { index, element in
            row(element)
                .padding(.horizontal, 16)
                .padding(.vertical, 11)
            if index < items.count - 1 {
                Divider().padding(.leading, 16)
            }
        }
    }
}

extension CardRows where Data.Element: Identifiable, ID == Data.Element.ID {
    init(_ data: Data, @ViewBuilder row: @escaping (Data.Element) -> Row) {
        self.init(data, id: \.id, row: row)
    }
}
