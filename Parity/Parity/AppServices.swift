#if canImport(Apollo)
import Apollo // Kept for generated-operation adoption; requests currently use URLSession.
#endif
import Foundation
import Observation
import Security

@Observable
final class AppContainer {
    let storage: SecureStorageService
    let graphQL: GraphQLService
    let demoData: DemoDataService
    let localization: LocalizationService
    let preferences: AppPreferences
    let session: SessionViewModel

    init(
        storage: SecureStorageService,
        graphQL: GraphQLService,
        demoData: DemoDataService,
        localization: LocalizationService,
        preferences: AppPreferences
    ) {
        self.storage = storage
        self.graphQL = graphQL
        self.demoData = demoData
        self.localization = localization
        self.preferences = preferences
        self.session = SessionViewModel(
            storage: storage,
            graphQL: graphQL,
            demoData: demoData,
            localization: localization
        )
    }

    static func live() -> AppContainer {
        let storage = SecureStorageService()
        let localization = LocalizationService(storage: storage)
        let preferences = AppPreferences(storage: storage)
        return AppContainer(
            storage: storage,
            graphQL: GraphQLService(),
            demoData: DemoDataService(),
            localization: localization,
            preferences: preferences
        )
    }

    static func preview() -> AppContainer {
        let storage = SecureStorageService(suiteName: "preview.parity")
        let localization = LocalizationService(storage: storage)
        let preferences = AppPreferences(storage: storage)
        return AppContainer(
            storage: storage,
            graphQL: GraphQLService(),
            demoData: DemoDataService(),
            localization: localization,
            preferences: preferences
        )
    }
}

@Observable
final class AppPreferences {
    private let storage: SecureStorageService
    var settings: AppSettings

    init(storage: SecureStorageService) {
        self.storage = storage
        self.settings = storage.settings()
    }

    func updatePollingInterval(_ interval: TimeInterval) {
        settings.pollingInterval = interval
        storage.saveSettings(settings)
    }

    func updateTheme(_ theme: AppTheme) {
        settings.theme = theme
        storage.saveSettings(settings)
    }

    func updateLocale(_ locale: AppLocale) {
        settings.localeIdentifier = locale.rawValue
        storage.saveSettings(settings)
    }
}

final class SecureStorageService {
    private let defaults: UserDefaults
    private let keychain = KeychainStore()

    private enum DefaultsKey {
        static let servers = "unraid.servers"
        static let activeServerId = "unraid.activeServerId"
        static let settings = "unraid.settings"
        static let demoMode = "unraid.demoMode"
        static let lastDashboard = "unraid.lastDashboard"
    }

    init(suiteName: String? = nil) {
        if let suiteName, let defaults = UserDefaults(suiteName: suiteName) {
            self.defaults = defaults
        } else {
            self.defaults = .standard
        }
    }

    func servers() -> [SavedServer] {
        decode([SavedServer].self, forKey: DefaultsKey.servers) ?? []
    }

    func saveServers(_ servers: [SavedServer]) {
        encode(servers, forKey: DefaultsKey.servers)
    }

    func addServer(_ server: SavedServer, apiKey: String, makeActive: Bool) throws {
        var updated = servers().filter { $0.id != server.id }
        updated.append(server)
        saveServers(updated)
        try keychain.set(apiKey, account: keychainAccount(for: server.id))
        if makeActive {
            setActiveServerId(server.id)
        }
    }

    func removeServer(id: String) throws {
        saveServers(servers().filter { $0.id != id })
        try keychain.delete(account: keychainAccount(for: id))
        if activeServerId() == id {
            setActiveServerId(nil)
        }
    }

    func activeServerId() -> String? {
        defaults.string(forKey: DefaultsKey.activeServerId)
    }

    func setActiveServerId(_ id: String?) {
        if let id {
            defaults.set(id, forKey: DefaultsKey.activeServerId)
        } else {
            defaults.removeObject(forKey: DefaultsKey.activeServerId)
        }
    }

    func activeServer() -> SavedServer? {
        guard let id = activeServerId() else { return nil }
        return servers().first { $0.id == id }
    }

