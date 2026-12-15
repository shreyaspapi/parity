import Foundation
import SwiftUI

struct LoadingStateView: View {
    var message: String

    var body: some View {
        VStack(spacing: 16) {
            ProgressView()
            Text(message)
                .font(.callout)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Palette.screenBackground)
    }
}

// MARK: - Welcome

struct LoginView: View {
    let session: SessionViewModel
    @Environment(LocalizationService.self) private var localization
    @State private var serverURL = ""
    @State private var apiKey = ""
    @State private var allowsSelfSignedCertificate = false
    @FocusState private var focused: Field?

    private enum Field { case url, key }

    var body: some View {
        NavigationStack {
            form
                .toolbar(.hidden, for: .navigationBar)
                .toolbar {
                    ToolbarItemGroup(placement: .keyboard) {
                        Spacer()
                        Button(localization.text("common.ok")) { focused = nil }
                            .fontWeight(.semibold)
                    }
                }
        }
    }

    private func connect() {
        focused = nil
        Task {
            await session.login(
                serverURL: serverURL,
                apiKey: apiKey,
                allowsSelfSignedCertificate: allowsSelfSignedCertificate
            )
        }
    }

    private var form: some View {
        ScrollView {
            VStack(spacing: 14) {
                AppLogo(size: 104)
                    .padding(.top, 36)

                VStack(spacing: 6) {
                    Text(verbatim: "Parity")
                        .font(.largeTitle.bold())
                    Text(localization.text("login.title"))
                        .font(.title3.weight(.semibold))
                    Text(localization.text("login.subtitle"))
                        .font(.body)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
                .padding(.bottom, 8)

                Card {
                    TextField(localization.text("login.serverIP"), text: $serverURL)
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .textContentType(.URL)
                        .focused($focused, equals: .url)
                        .submitLabel(.next)
                        .onSubmit { focused = .key }
                        .padding(16)
                    CardDivider()
                    SecureField(localization.text("login.apiKey"), text: $apiKey)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .focused($focused, equals: .key)
                        .submitLabel(.go)
                        .onSubmit { if !serverURL.isEmpty && !apiKey.isEmpty { connect() } }
                        .padding(16)
                    CardDivider()
                    Toggle(localization.text("native.allowSelfSignedCertificate"), isOn: $allowsSelfSignedCertificate)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                }

                FootnoteText(text: localization.text("native.sslLoginHint"))
                    .frame(maxWidth: .infinity, alignment: .leading)

                if let message = session.errorMessage {
                    ErrorBanner(message: message)
                }

                VStack(spacing: 10) {
                    Button(action: connect) {
                        Group {
                            if session.isWorking {
                                ProgressView()
                            } else {
                                Text(localization.text("login.connect"))
                            }
                        }
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 4)
                    }
                    .glassButton(prominent: true)
                    .controlSize(.large)
                    .disabled(session.isWorking || serverURL.isEmpty || apiKey.isEmpty)

                    Button {
                        session.enableDemoMode()
                    } label: {
                        Text(localization.text("login.tryDemo"))
                            .font(.headline)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 4)
                    }
                    .glassButton()
                    .controlSize(.large)
                    .disabled(session.isWorking)
                }
                .padding(.top, 8)

                VStack(spacing: 6) {
                    Text(localization.text("login.footer"))
                    Text(localization.text("native.demoReviewNote"))
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.top, 4)
            }
            .padding(.horizontal, 20)
            .padding(.bottom, 32)
            .frame(maxWidth: 520)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .background {
            ZStack {
                Palette.screenBackground
                RadialGradient(colors: [.orange.opacity(0.22), .clear], center: .top, startRadius: 0, endRadius: 420)
            }
            .ignoresSafeArea()
            .onTapGesture { focused = nil }
        }
    }
}

// MARK: - Tabs

enum AppTab: String, Hashable {
    case dashboard, docker, vms, alerts, search
}

/// Launch arguments for simulator screenshots, e.g. `-ParityTab docker -ParityRoute array`.
enum LaunchRoute {
    static var tab: AppTab { UserDefaults.standard.string(forKey: "ParityTab").flatMap(AppTab.init(rawValue:)) ?? .dashboard }
    static var route: String? { UserDefaults.standard.string(forKey: "ParityRoute") }
    static var search: String { UserDefaults.standard.string(forKey: "ParitySearch") ?? "" }
}

struct MainTabView: View {
    let container: AppContainer
    @State private var selection: AppTab = LaunchRoute.tab

    private var localization: LocalizationService { container.localization }

    var body: some View {
        if #available(iOS 18.0, *) {
            TabView(selection: $selection) {
                Tab(localization.text("dashboard.title"), systemImage: "gauge.with.dots.needle.67percent", value: AppTab.dashboard) {
                    DashboardView(container: container, selection: $selection)
                }
                Tab(localization.text("docker.title"), systemImage: "shippingbox", value: AppTab.docker) {
                    DockerView(container: container)
                }
                Tab(localization.text("native.tabVMs"), systemImage: "desktopcomputer", value: AppTab.vms) {
                    VMsView(container: container)
                }
                Tab(localization.text("notifications.alerts"), systemImage: "bell", value: AppTab.alerts) {
                    NotificationsView(container: container)
                }
                Tab(value: AppTab.search, role: .search) {
                    SearchView(container: container)
                }
            }
            .tabBarMinimizeIfAvailable()
        } else {
            TabView(selection: $selection) {
                DashboardView(container: container, selection: $selection)
                    .tabItem { Label(localization.text("dashboard.title"), systemImage: "gauge.with.dots.needle.67percent") }
                    .tag(AppTab.dashboard)
                DockerView(container: container)
                    .tabItem { Label(localization.text("docker.title"), systemImage: "shippingbox") }
                    .tag(AppTab.docker)
                VMsView(container: container)
                    .tabItem { Label(localization.text("native.tabVMs"), systemImage: "desktopcomputer") }
                    .tag(AppTab.vms)
                NotificationsView(container: container)
                    .tabItem { Label(localization.text("notifications.alerts"), systemImage: "bell") }
                    .tag(AppTab.alerts)
                SearchView(container: container)
                    .tabItem { Label(localization.text("common.search"), systemImage: "magnifyingglass") }
                    .tag(AppTab.search)
            }
        }
    }
}

