# Developer Task: SmokeMine Scout — Native Android Control, Telemetry & Room Sentry App

Build a complete, polished native Android application (**SmokeMine Scout**) that connects via **Bluetooth Classic (HC-05 SPP, 9600 baud)** to an Arduino UNO dual-ended **Tunnel / Mine Gas Scout & Room Sentry Robot** running `Tunnel_Gas_Scout_Dual_v5_1.ino`.

Push the full project to **`https://github.com/ozone170/smoke-mine.git`** (branch `main`) and configure **GitHub Actions** to compile and upload a direct, unzipped **`app-debug.apk`**.

---

## 1. Repository, Target Hardware & Build Configuration

- **GitHub Repository:** `https://github.com/ozone170/smoke-mine.git` (`main` branch)
- **App Name:** `SmokeMine Scout`
- **Package ID:** `com.ozone170.smokemine`
- **Robot Hardware (v5.1 — exact match, NO temperature sensors):**
  - Core: Arduino UNO, L298N 4WD (`ENA=D5, IN1=D2, IN2=D3, IN3=D4, IN4=D7, ENB=D6`), `TMB12A12` active buzzer (`D8`), 16×2 I2C LCD (`A4/A5`), `HC-05` Bluetooth (`D0/D1`, 9600 baud).
  - Front Side: `MQ-135` (`A0`), `HC-SR04` (`D10 Trig / D11 Echo`), `SG90` Servo (`D9`).
  - Back Side: `MQ-135` (`A1`), `HC-SR04` (`D13 Trig / D12 Echo`), `SG90` Servo (`A2`, independent).
  - Expansion Slot: `A3` free (reserved for future `NEO-6M` GPS — show clean "Module Not Connected" card, never fake values).
- **Android Stack:**
  - **Kotlin + Jetpack Compose + Material 3** (single-activity architecture with `NavigationBar` and `StateFlow` MVVM; offline-only, zero backend/API keys).
  - `compileSdk = 36`, `targetSdk = 36` (Android 16), `minSdk = 23`, JDK 17.
  - Handle **API 36 enforced edge-to-edge display** cleanly via `enableEdgeToEdge()` and proper `Scaffold` / `WindowInsets` padding so buttons never sit under system bars.
  - **AGP 9.5.x + Gradle 9.6.0:** AGP 9.x enables **built-in Kotlin** by default (`org.jetbrains.kotlin.android` is incompatible with the new DSL — configure Kotlin using AGP 9 built-in Kotlin and the Compose Compiler Gradle plugin; verify versions resolve cleanly in CI).
  - Include valid Gradle Wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`).
- **GitHub Actions CI/CD (`.github/workflows/build-apk.yml`):**
  - Permissions: `contents: read`
  - Triggers: `push` to `main` and `workflow_dispatch`
  - Runner: `ubuntu-latest`
  - Steps:
    1. `actions/checkout@v7`
    2. `actions/setup-java@v6` (`distribution: 'temurin'`, `java-version: '17'`, `cache: 'gradle'`)
    3. `android-actions/setup-android@v4`
    4. `chmod +x gradlew`
    5. `./gradlew assembleDebug --no-daemon`
    6. `actions/upload-artifact@v7` with:
       - `path: app/build/outputs/apk/debug/app-debug.apk`
       - `archive: false` (uploads the APK directly without zipping — mobile-friendly!)
       - `if-no-files-found: error`
- **README.md:** Include repo overview, GitHub Actions APK download instructions, HC-05 pairing guide (`9600` baud, PIN `1234`/`0000`), exact `v5.1` pin map, and full command protocol table.

---

## 2. Visual Design System ("Industrial Mine Control" Dark Theme)

| Token | Hex | Usage |
| :--- | :--- | :--- |
| `BgCanvas` | `#0B0F14` | Root screen background |
| `SurfaceCard` | `#131A23` | Standard cards, bottom nav bar |
| `SurfaceElevated` | `#1B2430` | Active tiles, modal sheets, D-pad base |
| `BorderSubtle` | `#263242` | 1 dp hairline card dividers |
| `TextPrimary` | `#F1F5F9` | Headlines, telemetry numerals |
| `TextSecondary` | `#94A3B8` | Labels, units, timestamps |
| `AccentCyan` | `#06B6D4` | Connected state, Front sensor series, AUTO mode |
| `AccentIndigo` | `#818CF8` | Rear sensor series, servo radar sweeps |
| `SafeGreen` | `#22C55E` | `SAFE` air, clear distance (`> 90 cm`) |
| `WarnAmber` | `#F59E0B` | `WARN` gas, caution zone (`stopCm–90 cm`), blocked alert |
| `HazardRed` | `#EF4444` | `HAZ!`, `E-STOP`, critical proximity (`<= stopCm`) |
| `SentryViolet` | `#A855F7` | `ROOM SENTRY` armed mode & intruder alert accents |