    func credentials(for server: SavedServer) throws -> UnraidCredentials {
        let apiKey = try keychain.string(account: keychainAccount(for: server.id))
        return UnraidCredentials(
            serverURL: server.serverURL,
            apiKey: apiKey,
            allowsSelfSignedCertificate: server.allowsSelfSignedCertificate
        )
    }

    func settings() -> AppSettings {
        decode(AppSettings.self, forKey: DefaultsKey.settings) ?? AppSettings()
    }

    func saveSettings(_ settings: AppSettings) {
        encode(settings, forKey: DefaultsKey.settings)
    }

    func isDemoMode() -> Bool {
        defaults.bool(forKey: DefaultsKey.demoMode)
    }

    func setDemoMode(_ enabled: Bool) {
        defaults.set(enabled, forKey: DefaultsKey.demoMode)
    }

    func saveLastDashboard(_ dashboard: DashboardData?) {
        encode(dashboard, forKey: DefaultsKey.lastDashboard)
    }

    func lastDashboard() -> DashboardData? {
        decode(DashboardData.self, forKey: DefaultsKey.lastDashboard)
    }

    func clearSession() {
        setActiveServerId(nil)
        setDemoMode(false)
    }

    private func keychainAccount(for serverId: String) -> String {
        "unraid.apiKey.\(serverId)"
    }

    private func encode<T: Encodable>(_ value: T, forKey key: String) {
        if let data = try? JSONEncoder().encode(value) {
            defaults.set(data, forKey: key)
        }
    }

    private func decode<T: Decodable>(_ type: T.Type, forKey key: String) -> T? {
        guard let data = defaults.data(forKey: key) else { return nil }
        return try? JSONDecoder().decode(type, from: data)
    }
}

private final class KeychainStore {
    private let service = "com.parity.unraid"