private extension View {
    @ViewBuilder
    func tabBarMinimizeIfAvailable() -> some View {
        if #available(iOS 26.0, *) {
            self.tabBarMinimizeBehavior(.onScrollDown)
        } else {
            self
        }
    }
}

// MARK: - Dashboard

struct DashboardView: View {
    let container: AppContainer
    @Binding var selection: AppTab
    @Environment(LocalizationService.self) private var localization
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: DashboardViewModel
    @State private var cpuHistory: [Double] = []
    @State private var memoryHistory: [Double] = []
    @State private var showingSettings = LaunchRoute.route == "settings"
    @State private var showingServers = LaunchRoute.route == "servers"
    @State private var path: [String] = LaunchRoute.route == "array" ? ["array"] : []

    init(container: AppContainer, selection: Binding<AppTab>) {
        self.container = container
        _selection = selection
        _viewModel = State(initialValue: DashboardViewModel(
            graphQL: container.graphQL,
            storage: container.storage,
            demoData: container.demoData,
            session: container.session
        ))
    }

    var body: some View {
        NavigationStack(path: $path) {
            Group {
                if let dashboard = viewModel.dashboard {
                    content(dashboard)
                } else if viewModel.isLoading || viewModel.errorMessage == nil {
                    LoadingStateView(message: localization.text("loadingMessages.systemInfo"))
                } else {
                    ScreenScroll {
                        if let message = viewModel.errorMessage { ErrorBanner(message: message) }
                        ContentUnavailableView(localization.text("common.noData"), systemImage: "server.rack")
                    }
                }
            }
            .navigationTitle(serverName)
            .navigationSubtitleIfAvailable(serverSubtitle)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    Button {
                        showingServers = true
                    } label: {
                        Label(localization.text("servers.title"), systemImage: "server.rack")
                    }
                    Button {
                        showingSettings = true
                    } label: {
                        Label(localization.text("settings.title"), systemImage: "gearshape")
                    }
                }
            }
            .navigationDestination(for: String.self) { _ in
                ArrayDetailView(container: container, viewModel: viewModel)
            }
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
            .onChange(of: viewModel.dashboard) { _, dashboard in
                record(dashboard)
            }
            .sheet(isPresented: $showingSettings) {
                SettingsView(container: container)
            }
            .sheet(isPresented: $showingServers) {
                NavigationStack {
                    ServersView(container: container)
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                CloseButton { showingServers = false }
                            }
                        }
                }
            }
        }
    }

    private var serverName: String {
        viewModel.dashboard?.vars?.name
            ?? viewModel.dashboard?.info?.os?.hostname
            ?? container.session.activeServerName
            ?? localization.text("dashboard.title")
    }

    private var serverSubtitle: String? {
        let info = viewModel.dashboard?.info
        let parts = [
            info?.versions?.core?.unraid.map { "\(localization.text("native.unraid")) \($0)" },
            UnraidFormat.uptime(info?.os?.uptime).map { "\(localization.text("dashboard.uptime")) \($0)" },
        ].compactMap { $0 }
        return parts.isEmpty ? nil : parts.joined(separator: " · ")
    }

    private func record(_ dashboard: DashboardData?) {
        guard let metrics = dashboard?.metrics else { return }
        if let cpu = metrics.cpu?.percentTotal {
            cpuHistory = Array((cpuHistory + [cpu / 100]).suffix(12))
        }
        if let memory = metrics.memory?.percentTotal {
            memoryHistory = Array((memoryHistory + [memory / 100]).suffix(12))
        }
    }

    @ViewBuilder
    private func content(_ dashboard: DashboardData) -> some View {
        if horizontalSizeClass == .regular {
            ScreenScroll(maxWidth: 1100) {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }
                HStack(alignment: .top, spacing: 20) {
                    VStack(alignment: .leading, spacing: 10) {
                        arrayHero(dashboard)
                        metrics(dashboard)
                        systemSection(dashboard)
                    }
                    VStack(alignment: .leading, spacing: 10) {
                        containersSection(dashboard)
                        if let message = viewModel.errorMessage { ErrorBanner(message: message) }
                    }
                }
            }
        } else {
            ScreenScroll {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }
                arrayHero(dashboard)
                metrics(dashboard)
                containersSection(dashboard)
                systemSection(dashboard)
                if let message = viewModel.errorMessage { ErrorBanner(message: message) }
            }
        }
    }

    // Hero: array state and free space.
    @ViewBuilder
    private func arrayHero(_ dashboard: DashboardData) -> some View {
        let array = dashboard.array
        let state = array?.state ?? ""
        let started = state.localizedCaseInsensitiveCompare("STARTED") == .orderedSame
        let healthy = ArrayHealth.isHealthy(array)
        let capacity = ArrayHealth.capacity(array)
        let total = capacity?.total ?? 0
        let usedFraction = total > 0 ? (capacity?.used ?? 0) / total : nil

        HeroCard(colors: started ? Palette.heroBlue : Palette.heroGray) {
            HStack {
                HeroCaption(text: [localization.text("dashboard.array"), state].filter { !$0.isEmpty }.joined(separator: " · "))
                Spacer()
                HeroChip(
                    text: localization.text(healthy ? "native.healthy" : "native.attention"),
                    systemImage: healthy ? "checkmark.seal.fill" : "exclamationmark.triangle.fill",
                    tint: healthy ? .green : .orange
                )
            }

            if let free = UnraidFormat.size(kilobytes: capacity?.free) {
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(free)
                        .font(.system(size: 44, weight: .bold, design: .rounded))
                        .minimumScaleFactor(0.6)
                        .lineLimit(1)
                        .contentTransition(.numericText())
                    Text(localization.text("dashboard.free").lowercased())
                        .font(.headline)
                        .foregroundStyle(.white.opacity(0.7))
                }
                .padding(.top, 2)
            }

            let diskCount = array?.disks?.count ?? 0
            let detail = [
                UnraidFormat.size(kilobytes: total).map { "\(localization.text("dashboard.of")) \($0)" },
                diskCount > 0 ? "\(diskCount) \(localization.text("dashboard.arrayDisks").lowercased())" : nil,
            ].compactMap { $0 }.joined(separator: " · ")
            if !detail.isEmpty {
                Text(detail)
                    .font(.footnote)
                    .foregroundStyle(.white.opacity(0.7))
            }

            if let usedFraction {
                UsageBar(fraction: usedFraction, tint: .white, track: .white.opacity(0.22), height: 8)
                    .padding(.vertical, 4)
            }

            HStack(spacing: 8) {
                HeroStat(label: localization.text("dashboard.used"), value: usedFraction.map { UnraidFormat.percent($0 * 100) } ?? "-")
                HeroStat(label: localization.text("dashboard.cacheDrives"), value: "\(array?.caches?.count ?? 0)")
                HeroStat(label: localization.text("native.hottest"), value: ArrayHealth.hottest(array).map { "\(Int($0.rounded())) °C" } ?? "-")
            }
            .padding(.top, 2)

            NavigationLink(value: "array") {
                HeroLinkLabel(text: localization.text("native.arrayDetails"))
            }
            .buttonStyle(.plain)
            .padding(.top, 6)
        }
    }

    private func metrics(_ dashboard: DashboardData) -> some View {
        let cpu = dashboard.metrics?.cpu?.percentTotal
        let memory = dashboard.metrics?.memory?.percentTotal
        let hottest = ArrayHealth.hottest(dashboard.array)

        return HStack(spacing: 10) {
            MetricTile(
                title: localization.text("dashboard.cpu"),
                systemImage: "cpu",
                tint: .blue,
                value: cpu.map { "\(Int($0.rounded()))" } ?? "-",
                unit: "%",
                detail: cpuDetail(dashboard.info?.cpu),
                history: cpuHistory
            )
            MetricTile(
                title: localization.text("dashboard.ram"),
                systemImage: "memorychip",
                tint: .purple,
                value: memory.map { "\(Int($0.rounded()))" } ?? "-",
                unit: "%",
                detail: memoryDetail(dashboard.metrics?.memory),
                history: memoryHistory
            )
            MetricTile(
                title: localization.text("native.hottest"),
                systemImage: "thermometer.medium",
                tint: hottest.map(temperatureTint) ?? .orange,
                value: hottest.map { "\(Int($0.rounded()))" } ?? "-",
                unit: "°",
                detail: ArrayHealth.hottestDiskName(dashboard.array).map(UnraidFormat.diskName),
                history: ArrayHealth.temperatures(dashboard.array).map { $0 / 70 }
            )
        }
    }

    @ViewBuilder
    private func containersSection(_ dashboard: DashboardData) -> some View {
        let containers = dashboard.docker?.containers ?? []
        if !containers.isEmpty {
            let running = containers.filter(\.isRunning)
            SectionLabel(
                title: localization.text("docker.containers"),
                trailing: "\(running.count)/\(containers.count) \(localization.text("docker.running").lowercased())"
            )
            Card {
                ForEach(Array(running.prefix(4).enumerated()), id: \.element.id) { index, item in
                    if index > 0 { CardDivider(inset: 64) }
                    EntityRow(title: item.displayName, subtitle: item.status ?? item.state, isOn: true) {
                        MonogramTile(name: item.displayName, size: 36)
                    }
                }
                if !running.isEmpty { CardDivider() }
                Button {
                    selection = .docker
                } label: {
                    HStack {
                        Text(localization.text("native.allContainers"))
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(.tertiary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 13)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .foregroundStyle(.tint)
            }
        }
    }

    @ViewBuilder
    private func systemSection(_ dashboard: DashboardData) -> some View {
        if let info = dashboard.info {
            SectionLabel(title: localization.text("dashboard.systemOverview"))
            Card {
                let rows = systemRows(info, metrics: dashboard.metrics)
                ForEach(Array(rows.enumerated()), id: \.offset) { index, row in
                    if index > 0 { CardDivider() }
                    MetricRow(title: row.title, value: row.value)
                }
            }
        }
    }

    private func systemRows(_ info: SystemInfo, metrics: Metrics?) -> [(title: String, value: String)] {
        var rows: [(title: String, value: String)] = [(localization.text("dashboard.processor"), info.cpu?.brand ?? "-")]
        if let board = [info.baseboard?.manufacturer, info.baseboard?.model].compactMap({ $0 }).joined(separator: " ").nilIfEmpty {
            rows.append((localization.text("dashboard.motherboard"), board))
        }
        if let total = UnraidFormat.number(metrics?.memory?.total) {
            rows.append((localization.text("dashboard.totalRam"), UnraidFormat.size(total)))
        }
        rows.append((localization.text("native.hostname"), info.os?.hostname ?? "-"))
        return rows
    }

    private func cpuDetail(_ cpu: CPUInfo?) -> String? {
        guard let cpu else { return nil }
        switch (cpu.cores, cpu.threads) {
        case let (cores?, threads?): return "\(cores)C / \(threads)T"
        case let (cores?, nil): return "\(cores)C"
        default: return nil
        }
    }

    private func memoryDetail(_ memory: MemoryMetrics?) -> String? {
        guard let total = UnraidFormat.number(memory?.total), total > 0 else { return nil }
        let used = UnraidFormat.number(memory?.used) ?? total * (memory?.percentTotal ?? 0) / 100
        return "\(UnraidFormat.size(used)) / \(UnraidFormat.size(total))"
    }
}

enum ArrayHealth {
    /// Array capacity, or the pools' combined capacity on servers that only run pools (for example a single ZFS pool).
    static func capacity(_ array: ArrayInfo?) -> DiskCapacity? {
        if let capacity = array?.capacity?.kilobytes, (capacity.total ?? 0) > 0 { return capacity }
        let pools = (array?.caches ?? []).filter { ($0.fsSize ?? 0) > 0 }
        guard !pools.isEmpty else { return nil }
        let total = pools.reduce(0) { $0 + ($1.fsSize ?? 0) }
        let used = pools.reduce(0) { $0 + ($1.fsUsed ?? 0) }
        let free = pools.reduce(0) { $0 + ($1.fsFree ?? max(0, ($1.fsSize ?? 0) - ($1.fsUsed ?? 0))) }
        return DiskCapacity(total: total, used: used, free: free)
    }

    static func isHealthy(_ array: ArrayInfo?) -> Bool {
        let disks = (array?.disks ?? []) + (array?.caches ?? [])
        return disks.allSatisfy { disk in
            guard let status = disk.status, !status.isEmpty else { return true }
            return status.uppercased().contains("OK")
        }
    }

    static func temperatures(_ array: ArrayInfo?) -> [Double] {
        ((array?.disks ?? []) + (array?.caches ?? [])).compactMap(\.temp).filter { $0 > 0 }
    }

    static func hottest(_ array: ArrayInfo?) -> Double? {
        temperatures(array).max()
    }

    static func hottestDiskName(_ array: ArrayInfo?) -> String? {
        ((array?.disks ?? []) + (array?.caches ?? []))
            .filter { ($0.temp ?? 0) > 0 }
            .max { ($0.temp ?? 0) < ($1.temp ?? 0) }?
            .name
    }
}

private extension String {
    var nilIfEmpty: String? { isEmpty ? nil : self }
}

// MARK: - Array

struct ArrayDetailView: View {
    let container: AppContainer
    let viewModel: DashboardViewModel
    @Environment(LocalizationService.self) private var localization
    @State private var segment = Segment.disks
    @State private var confirmingStop = false

    enum Segment: Hashable { case disks, cache, shares }

    var body: some View {
        let array = viewModel.dashboard?.array
        let state = array?.state ?? ""
        let started = state.localizedCaseInsensitiveCompare("STARTED") == .orderedSame

        ScreenScroll {
            Picker("", selection: $segment) {
                Text(localization.text("dashboard.arrayDisks")).tag(Segment.disks)
                Text(localization.text("dashboard.cacheDrives")).tag(Segment.cache)
                Text(localization.text("dashboard.shares")).tag(Segment.shares)
            }
            .pickerStyle(.segmented)
            .padding(.bottom, 4)

            statusHero(array, started: started, state: state)

            switch segment {
            case .disks:
                let disks = array?.disks ?? []
                let capacity = array?.capacity?.kilobytes
                SectionLabel(
                    title: localization.text("dashboard.arrayDisks"),
                    trailing: [UnraidFormat.size(kilobytes: capacity?.used), UnraidFormat.size(kilobytes: capacity?.total)]
                        .compactMap { $0 }
                        .joined(separator: " / ")
                )
                diskCard(disks)
            case .cache:
                let pools = (array?.caches ?? []) + (array?.boot.map { [$0] } ?? [])
                SectionLabel(title: localization.text("dashboard.cacheDrives"))
                diskCard(pools)
            case .shares:
                let shares = viewModel.dashboard?.shares ?? []
                SectionLabel(title: localization.text("dashboard.shares"))
                if shares.isEmpty {
                    ContentUnavailableView(localization.text("common.noData"), systemImage: "folder")
                } else {
                    Card {
                        ForEach(Array(shares.enumerated()), id: \.element.id) { index, share in
                            if index > 0 { CardDivider(inset: 60) }
                            ShareRow(share: share, localization: localization)
                        }
                    }
                }
            }

            if let message = viewModel.errorMessage {
                ErrorBanner(message: message)
            }
        }
        .navigationTitle(localization.text("native.array"))
        .navigationBarTitleDisplayMode(.large)
        .navigationSubtitleIfAvailable(state.isEmpty ? nil : state.capitalized)
        .refreshable { await viewModel.load() }
        .confirmationDialog(
            localization.text("dashboard.stopArrayTitle"),
            isPresented: $confirmingStop,
            titleVisibility: .visible
        ) {
            Button(localization.text("dashboard.stopArrayTitle"), role: .destructive) {
                Task { await viewModel.setArrayStarted(false) }
            }
        } message: {
            Text(localization.text("dashboard.stopArrayMessage"))
        }
    }

    private func statusHero(_ array: ArrayInfo?, started: Bool, state: String) -> some View {
        let healthy = ArrayHealth.isHealthy(array)
        let disks = (array?.disks?.count ?? 0) + (array?.caches?.count ?? 0)
        let colors = !started ? Palette.heroGray : (healthy ? Palette.heroGreen : Palette.heroOrange)

        return HeroCard(colors: colors) {
            HStack {
                HeroCaption(text: localization.text("dashboard.arrayStatus"))
                Spacer()
                if let hottest = ArrayHealth.hottest(array) {
                    Text("\(localization.text("native.hottest")) \(Int(hottest.rounded())) °C")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(.white.opacity(0.8))
                }
            }
            HStack(spacing: 8) {
                Image(systemName: started ? (healthy ? "checkmark.circle.fill" : "exclamationmark.triangle.fill") : "pause.circle.fill")
                    .font(.title)
                    .foregroundStyle(started ? (healthy ? Color.green : Color.orange) : Color.white.opacity(0.8))
                Text(state.isEmpty ? "-" : state.capitalized)
                    .font(.system(size: 34, weight: .bold, design: .rounded))
            }
            Text("\(disks) \(localization.text("dashboard.arrayDisks").lowercased()) · \(localization.text(healthy ? "native.healthy" : "native.attention"))")
                .font(.footnote)
                .foregroundStyle(.white.opacity(0.75))

            HStack(spacing: 10) {
                Button {
                    Task { await viewModel.setArrayStarted(true) }
                } label: {
                    Text(localization.text("dashboard.start").capitalized)
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                }
                .glassButton()
                .disabled(container.session.isDemoMode || started)

                Button {
                    confirmingStop = true
                } label: {
                    Text(localization.text("dashboard.stop").capitalized)
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                }
                .glassButton()
                .disabled(container.session.isDemoMode || !started)
            }
            .controlSize(.large)
            .padding(.top, 6)
        }
    }

    @ViewBuilder
    private func diskCard(_ disks: [Disk]) -> some View {
        if disks.isEmpty {
            ContentUnavailableView(localization.text("common.noData"), systemImage: "internaldrive")
        } else {
            Card {
                ForEach(Array(disks.enumerated()), id: \.element.id) { index, disk in
                    if index > 0 { CardDivider(inset: 60) }
                    DiskRow(disk: disk, localization: localization)
                }
            }
        }
    }
}

// MARK: - Docker

enum RunFilter: Hashable { case all, running, stopped }

struct DockerView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: DockerViewModel
    @State private var filter = RunFilter.all
    @State private var busy: Set<String> = []
    @State private var completed = 0

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: DockerViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    private var visible: [DockerContainer] {
        switch filter {
        case .all: viewModel.containers
        case .running: viewModel.containers.filter(\.isRunning)
        case .stopped: viewModel.containers.filter { !$0.isRunning }
        }
    }

    var body: some View {
        NavigationStack {
            ScreenScroll {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                Picker("", selection: $filter) {
                    Text(localization.text("notifications.all")).tag(RunFilter.all)
                    Text(localization.text("docker.running")).tag(RunFilter.running)
                    Text(localization.text("docker.stopped")).tag(RunFilter.stopped)
                }
                .pickerStyle(.segmented)
                .padding(.bottom, 4)

                if visible.isEmpty {
                    if viewModel.isLoading {
                        ProgressView().frame(maxWidth: .infinity).padding(40)
                    } else {
                        ContentUnavailableView(localization.text("docker.noContainers"), systemImage: "shippingbox")
                    }
                } else {
                    Card {
                        ForEach(Array(visible.enumerated()), id: \.element.id) { index, item in
                            if index > 0 { CardDivider(inset: 64) }
                            EntityRow(
                                title: item.displayName,
                                subtitle: [item.status ?? item.state, item.image].compactMap { $0 }.first,
                                isOn: item.isRunning,
                                dimmed: !item.isRunning
                            ) {
                                MonogramTile(name: item.displayName)
                            } trailing: {
                                if busy.contains(item.id) {
                                    ProgressView().frame(width: 44, height: 44)
                                } else {
                                    GlassIconButton(
                                        systemImage: item.isRunning ? "stop.fill" : "play.fill",
                                        label: localization.text(item.isRunning ? "docker.stop" : "docker.start")
                                    ) {
                                        perform(item, steps: [!item.isRunning])
                                    }
                                }
                            }
                            .contextMenu {
                                if item.isRunning {
                                    Button(localization.text("docker.restart"), systemImage: "arrow.clockwise") { perform(item, steps: [false, true]) }
                                    Button(localization.text("docker.stop"), systemImage: "stop.fill", role: .destructive) { perform(item, steps: [false]) }
                                } else {
                                    Button(localization.text("docker.start"), systemImage: "play.fill") { perform(item, steps: [true]) }
                                }
                            }
                        }
                    }
                }

                if let message = viewModel.actionMessage {
                    DemoBanner(message: message)
                }
                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
            .sensoryFeedback(.success, trigger: completed)
            .navigationTitle(localization.text("docker.title"))
            .navigationSubtitleIfAvailable(countSummary(running: viewModel.containers.filter(\.isRunning).count, total: viewModel.containers.count))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    private func countSummary(running: Int, total: Int) -> String? {
        guard total > 0 else { return nil }
        return "\(running) \(localization.text("docker.running").lowercased()) · \(total - running) \(localization.text("docker.stopped").lowercased())"
    }

    /// Runs start/stop steps in order (stop then start is a restart), with a spinner on the row
    /// and a success haptic when the container reaches the new state.
    private func perform(_ item: DockerContainer, steps: [Bool]) {
        if container.session.isDemoMode {
            viewModel.actionMessage = localization.text("native.demoDockerDisabled")
            return
        }
        busy.insert(item.id)
        Task {
            for running in steps {
                viewModel.errorMessage = nil
                await viewModel.setRunning(running, container: item)
                if viewModel.errorMessage != nil { break }
            }
            busy.remove(item.id)
            if viewModel.errorMessage == nil { completed += 1 }
        }
    }
}

// MARK: - VMs

struct VMsView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: VMsViewModel
    @State private var busy: Set<String> = []
    @State private var completed = 0

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: VMsViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    var body: some View {
        let running = viewModel.vms.filter(\.isRunning).count

        NavigationStack {
            ScreenScroll {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                if !viewModel.vms.isEmpty {
                    HeroCard(colors: Palette.heroPurple) {
                        HStack(spacing: 8) {
                            heroCount(localization.text("vms.poweredOn"), running)
                            heroCount(localization.text("vms.poweredOff"), viewModel.vms.count - running)
                            heroCount(localization.text("common.total"), viewModel.vms.count)
                        }
                    }
                }

                if viewModel.vms.isEmpty {
                    if viewModel.isLoading {
                        ProgressView().frame(maxWidth: .infinity).padding(40)
                    } else {
                        ContentUnavailableView(localization.text("vms.noVMs"), systemImage: "desktopcomputer")
                    }
                } else {
                    Card {
                        ForEach(Array(viewModel.vms.enumerated()), id: \.element.id) { index, vm in
                            if index > 0 { CardDivider(inset: 64) }
                            EntityRow(
                                title: vm.name,
                                subtitle: localization.text(vm.isRunning ? "vms.running" : "vms.stopped"),
                                isOn: vm.isRunning,
                                dimmed: !vm.isRunning
                            ) {
                                IconTile(systemImage: "desktopcomputer", tint: Palette.tint(for: vm.name), size: 38)
                            } trailing: {
                                if busy.contains(vm.id) {
                                    ProgressView().frame(width: 44, height: 44)
                                } else {
                                    GlassIconButton(
                                        systemImage: vm.isRunning ? "stop.fill" : "play.fill",
                                        label: localization.text(vm.isRunning ? "vms.stop" : "vms.start")
                                    ) {
                                        setRunning(!vm.isRunning, vm)
                                    }
                                }
                            }
                            .contextMenu {
                                if vm.isRunning {
                                    Button(localization.text("vms.stop"), systemImage: "stop.fill", role: .destructive) { setRunning(false, vm) }
                                } else {
                                    Button(localization.text("vms.start"), systemImage: "play.fill") { setRunning(true, vm) }
                                }
                            }
                        }
                    }
                }

                if let message = viewModel.actionMessage {
                    DemoBanner(message: message)
                }
                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
            .sensoryFeedback(.success, trigger: completed)
            .navigationTitle(localization.text("vms.title"))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    private func heroCount(_ label: String, _ value: Int) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            HeroCaption(text: label)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            Text("\(value)")
                .font(.system(size: 30, weight: .bold, design: .rounded))
                .monospacedDigit()
                .contentTransition(.numericText())
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private func setRunning(_ running: Bool, _ vm: VirtualMachine) {
        if container.session.isDemoMode {
            viewModel.actionMessage = localization.text("native.demoVMDisabled")
        } else {
            busy.insert(vm.id)
            Task {
                viewModel.errorMessage = nil
                await viewModel.setRunning(running, vm: vm)
                busy.remove(vm.id)
                if viewModel.errorMessage == nil { completed += 1 }
            }
        }
    }
}

// MARK: - Alerts

struct NotificationsView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @Environment(\.openURL) private var openURL
    @State private var viewModel: NotificationsViewModel

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: NotificationsViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            ScreenScroll {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                Picker("", selection: $viewModel.selectedType) {
                    Text(localization.text("notifications.unread")).tag(NotificationListType.unread)
                    Text(localization.text("notifications.archived")).tag(NotificationListType.archive)
                }
                .pickerStyle(.segmented)
                .padding(.bottom, 4)
                .onChange(of: viewModel.selectedType) { _, _ in
                    Task { await viewModel.load() }
                }

                if viewModel.isLoading, viewModel.payload == nil {
                    ProgressView().frame(maxWidth: .infinity).padding(40)
                } else if let notifications = viewModel.payload?.list, !notifications.isEmpty {
                    ForEach(notifications) { notification in
                        notificationCard(notification)
                    }
                } else if !viewModel.isLoading {
                    ContentUnavailableView(
                        localization.text("notifications.noNotifications"),
                        systemImage: "bell.slash",
                        description: viewModel.importanceFilter == .all ? nil : Text(localization.text("notifications.noNotificationsFiltered"))
                    )
                }

                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
            .navigationTitle(localization.text("notifications.alerts"))
            .navigationSubtitleIfAvailable(unreadSummary)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Picker(localization.text("native.importance"), selection: $viewModel.importanceFilter) {
                            Label(localization.text("notifications.all"), systemImage: "tray.full").tag(NotificationImportanceFilter.all)
                            Label(localization.text("notifications.alerts"), systemImage: "exclamationmark.octagon").tag(NotificationImportanceFilter.alert)
                            Label(localization.text("notifications.warnings"), systemImage: "exclamationmark.triangle").tag(NotificationImportanceFilter.warning)
                            Label(localization.text("notifications.info"), systemImage: "info.circle").tag(NotificationImportanceFilter.info)
                        }
                    } label: {
                        Label(
                            localization.text("native.importance"),
                            systemImage: viewModel.importanceFilter == .all
                                ? "line.3.horizontal.decrease.circle"
                                : "line.3.horizontal.decrease.circle.fill"
                        )
                    }
                }
            }
            .onChange(of: viewModel.importanceFilter) { _, _ in
                Task { await viewModel.load() }
            }
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    private var unreadSummary: String? {
        guard let unread = viewModel.payload?.overview?.unread?.total else { return nil }
        return "\(unread) \(localization.text("notifications.unread").lowercased())"
    }

    private func notificationCard(_ notification: UnraidNotification) -> some View {
        let style = importanceStyle(notification.importance)
        return Button {
            if let link = notification.link, let url = URL(string: link) {
                openURL(url)
            }
        } label: {
            HStack(alignment: .top, spacing: 12) {
                IconTile(systemImage: style.icon, tint: style.tint)
                    .accessibilityLabel(style.label)
                VStack(alignment: .leading, spacing: 3) {
                    HStack(alignment: .firstTextBaseline) {
                        Text(notification.title ?? notification.subject ?? localization.text("notifications.title"))
                            .font(.body.weight(.semibold))
                            .lineLimit(2)
                        Spacer(minLength: 8)
                        Text(notification.formattedTimestamp ?? localization.text("notifications.unknownTime"))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    if let subject = notification.subject {
                        Text(displaySubject(from: subject))
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(style.tint)
                    }
                    if let description = notification.description {
                        Text(description)
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.leading)
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.cardBackground, in: .rect(cornerRadius: 22, style: .continuous))
            .contentShape(.rect(cornerRadius: 22))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
    }

    private func importanceStyle(_ importance: String?) -> (icon: String, tint: Color, label: String) {
        switch importance?.uppercased() {
        case "ALERT": ("exclamationmark.octagon.fill", .red, localization.text("notifications.alerts"))
        case "WARNING": ("exclamationmark.triangle.fill", .orange, localization.text("notifications.warnings"))
        default: ("info.circle.fill", .blue, localization.text("notifications.info"))
        }
    }

    private func displaySubject(from rawSubject: String) -> String {
        let pattern = #"^(?:Notice|Alert|Warning)\s*\[[^\]]+\]\s*-\s*(.+?)\s*(?:\[[^\]]+\])?$"#
        guard let regex = try? NSRegularExpression(pattern: pattern),
              let match = regex.firstMatch(in: rawSubject, range: NSRange(rawSubject.startIndex..., in: rawSubject)),
              match.numberOfRanges > 1,
              let range = Range(match.range(at: 1), in: rawSubject) else {
            return rawSubject
        }

        let text = String(rawSubject[range])
        return text.prefix(1).uppercased() + text.dropFirst()
    }
}

// MARK: - Search

struct SearchView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var dashboard: DashboardViewModel
    @State private var vms: VMsViewModel
    @State private var query = LaunchRoute.search

    init(container: AppContainer) {
        self.container = container
        _dashboard = State(initialValue: DashboardViewModel(
            graphQL: container.graphQL,
            storage: container.storage,
            demoData: container.demoData,
            session: container.session
        ))
        _vms = State(initialValue: VMsViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    private func matches(_ text: String?) -> Bool {
        guard let text else { return false }
        return text.localizedCaseInsensitiveContains(query)
    }

    var body: some View {
        let term = query.trimmingCharacters(in: .whitespaces)
        let containers = term.isEmpty ? [] : (dashboard.dashboard?.docker?.containers ?? []).filter { matches($0.displayName) || matches($0.image) }
        let machines = term.isEmpty ? [] : vms.vms.filter { matches($0.name) }
        let shares = term.isEmpty ? [] : (dashboard.dashboard?.shares ?? []).filter { matches($0.name) || matches($0.comment) }
        let disks = term.isEmpty ? [] : ((dashboard.dashboard?.array?.disks ?? []) + (dashboard.dashboard?.array?.caches ?? []))
            .filter { matches($0.name) || matches(UnraidFormat.diskName($0.name)) || matches($0.device) }

        NavigationStack {
            ScreenScroll {
                if term.isEmpty {
                    ContentUnavailableView(
                        localization.text("common.search"),
                        systemImage: "magnifyingglass",
                        description: Text(localization.text("native.searchPrompt"))
                    )
                    .padding(.top, 60)
                } else if containers.isEmpty, machines.isEmpty, shares.isEmpty, disks.isEmpty {
                    ContentUnavailableView.search(text: term)
                        .padding(.top, 60)
                } else {
                    if !containers.isEmpty {
                        SectionLabel(title: localization.text("docker.containers"))
                        Card {
                            ForEach(Array(containers.enumerated()), id: \.element.id) { index, item in
                                if index > 0 { CardDivider(inset: 64) }
                                EntityRow(title: item.displayName, subtitle: item.status ?? item.state, isOn: item.isRunning, dimmed: !item.isRunning) {
                                    MonogramTile(name: item.displayName)
                                }
                            }
                        }
                    }
                    if !machines.isEmpty {
                        SectionLabel(title: localization.text("vms.title"))
                        Card {
                            ForEach(Array(machines.enumerated()), id: \.element.id) { index, vm in
                                if index > 0 { CardDivider(inset: 64) }
                                EntityRow(title: vm.name, subtitle: localization.text(vm.isRunning ? "vms.running" : "vms.stopped"), isOn: vm.isRunning, dimmed: !vm.isRunning) {
                                    IconTile(systemImage: "desktopcomputer", tint: Palette.tint(for: vm.name), size: 38)
                                }
                            }
                        }
                    }
                    if !disks.isEmpty {
                        SectionLabel(title: localization.text("dashboard.arrayDisks"))
                        Card {
                            ForEach(Array(disks.enumerated()), id: \.element.id) { index, disk in
                                if index > 0 { CardDivider(inset: 60) }
                                DiskRow(disk: disk, localization: localization)
                            }
                        }
                    }
                    if !shares.isEmpty {
                        SectionLabel(title: localization.text("dashboard.shares"))
                        Card {
                            ForEach(Array(shares.enumerated()), id: \.element.id) { index, share in
                                if index > 0 { CardDivider(inset: 60) }
                                ShareRow(share: share, localization: localization)
                            }
                        }
                    }
                }
            }
            .navigationTitle(localization.text("common.search"))
            .searchable(text: $query, prompt: localization.text("native.searchPrompt"))
            .task {
                async let a: Void = dashboard.load()
                async let b: Void = vms.load()
                _ = await (a, b)
            }
        }
    }
}

// MARK: - Settings

struct CloseButton: View {
    var action: () -> Void
    @Environment(LocalizationService.self) private var localization

    var body: some View {
        Button(action: action) {
            Label(localization.text("common.close"), systemImage: "xmark")
        }
    }
}

struct SettingsView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @Environment(\.dismiss) private var dismiss
    @State private var viewModel: SettingsViewModel
    @State private var confirmingLogout = false

    private static let privacyURL = URL(string: "https://github.com/shreyaspapi/parity/blob/main/PRIVACY_POLICY.md")!
    private static let reviewURL = URL(string: "https://apps.apple.com/app/id6755063221?action=write-review")!

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: SettingsViewModel(preferences: container.preferences, localization: container.localization, session: container.session))
    }

    private var version: String {
        let info = Bundle.main.infoDictionary
        let short = info?["CFBundleShortVersionString"] as? String ?? "-"
        let build = info?["CFBundleVersion"] as? String
        return build.map { "\(short) (\($0))" } ?? short
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            Form {
                Section {
                    HStack(spacing: 12) {
                        IconTile(systemImage: "server.rack", tint: .orange, size: 44)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(container.session.activeServerName ?? localization.text("settings.notConnected"))
                                .font(.body.weight(.semibold))
                            HStack(spacing: 5) {
                                StatusDot(isOn: container.session.activeServerName != nil)
                                Text(container.session.isDemoMode ? localization.text("native.demoNoConnection") : (container.session.activeServerURL ?? "-"))
                                    .font(.footnote)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                                    .truncationMode(.middle)
                            }
                        }
                    }
                    .padding(.vertical, 2)
                    .accessibilityElement(children: .combine)

                    NavigationLink(localization.text("settings.manageSavedServers")) {
                        ServersView(container: container)
                    }
                }

                Section(localization.text("settings.appearance")) {
                    Picker(localization.text("settings.theme"), selection: $viewModel.settings.theme) {
                        Text(localization.text("settings.automatic")).tag(AppTheme.system)
                        Text(localization.text("settings.light")).tag(AppTheme.light)
                        Text(localization.text("settings.dark")).tag(AppTheme.dark)
                    }
                    .onChange(of: viewModel.settings.theme) { _, theme in
                        viewModel.updateTheme(theme)
                    }

                    Picker(localization.text("settings.language"), selection: Binding(
                        get: { localization.locale },
                        set: { viewModel.updateLocale($0) }
                    )) {
                        ForEach(localization.availableLocales) { locale in
                            Text(locale.displayName).tag(locale)
                        }
                    }
                }

                Section {
                    Picker(localization.text("settings.pollingFrequency"), selection: $viewModel.settings.pollingInterval) {
                        Text(localization.text("native.seconds3")).tag(TimeInterval(3))
                        Text(localization.text("native.seconds5")).tag(TimeInterval(5))
                        Text(localization.text("native.seconds10")).tag(TimeInterval(10))
                        Text(localization.text("native.seconds15")).tag(TimeInterval(15))
                        Text(localization.text("native.seconds30")).tag(TimeInterval(30))
                        Text(localization.text("native.minute1")).tag(TimeInterval(60))
                        Text(localization.text("native.disabled")).tag(TimeInterval(0))
                    }
                    .onChange(of: viewModel.settings.pollingInterval) { _, interval in
                        viewModel.updatePollingInterval(interval)
                    }
                } header: {
                    Text(localization.text("settings.dataRefresh"))
                } footer: {
                    Text(localization.text("settings.howOftenRefreshData"))
                }

                Section(localization.text("settings.about")) {
                    Link(destination: Self.privacyURL) {
                        linkRow(localization.text("native.privacyPolicy"), systemImage: "hand.raised")
                    }
                    Link(destination: Self.reviewURL) {
                        linkRow(localization.text("native.rateApp"), systemImage: "star")
                    }
                    LabeledContent(localization.text("settings.version"), value: version)
                }

                Section {
                    Button(localization.text("settings.logout"), role: .destructive) {
                        confirmingLogout = true
                    }
                }
            }
            .navigationTitle(localization.text("settings.title"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    CloseButton { dismiss() }
                }
            }
            .confirmationDialog(localization.text("settings.logoutConfirm"), isPresented: $confirmingLogout, titleVisibility: .visible) {
                Button(localization.text("settings.logout"), role: .destructive) {
                    dismiss()
                    container.session.logout()
                }
            }
        }
    }

    private func linkRow(_ title: String, systemImage: String) -> some View {
        HStack {
            Label(title, systemImage: systemImage)
                .foregroundStyle(.primary)
            Spacer()
            Image(systemName: "arrow.up.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
    }
}

// MARK: - Servers

struct ServersView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: ServerManagementViewModel
    @State private var showingAddServer = false

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: ServerManagementViewModel(storage: container.storage, session: container.session))
    }

    var body: some View {
        List {
            if viewModel.servers.isEmpty {
                ContentUnavailableView(localization.text("servers.noSavedServers"), systemImage: "server.rack")
            }

            Section {
                ForEach(Array(viewModel.servers.enumerated()), id: \.element.id) { index, server in
                    let isActive = viewModel.activeServerId == server.id
                    Button {
                        guard !isActive else { return }
                        Task { await viewModel.makeActive(server) }
                    } label: {
                        HStack(spacing: 12) {
                            IconTile(systemImage: "server.rack", tint: Self.serverTints[index % Self.serverTints.count], size: 44)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(server.name)
                                    .font(.body.weight(.semibold))
                                Text(server.serverURL)
                                    .font(.footnote)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                                    .truncationMode(.middle)
                            }
                            Spacer()
                            if isActive {
                                Image(systemName: "checkmark")
                                    .font(.body.weight(.semibold))
                                    .foregroundStyle(.tint)
                                    .accessibilityLabel(localization.text("settings.activeServer"))
                            }
                        }
                        .foregroundStyle(.primary)
                        .padding(.vertical, 2)
                    }
                    .swipeActions {
                        Button(localization.text("servers.remove"), role: .destructive) {
                            viewModel.remove(server)
                        }
                        if !isActive {
                            Button(localization.text("servers.makeActive")) {
                                Task { await viewModel.makeActive(server) }
                            }
                            .tint(.blue)
                        }
                    }
                }
            } footer: {
                if !viewModel.servers.isEmpty {
                    Label(localization.text("native.serversFooter"), systemImage: "lock.fill")
                }
            }

            if let message = viewModel.errorMessage {
                ErrorBanner(message: message)
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
            }
        }
        .navigationTitle(localization.text("servers.title"))
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showingAddServer = true
                } label: {
                    Label(localization.text("servers.addServer"), systemImage: "plus")
                }
            }
        }
        .sheet(isPresented: $showingAddServer) {
            AddServerView(viewModel: viewModel)
        }
        .onAppear { viewModel.reload() }
    }

    private static let serverTints: [Color] = [.orange, .indigo, .teal, .purple, .pink, .green]
}

