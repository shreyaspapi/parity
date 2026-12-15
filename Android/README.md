# Parity for Android

Native Android client for Unraid servers, written in Kotlin with Jetpack Compose and Material 3. It is a port of the SwiftUI app in `../Parity` and replaces the old Expo app in `../old-expo`.

- Package `com.spapinwar.parity`, version 1.1.0 (4), minSdk 26, target/compile SDK 36
- No analytics and no data collection. API keys are encrypted with an AES-GCM key held in the Android Keystore. Settings are kept in DataStore, and backups are disabled.

## Build

You need JDK 17 and the Android SDK (platform 36). Point `local.properties` at the SDK (`sdk.dir=...`), or let Android Studio create it.

```sh
cd Android
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:lintDebug            # fails on errors
./gradlew :app:testDebugUnitTest
./gradlew :app:bundleRelease        # AAB; signed only if signing is configured
```

## Run

```sh
./gradlew :app:installDebug
adb shell am start -n com.spapinwar.parity/.MainActivity
```

To reach a server on the host machine from the emulator, use `http://10.0.2.2:<port>/graphql`. Cleartext HTTP is allowed because Unraid servers on a LAN often have no TLS. Self-signed certificates are accepted only when the per-server toggle is on, and only for that server's host.

Debug builds accept launch extras that open demo mode on a given screen. This is useful for screenshots:

```sh
adb shell am start -S -n com.spapinwar.parity/.MainActivity \
  --ez parity.demo true --es parity.tab docker     # dashboard|docker|vms|alerts|search
  # optional: --es parity.route array|settings|servers   --es parity.search plex
```

## Release signing

`app/build.gradle.kts` reads the signing values from environment variables first, then from an untracked `Android/keystore.properties`:

| Env var | keystore.properties |
| --- | --- |
| `ANDROID_KEYSTORE_PATH` | `storeFile` |
| `ANDROID_KEYSTORE_PASSWORD` | `storePassword` |
| `ANDROID_KEY_ALIAS` | `keyAlias` |
| `ANDROID_KEY_PASSWORD` | `keyPassword` |

Keystores and `keystore.properties` are git-ignored. CI (`.github/workflows/android.yml`) builds, lints and tests on every push or PR that touches `Android/**`. A manual run also builds the release AAB, using the `ANDROID_KEYSTORE_B64` secret along with the password and alias secrets.

## Strings

`res/values*/strings.xml` are generated from the iOS string catalog (`Parity/Parity/Localizable.xcstrings`), plus the Android-only keys in `scripts/android_strings.json`. Only keys used in the code are emitted, unless you pass `--all`. Run this from the repo root after changing either source or adding a `R.string.*` reference:

```sh
python Android/scripts/generate_strings.py
```

## Structure

```text
app/src/main/java/com/spapinwar/parity/
  AppContainer.kt        Application, manual DI, settings holder
  MainActivity.kt        Edge-to-edge, per-app locale, root session switch
  data/                  Models (lenient decoding), GraphQL client (OkHttp), operations,
                         errors, server URL normalization, DataStore + Keystore storage, demo data
  ui/Format.kt           Size/temperature/uptime formatting, health levels
  ui/state/              Screen state holders (session, dashboard, docker, VMs, alerts, servers)
  ui/components/         Shared cards, hero, tiles, rows, form fields, error mapping
  ui/screens/            Welcome, Main (bottom nav), Dashboard + Array detail, Docker, VMs,
                         Alerts, Search, Settings, Servers, Add server
  ui/theme/              Dark/light palettes mirroring the iOS design, brand orange
app/src/test/            Decoding, URL normalization and formatting tests
scripts/                 strings.xml generator
docs/screenshots/        Emulator screenshots (Pixel 9, API 36)
```