    func set(_ value: String, account: String) throws {
        let data = Data(value.utf8)
        let query = baseQuery(account: account)
        SecItemDelete(query as CFDictionary)

        var attributes = query
        attributes[kSecValueData as String] = data
        attributes[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly

        let status = SecItemAdd(attributes as CFDictionary, nil)
        guard status == errSecSuccess else { throw KeychainError(status: status) }
    }

    func string(account: String) throws -> String {
        var query = baseQuery(account: account)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne

        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        guard status == errSecSuccess, let data = result as? Data, let value = String(data: data, encoding: .utf8) else {
            throw KeychainError(status: status)
        }
        return value
    }

    func delete(account: String) throws {
        let status = SecItemDelete(baseQuery(account: account) as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else { throw KeychainError(status: status) }
    }

    private func baseQuery(account: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
    }
}

private struct KeychainError: LocalizedError {
    var status: OSStatus
    var errorDescription: String? {
        SecCopyErrorMessageString(status, nil) as String? ?? "Keychain error \(status)"
    }
}

final class GraphQLService {
    private var credentials: UnraidCredentials?
    private let session: URLSession

    init(session: URLSession = .shared) {
        self.session = session
    }

    func updateCredentials(_ credentials: UnraidCredentials?) {
        self.credentials = credentials
    }

    func validate(credentials: UnraidCredentials) async throws {
        _ = try await perform(
            query: GraphQLOperations.healthCheck,
            variables: nil,
            credentials: credentials,
            responseType: HealthCheckResponse.self
        )
    }

    func dashboard() async throws -> DashboardData {
        let response = try await perform(
            query: GraphQLOperations.dashboard,
            variables: nil,
            credentials: requiredCredentials(),
            responseType: DashboardResponse.self
        )
        return response.dashboardData
    }

    func dockerContainers() async throws -> [DockerContainer] {
        let response = try await perform(
            query: GraphQLOperations.dockerContainers,
            variables: nil,
            credentials: requiredCredentials(),
            responseType: DockerContainersResponse.self
        )
        return response.docker?.containers ?? []
    }

    func virtualMachines() async throws -> [VirtualMachine] {
        let response = try await perform(
            query: GraphQLOperations.vms,
            variables: nil,
            credentials: requiredCredentials(),
            responseType: VMsResponse.self
        )
        return response.vms.map(\.domain)
    }

    func notifications(
        type: NotificationListType,
        importance: NotificationImportanceFilter
    ) async throws -> NotificationPayload {
        var filter: [String: Any] = [
            "type": type.rawValue,
            "offset": 0,
            "limit": 50
        ]
        if importance != .all {
            filter["importance"] = importance.rawValue
        }
        let variables: [String: Any] = [
            "filter": filter
        ]
        let response = try await perform(
            query: GraphQLOperations.notifications,
            variables: variables,
            credentials: requiredCredentials(),
            responseType: NotificationsResponse.self
        )
        return response.notifications
    }

    func startContainer(id: String) async throws {
        try await runMutation(GraphQLOperations.startContainer, id: id)
    }

    func stopContainer(id: String) async throws {
        try await runMutation(GraphQLOperations.stopContainer, id: id)
    }

    func startVM(id: String) async throws {
        try await runMutation(GraphQLOperations.startVM, id: id)
    }

    func stopVM(id: String) async throws {
        try await runMutation(GraphQLOperations.stopVM, id: id)
    }

    func startArray() async throws {
        try await runMutation(GraphQLOperations.startArray)
    }

    func stopArray() async throws {
        try await runMutation(GraphQLOperations.stopArray)
    }

    private func runMutation(_ query: String, id: String? = nil) async throws {
        let variables = id.map { ["id": $0] }
        let response = try await perform(
            query: query,
            variables: variables,
            credentials: requiredCredentials(),
            responseType: EmptyGraphQLData.self
        )
        _ = response
    }

    private func requiredCredentials() throws -> UnraidCredentials {
        guard let credentials else { throw GraphQLClientError.missingCredentials }
        return credentials
    }

    private func perform<T: Decodable>(
        query: String,
        variables: [String: Any]?,
        credentials: UnraidCredentials,
        responseType: T.Type
    ) async throws -> T {
        guard let url = URL(string: ServerAddress.normalize(credentials.serverURL)), url.host != nil else {
            throw GraphQLClientError.invalidURL
        }

        var payload: [String: Any] = ["query": query]
        if let variables {
            payload["variables"] = variables
        }

        var request = URLRequest(url: url, timeoutInterval: 10)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue(credentials.apiKey, forHTTPHeaderField: "x-api-key")
        request.httpBody = try JSONSerialization.data(withJSONObject: payload)

        let requestSession = credentials.allowsSelfSignedCertificate
            ? URLSession(
                configuration: .ephemeral,
                delegate: SelfSignedCertificateDelegate(host: url.host),
                delegateQueue: nil
            )
            : session

        let (data, response) = try await requestSession.data(for: request)
        if credentials.allowsSelfSignedCertificate {
            requestSession.finishTasksAndInvalidate()
        }
        if let httpResponse = response as? HTTPURLResponse, !(200..<300).contains(httpResponse.statusCode) {
            throw GraphQLClientError.httpStatus(httpResponse.statusCode)
        }

        let graphQLResponse = try JSONDecoder().decode(GraphQLResponse<T>.self, from: data)
        if let firstError = graphQLResponse.errors?.first {
            throw firstError
        }
        guard let data = graphQLResponse.data else {
            throw GraphQLClientError.emptyData
        }
        return data
    }
}

private final class SelfSignedCertificateDelegate: NSObject, URLSessionDelegate {
    private let host: String?

    init(host: String?) {
        self.host = host
    }

    nonisolated func urlSession(
        _ session: URLSession,
        didReceive challenge: URLAuthenticationChallenge,
        completionHandler: @escaping @Sendable (URLSession.AuthChallengeDisposition, URLCredential?) -> Void
    ) {
        guard challenge.protectionSpace.authenticationMethod == NSURLAuthenticationMethodServerTrust,
              challenge.protectionSpace.host == host,
              let trust = challenge.protectionSpace.serverTrust else {
            completionHandler(.performDefaultHandling, nil)
            return
        }

        completionHandler(.useCredential, URLCredential(trust: trust))
    }
}

private struct EmptyGraphQLData: Decodable {}

/// Accepts what people actually type for a server address.
/// "192.168.1.20" -> "http://192.168.1.20/graphql", "tower.myunraid.net" -> "https://tower.myunraid.net/graphql".
/// Full URLs with a scheme and a path are left alone.
enum ServerAddress {
    static func normalize(_ raw: String) -> String {
        var text = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return text }
        if !text.contains("://") {
            let host = text.split(separator: "/").first.map { String($0).lowercased() } ?? ""
            let secure = host.hasSuffix("unraid.net")
            text = (secure ? "https://" : "http://") + text
        }
        guard var components = URLComponents(string: text) else { return text }
        if components.path.isEmpty || components.path == "/" {
            components.path = "/graphql"
        }
        return components.string ?? text
    }
}

enum GraphQLClientError: LocalizedError {
    case missingCredentials
    case invalidURL
    case httpStatus(Int)
    case emptyData