struct AddServerView: View {
    let viewModel: ServerManagementViewModel
    @Environment(\.dismiss) private var dismiss
    @Environment(LocalizationService.self) private var localization
    @State private var name = ""
    @State private var serverURL = ""
    @State private var apiKey = ""
    @State private var allowsSelfSignedCertificate = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(localization.text("servers.name"), text: $name, prompt: Text(localization.text("servers.namePlaceholder")))
                    TextField(localization.text("servers.serverUrl"), text: $serverURL, prompt: Text(localization.text("servers.serverUrlPlaceholder")))
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                    SecureField(localization.text("servers.apiKey"), text: $apiKey, prompt: Text(localization.text("servers.apiKeyPlaceholder")))
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                }

                Section {
                    Toggle(localization.text("native.allowSelfSignedCertificate"), isOn: $allowsSelfSignedCertificate)
                } footer: {
                    Text(localization.text("native.sslLoginHint"))
                }

                if let message = viewModel.errorMessage {
                    Section {
                        Text(message).foregroundStyle(.red)
                    }
                }
            }
            .scrollDismissesKeyboard(.interactively)
            .navigationTitle(localization.text("servers.addNewServer"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    CloseButton { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        Task {
                            await viewModel.addServer(
                                name: name,
                                serverURL: serverURL,
                                apiKey: apiKey,
                                allowsSelfSignedCertificate: allowsSelfSignedCertificate
                            )
                            if viewModel.errorMessage == nil {
                                dismiss()
                            }
                        }
                    } label: {
                        Label(localization.text("common.save"), systemImage: "checkmark")
                    }
                    .disabled(serverURL.isEmpty || apiKey.isEmpty || viewModel.isWorking)
                }
            }
        }
    }
}

@MainActor
private func runAutoRefresh(preferences: AppPreferences, action: @escaping () async -> Void) async {
    await action()

    while !Task.isCancelled {
        let interval = preferences.settings.pollingInterval
        guard interval > 0 else { return }

        try? await Task.sleep(nanoseconds: UInt64(interval * 1_000_000_000))
        guard !Task.isCancelled else { return }
        await action()
    }
}
