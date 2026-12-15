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
        .background(.background)
    }
}

struct LoginView: View {
    let session: SessionViewModel
    @Environment(LocalizationService.self) private var localization
    @State private var serverURL = ""
    @State private var apiKey = ""
    @State private var allowsSelfSignedCertificate = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    VStack(alignment: .leading, spacing: 8) {
                        Image(systemName: "server.rack")
                            .font(.system(size: 48, weight: .semibold))
                            .foregroundStyle(.blue)
                            .accessibilityHidden(true)

                        Text(localization.text("login.title"))
                            .font(.largeTitle.bold())

                        Text(localization.text("login.subtitle"))
                            .font(.body)
                            .foregroundStyle(.secondary)
                    }

                    VStack(spacing: 16) {
                        TextField(localization.text("login.serverIP"), text: $serverURL)
                            .keyboardType(.URL)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .textContentType(.URL)
                            .accessibilityLabel(localization.text("login.serverIP"))

                        SecureField(localization.text("login.apiKey"), text: $apiKey)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .accessibilityLabel(localization.text("login.apiKey"))

                        Toggle(localization.text("native.allowSelfSignedCertificate"), isOn: $allowsSelfSignedCertificate)
                            .font(.callout)
                    }
                    .textFieldStyle(.roundedBorder)

                    Text(localization.text("native.sslLoginHint"))
                        .font(.footnote)
                        .foregroundStyle(.secondary)

                    if let message = session.errorMessage {
                        ErrorBanner(message: message)
                    }

                    Button {
                        Task {
                            await session.login(
                                serverURL: serverURL,
                                apiKey: apiKey,
                                allowsSelfSignedCertificate: allowsSelfSignedCertificate
                            )
                        }
                    } label: {
                        Label(localization.text("login.connect"), systemImage: "checkmark.circle.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .controlSize(.large)
                    .disabled(session.isWorking)

                    HStack {
                        Rectangle().frame(height: 1).foregroundStyle(Color(uiColor: .separator))
                        Text(localization.text("login.or"))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Rectangle().frame(height: 1).foregroundStyle(Color(uiColor: .separator))
                    }

                    Button {
                        session.enableDemoMode()
                    } label: {
                        Label(localization.text("login.tryDemo"), systemImage: "play.circle")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.large)
                    .disabled(session.isWorking)

                    Text(localization.text("login.footer"))
                        .font(.footnote)
                        .foregroundStyle(.secondary)

                    Text(localization.text("native.demoReviewNote"))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                .padding(24)
                .frame(maxWidth: 560)
            }
            .frame(maxWidth: .infinity)
            .background(.background)
        }
    }
}

struct MainTabView: View {
    let container: AppContainer

    var body: some View {
        TabView {
            DashboardView(container: container)
                .tabItem { Label(container.localization.text("dashboard.title"), systemImage: "gauge.with.dots.needle.67percent") }

            DockerView(container: container)
                .tabItem { Label(container.localization.text("docker.title"), systemImage: "shippingbox") }

            VMsView(container: container)
                .tabItem { Label(container.localization.text("native.tabVMs"), systemImage: "desktopcomputer") }

            NotificationsView(container: container)
                .tabItem { Label(container.localization.text("notifications.title"), systemImage: "bell") }

            SettingsView(container: container)
                .tabItem { Label(container.localization.text("settings.title"), systemImage: "gearshape") }
        }
    }
}