    var errorDescription: String? {
        switch self {
        case .missingCredentials:
            "Missing server credentials."
        case .invalidURL:
            "The server URL is invalid."
        case .httpStatus(let status):
            "Server returned HTTP \(status)."
        case .emptyData:
            "The server returned an empty GraphQL response."
        }
    }
}

/// Sample server shown in demo mode (App Review, screenshots, trying the app without a server).
/// Sizes are in KiB, as the Unraid API reports them.
final class DemoDataService {
    private static let tb8 = 7_814_026_532.0   // 8 TB disk, KiB
    private static let tb12 = 11_718_885_324.0 // 12 TB disk, KiB
    private static let tb18 = 17_578_328_012.0 // 18 TB disk, KiB
    private static let tb2 = 1_953_514_552.0   // 2 TB NVMe, KiB

    private static func disk(_ name: String, _ size: Double, used: Double, temp: Double?, device: String, type: String, fs: String? = "xfs") -> Disk {
        Disk(
            name: name, size: .number(size), status: "DISK_OK", temp: temp, device: device,
            fsType: fs, type: type,
            fsSize: fs == nil ? nil : size, fsFree: fs == nil ? nil : size * (1 - used), fsUsed: fs == nil ? nil : size * used
        )
    }

    var dashboard: DashboardData {
        let dataDisks = [
            Self.disk("disk1", Self.tb12, used: 0.86, temp: 34, device: "sdc", type: "DATA"),
            Self.disk("disk2", Self.tb12, used: 0.79, temp: 35, device: "sdd", type: "DATA"),
            Self.disk("disk3", Self.tb8, used: 0.71, temp: 37, device: "sde", type: "DATA"),
            Self.disk("disk4", Self.tb8, used: 0.64, temp: 46, device: "sdf", type: "DATA"),
            Self.disk("disk5", Self.tb8, used: 0.22, temp: 33, device: "sdg", type: "DATA"),
        ]
        let parity = Self.disk("parity", Self.tb18, used: 0, temp: 36, device: "sdb", type: "PARITY", fs: nil)
        let total = dataDisks.compactMap(\.fsSize).reduce(0, +)
        let used = dataDisks.compactMap(\.fsUsed).reduce(0, +)

        return DashboardData(
            info: SystemInfo(
                time: ISO8601DateFormatter().string(from: Date()),
                os: OSInfo(platform: "linux", distro: "Unraid OS", release: "7.2.0", uptime: .number(23 * 86_400 + 4 * 3_600 + 720), hostname: "tower", kernel: "6.12.24-Unraid"),
                cpu: CPUInfo(manufacturer: "Intel", brand: "Intel Core i5-13500", cores: 14, threads: 20, speed: 2.5, flags: nil),
                baseboard: Baseboard(manufacturer: "ASRock", model: "B760M Pro RS", version: "1.0", memMax: 192, memSlots: 4),
                devices: Devices(network: [NetworkInterface(iface: "eth0", model: "I226-V", vendor: "Intel", mac: "a8:a1:59:00:00:01", virtual: false, speed: "2500 Mb/s", dhcp: false)]),
                versions: Versions(core: CoreVersions(unraid: "7.2.0", api: "4.25.0", kernel: "6.12.24-Unraid"))
            ),
            metrics: Metrics(
                cpu: CPUMetrics(percentTotal: 23, cpus: nil),
                memory: MemoryMetrics(total: .number(68_719_476_736), used: .number(26_113_401_159), free: .number(42_606_075_577), available: .number(42_606_075_577), percentTotal: 38)
            ),
            array: ArrayInfo(
                state: "STARTED",
                capacity: ArrayCapacity(
                    kilobytes: DiskCapacity(total: total, used: used, free: total - used),
                    disks: DiskCapacity(total: Double(dataDisks.count + 1), used: Double(dataDisks.count + 1), free: 0)
                ),
                disks: [parity] + dataDisks,
                caches: [Self.disk("cache", Self.tb2, used: 0.41, temp: 42, device: "nvme0n1", type: "CACHE", fs: "btrfs")],
                boot: Disk(name: "flash", size: .number(31_266_648), status: "DISK_OK", temp: nil, device: "sda", fsType: "vfat", type: "FLASH", fsSize: 31_266_648, fsFree: 30_118_400, fsUsed: 1_148_248)
            ),
            docker: DockerInfo(containers: dockerContainers),
            shares: [
                Share(name: "media", size: nil, used: 26_400_000_000, free: 9_870_000_000, comment: "Movies, TV and music"),
                Share(name: "photos", size: nil, used: 2_150_000_000, free: 9_870_000_000, comment: "Immich library"),
                Share(name: "backups", size: nil, used: 1_320_000_000, free: 9_870_000_000, comment: "Duplicati and Time Machine"),
                Share(name: "appdata", size: nil, used: 412_000_000, free: 1_152_000_000, comment: "Container data"),
                Share(name: "domains", size: nil, used: 268_000_000, free: 1_152_000_000, comment: "VM disks"),
                Share(name: "isos", size: nil, used: 54_000_000, free: 9_870_000_000, comment: "Install images"),
            ],
            vars: Vars(name: "Tower", version: "7.2.0"),
            registration: Registration(type: "Pro", state: "VALID")
        )
    }