- **Typography:** Clean sans-serif for headers/labels + **tabular monospace (`FontFeatureSettings = "tnum"`)** for all live changing numbers (`GF`, `GR`, `DF`, `DR`, `SPD`, timestamps).
- **Touch Targets:** Minimum `48 dp` on utility buttons; **`76–88 dp`** on Drive D-pad buttons.
- **Motion & Feedback:** Pulsing alpha on `HAZ!` / `INTR` banners; smooth animated proximity bars and radar sweeps; tactile `HapticFeedback` on button down, collision blocks, and alerts.
- **Keep Screen Awake:** Set `FLAG_KEEP_SCREEN_ON` automatically while connected (or in Demo Mode).

---

## 3. App Architecture & Navigation (5 Complete Pages + Onboarding Sheet)

1. **Drive** (Home Cockpit — default launch tab)
2. **Sensors** (Live Dual Radar + MQ-135 Charts + Future GPS Slot)
3. **Sentry** (Room Sentry 6-Sector Map + Intruder Log)
4. **Tune** (Speed, Distance, Thresholds, Bluetooth & Calibration)
5. **Logs** (TX/RX Serial Console, Raw Input, CSV Export & Wiring Ref)

### First-Launch Onboarding / Connect Bottom Sheet
- 3-step visual guide + Paired Devices list highlighting `HC-05`/`HC-06` + **"Try Demo Simulation"** button.

---

## 4. Exact Bluetooth Classic & Serial Protocol (`v5.1`)

- **SPP UUID:** `00001101-0000-1000-8000-00805F9B34FB`
- **App → Arduino Commands:** `A`, `M`, `H`, `F`, `B`, `L`, `R`, `S`, `Q`, `C`, `E`, `Z`, `U`, `Y`, `W`, `X`, `K`, `V<100-255>\n`, `G<120-255>\n`, `P<15-400>\n`, `T<warn>,<haz>\n`.
- **Arduino → App Incoming Messages:**
  - `[AUTO|SNTY|MAN] <SAFE|WARN|HAZF|HAZR|HAZB|INTR> | GF:<int> (<±int>) | GR:<int> (<±int>) | BF:<int> | BR:<int> | DF:<int>cm | DR:<int>cm | SPD:<int> | ACT:<str>` (+ optional `| GPS:<lat>,<lon> | SATS:<int>`)
  - `WARMUP <sec>s | GF:<raw> GR:<raw>`
  - `READY | BF:<int> BR:<int>`
  - `MODE: AUTO SCOUT` · `MODE: MANUAL` · `MODE: SENTRY`
  - `ALERT: HAZ! FRONT+REAR GAS` · `ALERT: HAZ! FRONT GAS` · `ALERT: HAZ! REAR GAS` · `ALERT: WARN GAS` · `ALERT: AIR SAFE` · `ALERT: FRONT BLOCKED` · `ALERT: REAR BLOCKED` · `ALERT: SENTRY FRONT <ang>deg <dist>cm` · `ALERT: SENTRY REAR <ang>deg <dist>cm`
  - `ACK: ...`

---

## 5. Implementation Status Tracker

- [x] Gradle 9.6.0 + AGP 9.5.x + built-in Kotlin + Compose Compiler (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 23`, JDK 17)
- [x] Gradle Wrapper files (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`)
- [x] `AndroidManifest.xml` permissions (`BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION` maxSdkVersion=30; `BLUETOOTH_SCAN` neverForLocation; `BLUETOOTH_CONNECT`; `VIBRATE`; `hardware.bluetooth` required=false)
- [x] Data layer: `Models.kt`, `TelemetryParser.kt`, `BluetoothController.kt`, `PreferencesRepository.kt`, `DemoSimulator.kt`
- [x] Theme & ViewModel: `Theme.kt`, `MainViewModel.kt`, `MainActivity.kt` (`enableEdgeToEdge()`)
- [x] Components & 5 Screens: `DriveScreen.kt`, `SensorsScreen.kt`, `SentryScreen.kt`, `TuneScreen.kt`, `LogsScreen.kt`, plus shared HUD/Canvas/Sheet components
- [x] JUnit unit tests for `TelemetryParser.kt` (and CSV/protocol checks)
- [x] `.github/workflows/build-apk.yml` (checkout@v7, setup-java@v6, setup-android@v4, upload-artifact@v7 `archive: false`)
- [x] `README.md` with v5.1 pin map, protocol table, HC-05 pairing guide, and APK download guide
- [ ] Push to `https://github.com/ozone170/smoke-mine.git` (`main`) & verify green CI build uploading `app-debug.apk`