struct DashboardView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: DashboardViewModel

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: DashboardViewModel(
            graphQL: container.graphQL,
            storage: container.storage,
            demoData: container.demoData,
            session: container.session
        ))
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            Group {
                if horizontalSizeClass == .regular, let dashboard = viewModel.dashboard {
                    wideLayout(dashboard)
                } else {
                    compactList
                }
            }
            .navigationTitle(localization.text("dashboard.title"))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    // MARK: Compact (iPhone) layout

    private var compactList: some View {
            List {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                if let dashboard = viewModel.dashboard {
                    Section {
                        serverHeader(dashboard)
                    }

                    Section(localization.text("dashboard.performanceTrends")) {
                        HStack(spacing: 8) {
                            UsageGaugeCard(
                                title: localization.text("dashboard.cpu"),
                                fraction: (dashboard.metrics?.cpu?.percentTotal ?? 0) / 100,
                                detail: cpuDetail(dashboard.info?.cpu),
                                tint: usageTint((dashboard.metrics?.cpu?.percentTotal ?? 0) / 100)
                            )
                            Divider()
                            UsageGaugeCard(
                                title: localization.text("dashboard.ram"),
                                fraction: (dashboard.metrics?.memory?.percentTotal ?? 0) / 100,
                                detail: memoryDetail(dashboard.metrics?.memory),
                                tint: usageTint((dashboard.metrics?.memory?.percentTotal ?? 0) / 100)
                            )
                        }
                    }

                    if let array = dashboard.array {
                        if let capacity = array.capacity?.kilobytes, let total = capacity.total, total > 0 {
                            Section(localization.text("dashboard.storage")) {
                                storageSummary(capacity: capacity, total: total, array: array)
                                    .padding(.vertical, 4)
                            }
                        }

                        if let disks = array.disks, !disks.isEmpty {
                            Section(localization.text("dashboard.arrayDisks")) {
                                ForEach(disks) { disk in
                                    DiskRow(disk: disk, localization: localization)
                                }
                            }
                        }

                        let pools = (array.caches ?? []) + (array.boot.map { [$0] } ?? [])
                        if !pools.isEmpty {
                            Section(localization.text("dashboard.cacheDrives")) {
                                ForEach(pools) { disk in
                                    DiskRow(disk: disk, localization: localization)
                                }
                            }
                        }
                    }

                    if let shares = dashboard.shares, !shares.isEmpty {
                        Section(localization.text("dashboard.shares")) {
                            ForEach(shares) { share in
                                ShareRow(share: share, localization: localization)
                            }
                        }
                    }

                    if let info = dashboard.info {
                        Section(localization.text("dashboard.systemOverview")) {
                            ForEach(systemRows(info, metrics: dashboard.metrics), id: \.title) { row in
                                MetricRow(title: row.title, value: row.value)
                            }
                        }
                    }

                    if let array = dashboard.array {
                        Section(localization.text("dashboard.arrayControl")) {
                            arrayStartButton(array)
                            arrayStopButton(array)
                        }
                    }

                } else if viewModel.isLoading {
                    LoadingStateView(message: localization.text("loadingMessages.systemInfo"))
                } else {
                    ContentUnavailableView(localization.text("common.noData"), systemImage: "server.rack")
                }

                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
    }

    // MARK: Regular (iPad, unfolded) layout

    private func wideLayout(_ dashboard: DashboardData) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                        .padding(14)
                        .background(.background.secondary, in: .rect(cornerRadius: 20))
                }

                CardSection {
                    serverHeader(dashboard)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                }

                HStack(alignment: .top, spacing: 20) {
                    CardSection(title: localization.text("dashboard.performanceTrends")) {
                        HStack(spacing: 8) {
                            UsageGaugeCard(
                                title: localization.text("dashboard.cpu"),
                                fraction: (dashboard.metrics?.cpu?.percentTotal ?? 0) / 100,
                                detail: cpuDetail(dashboard.info?.cpu),
                                tint: usageTint((dashboard.metrics?.cpu?.percentTotal ?? 0) / 100)
                            )
                            Divider()
                            UsageGaugeCard(
                                title: localization.text("dashboard.ram"),
                                fraction: (dashboard.metrics?.memory?.percentTotal ?? 0) / 100,
                                detail: memoryDetail(dashboard.metrics?.memory),
                                tint: usageTint((dashboard.metrics?.memory?.percentTotal ?? 0) / 100)
                            )
                        }
                        .padding(12)
                    }

                    if let array = dashboard.array, let capacity = array.capacity?.kilobytes, let total = capacity.total, total > 0 {
                        CardSection(title: localization.text("dashboard.storage")) {
                            storageSummary(capacity: capacity, total: total, array: array)
                                .padding(16)
                                .frame(maxHeight: .infinity, alignment: .center)
                        }
                    }
                }
                .fixedSize(horizontal: false, vertical: true)

                HStack(alignment: .top, spacing: 20) {
                    VStack(spacing: 20) {
                        if let disks = dashboard.array?.disks, !disks.isEmpty {
                            CardSection(title: localization.text("dashboard.arrayDisks")) {
                                CardRows(disks) { DiskRow(disk: $0, localization: localization) }
                            }
                        }
                        let pools = (dashboard.array?.caches ?? []) + (dashboard.array?.boot.map { [$0] } ?? [])
                        if !pools.isEmpty {
                            CardSection(title: localization.text("dashboard.cacheDrives")) {
                                CardRows(pools) { DiskRow(disk: $0, localization: localization) }
                            }
                        }
                    }

                    VStack(spacing: 20) {
                        if let shares = dashboard.shares, !shares.isEmpty {
                            CardSection(title: localization.text("dashboard.shares")) {
                                CardRows(shares) { ShareRow(share: $0, localization: localization) }
                            }
                        }
                        if let info = dashboard.info {
                            CardSection(title: localization.text("dashboard.systemOverview")) {
                                CardRows(systemRows(info, metrics: dashboard.metrics), id: \.title) { MetricRow(title: $0.title, value: $0.value) }
                            }
                        }
                        if let array = dashboard.array {
                            CardSection(title: localization.text("dashboard.arrayControl")) {
                                HStack(spacing: 12) {
                                    arrayStartButton(array)
                                        .frame(maxWidth: .infinity)
                                    arrayStopButton(array)
                                        .frame(maxWidth: .infinity)
                                }
                                .buttonStyle(.bordered)
                                .controlSize(.large)
                                .padding(12)
                            }
                        }
                    }
                }

                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 24)
        }
        .background(Color(uiColor: .systemGroupedBackground))
    }

    // MARK: Shared pieces

    private func storageSummary(capacity: DiskCapacity, total: Double, array: ArrayInfo) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(UnraidFormat.size(kilobytes: capacity.used) ?? "0")
                    .font(.system(.title2, design: .rounded).weight(.bold))
                Text("\(localization.text("dashboard.of")) \(UnraidFormat.size(kilobytes: total) ?? "-")")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Spacer()
                Text(UnraidFormat.percent((capacity.used ?? 0) / total * 100))
                    .font(.subheadline.weight(.semibold))
                    .monospacedDigit()
            }
            CapacityBar(fraction: (capacity.used ?? 0) / total)
            HStack {
                Text("\(localization.text("dashboard.free")): \(UnraidFormat.size(kilobytes: capacity.free) ?? "-")")
                Spacer()
                if let disks = array.capacity?.disks?.total {
                    Text("\(Int(disks)) \(localization.text("dashboard.arrayDisks"))")
                }
            }
            .font(.caption)
            .foregroundStyle(.secondary)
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
        rows.append((localization.text("native.unraid"), info.versions?.core?.unraid ?? "-"))
        if let uptime = UnraidFormat.uptime(info.os?.uptime) {
            rows.append((localization.text("dashboard.uptime"), uptime))
        }
        return rows
    }

    private func arrayStartButton(_ array: ArrayInfo) -> some View {
        Button(localization.text("dashboard.start")) {
            Task { await viewModel.setArrayStarted(true) }
        }
        .disabled(container.session.isDemoMode || array.state?.localizedCaseInsensitiveCompare("STARTED") == .orderedSame)
    }

    private func arrayStopButton(_ array: ArrayInfo) -> some View {
        Button(localization.text("dashboard.stop"), role: .destructive) {
            Task { await viewModel.setArrayStarted(false) }
        }
        .disabled(container.session.isDemoMode || array.state?.localizedCaseInsensitiveCompare("STOPPED") == .orderedSame)
    }

    private func serverHeader(_ dashboard: DashboardData) -> some View {
        let state = dashboard.array?.state ?? ""
        let started = state.localizedCaseInsensitiveCompare("STARTED") == .orderedSame
        let name = dashboard.vars?.name ?? dashboard.info?.os?.hostname ?? container.session.activeServerName ?? "Unraid"
        let details = [
            dashboard.info?.versions?.core?.unraid.map { "\(localization.text("native.unraid")) \($0)" },
            UnraidFormat.uptime(dashboard.info?.os?.uptime).map { "\(localization.text("dashboard.uptime")) \($0)" },
        ].compactMap { $0 }

        return HStack(spacing: 14) {
            IconTile(systemImage: "server.rack", tint: .blue, size: 52)
            VStack(alignment: .leading, spacing: 3) {
                Text(name)
                    .font(.title3.weight(.bold))
                    .lineLimit(1)
                Text(details.joined(separator: " · "))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
            }
            Spacer(minLength: 8)
            if !state.isEmpty {
                StatusPill(text: state.capitalized, isActive: started)
            }
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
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
        return "\(UnraidFormat.size(used)) \(localization.text("dashboard.of")) \(UnraidFormat.size(total))"
    }
}