    var dockerContainers: [DockerContainer] {
        let created = FlexibleString.number(Date().timeIntervalSince1970 - 40 * 86_400)
        func container(_ name: String, _ image: String, running: Bool, _ status: String) -> DockerContainer {
            DockerContainer(id: "demo-\(name)", names: ["/\(name)"], image: image, state: running ? "RUNNING" : "EXITED", status: status, autoStart: running, ports: nil, created: created)
        }
        return [
            container("plex", "plexinc/pms-docker:latest", running: true, "Up 12 days"),
            container("immich", "ghcr.io/immich-app/immich-server:release", running: true, "Up 12 days"),
            container("nextcloud", "lscr.io/linuxserver/nextcloud:latest", running: true, "Up 12 days"),
            container("home-assistant", "ghcr.io/home-assistant/home-assistant:stable", running: true, "Up 3 days"),
            container("sonarr", "lscr.io/linuxserver/sonarr:latest", running: true, "Up 3 days"),
            container("tautulli", "lscr.io/linuxserver/tautulli:latest", running: false, "Exited (0) 2 hours ago"),
            container("radarr", "lscr.io/linuxserver/radarr:latest", running: true, "Up 3 days"),
            container("adguard-home", "adguard/adguardhome:latest", running: true, "Up 12 days"),
            container("nginx-proxy-manager", "jc21/nginx-proxy-manager:latest", running: true, "Up 12 days"),
            container("duplicati", "lscr.io/linuxserver/duplicati:latest", running: false, "Exited (0) 6 hours ago"),
        ]
    }

