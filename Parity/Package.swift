// swift-tools-version: 6.2
// SwiftPM wrapper so the app can be built and installed from Linux/WSL with xtool.
// Use scripts/xtool-dev.sh (it stages resources first) rather than `xtool dev` directly.
// Parity.xcodeproj remains the source of truth for App Store builds; both build the
// same sources in ./Parity.
import PackageDescription

let package = Package(
    name: "Parity",
    defaultLocalization: "en",
    platforms: [.iOS(.v17)],
    products: [.library(name: "Parity", targets: ["Parity"])],
    // Apollo is left out here: the app doesn't call it yet (requests go through URLSession),
    // and apollo-ios ships a command plugin that imports `os`, which can't build on Linux.
    targets: [
        .target(
            name: "Parity",
            path: "Parity",
            // Linux has no xcstringstool/actool: scripts/xtool-dev.sh stages a copy where
            // Localizable.xcstrings is converted to Strings/<lang>.lproj. The app icon comes
            // from xtool.yml, and the accent color is the system default.
            exclude: [
                "Info.plist", "Operations.graphql", "PrivacyInfo.xcprivacy",
                "Localizable.xcstrings", "Assets.xcassets",
            ],
            resources: [.process("Strings")],
            // Mirrors the Xcode target's Swift settings.
            swiftSettings: [
                .swiftLanguageMode(.v5),
                .defaultIsolation(MainActor.self),
                .enableUpcomingFeature("MemberImportVisibility"),
                .enableUpcomingFeature("NonisolatedNonsendingByDefault"),
                .enableUpcomingFeature("InferIsolatedConformances"),
                .enableUpcomingFeature("InferSendableFromCaptures"),
                .enableUpcomingFeature("GlobalActorIsolatedTypesUsability"),
                .enableUpcomingFeature("DisableOutwardActorInference"),
            ]
        ),
    ]
)