private extension String {
    var nilIfEmpty: String? { isEmpty ? nil : self }
}

struct DockerView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: DockerViewModel

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: DockerViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            List {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                if viewModel.filteredContainers.isEmpty, !viewModel.isLoading {
                    ContentUnavailableView(localization.text("docker.noContainers"), systemImage: "shippingbox")
                }

                if !viewModel.containers.isEmpty, viewModel.searchText.isEmpty {
                    Section {
                        RunningSummary(
                            runningTitle: localization.text("docker.running"),
                            running: viewModel.containers.filter(\.isRunning).count,
                            stoppedTitle: localization.text("docker.stopped"),
                            stopped: viewModel.containers.filter { !$0.isRunning }.count
                        )
                    }
                }

                Section {
                    ForEach(viewModel.filteredContainers) { item in
                        ServiceRow(
                            name: item.displayName,
                            subtitle: item.image,
                            detail: item.status,
                            systemImage: "shippingbox.fill",
                            isRunning: item.isRunning,
                            stateText: localization.text(item.isRunning ? "docker.running" : "docker.stopped"),
                            startLabel: localization.text("docker.start"),
                            stopLabel: localization.text("docker.stop")
                        ) { start in
                            setRunning(start, item)
                        }
                        .swipeActions {
                            Button(localization.text(item.isRunning ? "docker.stop" : "docker.start"), role: item.isRunning ? .destructive : nil) {
                                setRunning(!item.isRunning, item)
                            }
                            .tint(item.isRunning ? .red : .green)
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
            .navigationTitle(localization.text("docker.title"))
            .searchable(text: $viewModel.searchText, prompt: localization.text("docker.searchContainers"))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    private func setRunning(_ running: Bool, _ item: DockerContainer) {
        if container.session.isDemoMode {
            viewModel.actionMessage = localization.text("native.demoDockerDisabled")
        } else {
            Task { await viewModel.setRunning(running, container: item) }
        }
    }
}

struct VMsView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: VMsViewModel

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: VMsViewModel(graphQL: container.graphQL, demoData: container.demoData, session: container.session))
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            List {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                if viewModel.filteredVMs.isEmpty, !viewModel.isLoading {
                    ContentUnavailableView(localization.text("vms.noVMs"), systemImage: "desktopcomputer")
                }

                if !viewModel.vms.isEmpty, viewModel.searchText.isEmpty {
                    Section {
                        RunningSummary(
                            runningTitle: localization.text("vms.poweredOn"),
                            running: viewModel.vms.filter(\.isRunning).count,
                            stoppedTitle: localization.text("vms.poweredOff"),
                            stopped: viewModel.vms.filter { !$0.isRunning }.count
                        )
                    }
                }

                Section {
                    ForEach(viewModel.filteredVMs) { vm in
                        ServiceRow(
                            name: vm.name,
                            subtitle: nil,
                            detail: nil,
                            systemImage: "desktopcomputer",
                            isRunning: vm.isRunning,
                            stateText: localization.text(vm.isRunning ? "vms.running" : "vms.stopped"),
                            startLabel: localization.text("vms.start"),
                            stopLabel: localization.text("vms.stop")
                        ) { start in
                            setRunning(start, vm)
                        }
                        .swipeActions {
                            Button(localization.text(vm.isRunning ? "vms.stop" : "vms.start"), role: vm.isRunning ? .destructive : nil) {
                                setRunning(!vm.isRunning, vm)
                            }
                            .tint(vm.isRunning ? .red : .green)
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
            .navigationTitle(localization.text("vms.title"))
            .searchable(text: $viewModel.searchText, prompt: localization.text("vms.searchVMs"))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
    }

    private func setRunning(_ running: Bool, _ vm: VirtualMachine) {
        if container.session.isDemoMode {
            viewModel.actionMessage = localization.text("native.demoVMDisabled")
        } else {
            Task { await viewModel.setRunning(running, vm: vm) }
        }
    }
}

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
            List {
                if container.session.isDemoMode {
                    DemoBanner(message: localization.text("dashboard.demoModeSubtext"))
                }

                Section {
                    Picker(localization.text("notifications.title"), selection: $viewModel.selectedType) {
                        Text(localization.text("notifications.unread")).tag(NotificationListType.unread)
                        Text(localization.text("notifications.archived")).tag(NotificationListType.archive)
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: viewModel.selectedType) { _, _ in
                        Task { await viewModel.load() }
                    }

                    Picker(localization.text("native.importance"), selection: $viewModel.importanceFilter) {
                        Text(localization.text("notifications.all")).tag(NotificationImportanceFilter.all)
                        Text(localization.text("notifications.alerts")).tag(NotificationImportanceFilter.alert)
                        Text(localization.text("notifications.warnings")).tag(NotificationImportanceFilter.warning)
                        Text(localization.text("notifications.info")).tag(NotificationImportanceFilter.info)
                    }
                    .onChange(of: viewModel.importanceFilter) { _, _ in
                        Task { await viewModel.load() }
                    }
                }

                if let overview = viewModel.payload?.overview {
                    Section(localization.text("notifications.summary")) {
                        MetricRow(title: localization.text("notifications.unread"), value: "\(overview.unread?.total ?? 0)")
                        MetricRow(title: localization.text("notifications.archived"), value: "\(overview.archive?.total ?? 0)")
                    }
                }

                if viewModel.isLoading, viewModel.payload == nil {
                    LoadingStateView(message: localization.text("loadingMessages.notifications"))
                } else if let notifications = viewModel.payload?.list, !notifications.isEmpty {
                    Section(localization.text("notifications.title")) {
                        ForEach(notifications) { notification in
                            Button {
                                if let link = notification.link, let url = URL(string: link) {
                                    openURL(url)
                                }
                            } label: {
                                HStack(alignment: .top, spacing: 12) {
                                    let style = importanceStyle(notification.importance)
                                    IconTile(systemImage: style.icon, tint: style.tint)
                                        .accessibilityLabel(style.label)
                                    VStack(alignment: .leading, spacing: 4) {
                                        HStack(alignment: .firstTextBaseline) {
                                            Text(notification.title ?? notification.subject ?? localization.text("notifications.title"))
                                                .font(.headline)
                                            Spacer()
                                            Text(notification.formattedTimestamp ?? localization.text("notifications.unknownTime"))
                                                .font(.caption)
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
                                        }
                                    }
                                }
                                .padding(.vertical, 2)
                                .foregroundStyle(.primary)
                            }
                        }
                    }
                } else if !viewModel.isLoading {
                    ContentUnavailableView(localization.text("notifications.noNotifications"), systemImage: "bell")
                }

                if let message = viewModel.errorMessage {
                    ErrorBanner(message: message)
                }
            }
            .navigationTitle(localization.text("notifications.title"))
            .refreshable { await viewModel.load() }
            .task(id: container.preferences.settings.pollingInterval) {
                await runAutoRefresh(preferences: container.preferences) {
                    await viewModel.load()
                }
            }
        }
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

        return rawSubject[range].split(separator: " ").map { word in
            word.prefix(1).uppercased() + word.dropFirst().lowercased()
        }.joined(separator: " ")
    }
}

struct SettingsView: View {
    let container: AppContainer
    @Environment(LocalizationService.self) private var localization
    @State private var viewModel: SettingsViewModel

    init(container: AppContainer) {
        self.container = container
        _viewModel = State(initialValue: SettingsViewModel(preferences: container.preferences, localization: container.localization, session: container.session))
    }

    var body: some View {
        @Bindable var viewModel = viewModel

        NavigationStack {
            List {
                Section(localization.text("settings.serverInformation")) {
                    MetricRow(title: localization.text("settings.activeServer"), value: container.session.activeServerName ?? localization.text("settings.notConnected"))
                    MetricRow(
                        title: localization.text("settings.serverUrl"),
                        value: container.session.isDemoMode ? localization.text("native.demoNoConnection") : (container.session.activeServerURL ?? "-")
                    )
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

                Section(localization.text("settings.dataRefresh")) {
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
                }

                Section(localization.text("settings.actions")) {
                    Button(role: .destructive) {
                        container.session.logout()
                    } label: {
                        Label(localization.text("settings.logout"), systemImage: "rectangle.portrait.and.arrow.right")
                    }
                }
            }
            .navigationTitle(localization.text("settings.title"))
        }
    }
}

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
                            IconTile(systemImage: "server.rack", tint: Self.serverTints[index % Self.serverTints.count], size: 40)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(server.name)
                                    .font(.headline)
                                Text(server.serverURL)
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            if isActive {
                                Image(systemName: "checkmark.circle.fill")
                                    .font(.title3)
                                    .foregroundStyle(.green)
                            }
                        }
                        .foregroundStyle(.primary)
                    }
                    .swipeActions {
                        Button(localization.text("servers.makeActive")) {
                            Task { await viewModel.makeActive(server) }
                        }
                        .tint(.blue)

                        Button(localization.text("servers.remove"), role: .destructive) {
                            viewModel.remove(server)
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
                TextField(localization.text("servers.name"), text: $name)
                TextField(localization.text("servers.serverUrl"), text: $serverURL)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                SecureField(localization.text("servers.apiKey"), text: $apiKey)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()

                Toggle(localization.text("native.allowSelfSignedCertificate"), isOn: $allowsSelfSignedCertificate)

                Text(localization.text("native.sslLoginHint"))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            .navigationTitle(localization.text("servers.addNewServer"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(localization.text("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(localization.text("common.save")) {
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
                    }
                    .disabled(serverURL.isEmpty || apiKey.isEmpty || viewModel.isWorking)
                }
            }
        }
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
        }
        .accessibilityElement(children: .combine)
    }
}

struct ErrorBanner: View {
    var message: String

    var body: some View {
        Label(message, systemImage: "exclamationmark.triangle.fill")
            .font(.callout)
            .foregroundStyle(.red)
            .padding()
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.red.opacity(0.12), in: RoundedRectangle(cornerRadius: 14))
            .accessibilityElement(children: .combine)
    }
}

struct DemoBanner: View {
    var message: String

    var body: some View {
        Label(message, systemImage: "play.circle.fill")
            .font(.callout)
            .foregroundStyle(.blue)
            .padding()
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(.blue.opacity(0.12), in: RoundedRectangle(cornerRadius: 14))
            .accessibilityElement(children: .combine)
    }
}

struct StatusPill: View {
    var text: String
    var isActive: Bool

    var body: some View {
        Text(text)
            .font(.caption.weight(.semibold))
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .foregroundStyle(isActive ? .green : .secondary)
            .background((isActive ? Color.green : Color.secondary).opacity(0.15), in: Capsule())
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