    var virtualMachines: [VirtualMachine] {
        [
            VirtualMachine(id: "5f3c9a1e-0b2d-4c8e-9a71-2d6e1f0c3b11", name: "Home Assistant OS", state: "RUNNING"),
            VirtualMachine(id: "8a2d4e6f-1c3b-4d5e-8f70-9a1b2c3d4e52", name: "Ubuntu Server 24.04", state: "RUNNING"),
            VirtualMachine(id: "c1e2d3f4-5a6b-4c7d-8e9f-0a1b2c3d4e63", name: "Windows 11", state: "SHUTOFF"),
            VirtualMachine(id: "d4c3b2a1-6f5e-4d7c-9b8a-1f2e3d4c5b74", name: "pfSense Lab", state: "SHUTOFF"),
        ]
    }

    var notifications: NotificationPayload {
        func note(_ id: String, _ title: String, _ subject: String, _ description: String, _ importance: String, _ type: String, _ time: String) -> UnraidNotification {
            UnraidNotification(id: id, title: title, subject: subject, description: description, importance: importance, type: type, link: nil, timestamp: nil, formattedTimestamp: time)
        }
        return NotificationPayload(
            overview: NotificationOverview(
                unread: NotificationCounts(info: 2, warning: 1, alert: 1, total: 4),
                archive: NotificationCounts(info: 12, warning: 2, alert: 1, total: 15)
            ),
            list: [
                note("demo-note-1", "Disk 4 temperature", "Warning [TOWER] - disk 4 is running warm", "WDC WD80EFZZ (sdf) reached 46 °C. Check airflow around the drive cage.", "WARNING", "UNREAD", "12 min ago"),
                note("demo-note-2", "Parity check finished", "Notice [TOWER] - parity check finished (0 errors)", "Duration: 14 hr 22 min. Average speed: 231.4 MB/s.", "INFO", "UNREAD", "2 hr ago"),
                note("demo-note-3", "Docker updates", "Notice [TOWER] - docker updates available", "Updates are available for immich and nextcloud.", "INFO", "UNREAD", "Today, 09:12"),
                note("demo-note-4", "UPS on battery", "Alert [TOWER] - running on battery power", "Power was restored after 38 seconds. Battery at 97%.", "ALERT", "UNREAD", "Yesterday"),
                note("demo-note-5", "Array health report", "Notice [TOWER] - array health report [PASS]", "Array has 6 disks, all with no errors.", "INFO", "ARCHIVE", "Mon"),
                note("demo-note-6", "Disk 2 SMART", "Alert [TOWER] - disk2 reallocated sectors [OK]", "Reallocated sector count returned to normal.", "ALERT", "ARCHIVE", "Last week"),
            ]
        )
    }
}

@Observable
final class LocalizationService {
    private let storage: SecureStorageService
    private(set) var locale: AppLocale

    init(storage: SecureStorageService) {
        self.storage = storage
        let saved = storage.settings().localeIdentifier
        self.locale = saved.flatMap(AppLocale.init(rawValue:)) ?? Self.bestDeviceLocale()
    }

    var availableLocales: [AppLocale] {
        AppLocale.allCases
    }

    func setLocale(_ locale: AppLocale) {
        self.locale = locale
        var settings = storage.settings()
        settings.localeIdentifier = locale.rawValue
        storage.saveSettings(settings)
    }

    func text(_ key: String) -> String {
        String(localized: String.LocalizationValue(key), bundle: .parityStrings, locale: Locale(identifier: locale.rawValue))
    }

    private static func bestDeviceLocale() -> AppLocale {
        let preferred = Locale.preferredLanguages
        for identifier in preferred {
            if let exact = AppLocale(rawValue: identifier) {
                return exact
            }
            let language = Locale(identifier: identifier).language.languageCode?.identifier
            if language == "zh" {
                return .zhHans
            }
            if let language, let match = AppLocale(rawValue: language) {
                return match
            }
        }
        return .en
    }
}

extension Bundle {
    /// Bundle holding Localizable.xcstrings: the app bundle in Xcode builds,
    /// the SwiftPM resource bundle in xtool (SwiftPM) builds.
    static var parityStrings: Bundle {
        #if SWIFT_PACKAGE
        return .module
        #else
        return .main
        #endif
    }
}
