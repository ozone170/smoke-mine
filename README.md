# SmokeMine Scout (`v5.1`)

[![Build Debug APK](https://github.com/ozone170/smoke-mine/actions/workflows/build-apk.yml/badge.svg)](https://github.com/ozone170/smoke-mine/actions/workflows/build-apk.yml)

Native Android (**Kotlin + Jetpack Compose + Material 3**) control, dual telemetry, and Room Sentry companion app for the Arduino UNO dual-ended **Tunnel / Mine Gas Scout & Room Sentry Robot** (`Tunnel_Gas_Scout_Dual_v5_1.ino`) over **Bluetooth Classic (HC-05 SPP, 9600 baud)**.

---

## Download `app-debug.apk` (GitHub Actions)

1. Open the **[Actions tab](https://github.com/ozone170/smoke-mine/actions/workflows/build-apk.yml)** in this repository.
2. Select the latest green **Build Debug APK** workflow run.
3. Scroll to **Artifacts** and tap **`SmokeMine-Scout-debug-apk`** (`archive: false` uploads `app-debug.apk` directly with no zip extraction required on Android!).
4. Install `app-debug.apk` on any Android 6.0+ (API 23–36) phone.

---

## App Overview (5 Tabs + Offline Demo Mode)

- **Drive:** 3-way mode switcher (`AUTO (A)` / `MANUAL (M)` / `SENTRY (H)`), mirrored Front/Back mini-HUD (`DF`/`DR` + `GF`/`GR`), hold-to-move D-pad (always sends `S` on release/cancel), Collision Guard toggle (`W`/`X`), speed preset chips, 350 ms debounced servo peek (`Q`/`C`/`E`), horn (`Z`), and mute (`U`/`Y`).
- **Sensors:** Dual `0–400 cm` ultrasonic radar cone (`Canvas`), rolling 60-sample dual `MQ-135` trend graph (`GF` cyan + `GR` indigo with dashed `Warn` / `Haz` thresholds), peak summary, and expansion card for future `NEO-6M` GPS on Pin `A3`.
- **Sentry:** Room Sentry arm/disarm (`H`/`M`), interactive 6-sector room perimeter map (`30° / 90° / 150°` Front & Rear) flashing red on intruder detection, quick response bar, and alert history feed.
- **Tune:** Paired Bluetooth device selector + auto-reconnect (up to 3 retries), Drive/Turn speed sliders (`V`/`G`), Wheel Calibration (`Swap L/R`, `Invert F/B`), Stop Distance (`P15–400`), Gas Threshold sync (`T<w>,<h>`), baseline recalibration (`K`), and phone alarm/vibration settings.
- **Logs:** Filterable (`ALL`/`ALERTS`/`RX`/`TX`) 300-line monospace terminal, raw command sender, CSV export/share, and collapsible `v5.1` wiring reference.
- **Demo Mode:** Tap **Try Demo Simulation** on the Connect sheet to test all 5 screens offline without hardware connected.

---

## HC-05 Bluetooth Pairing Guide

1. Power on the Arduino UNO scout robot (`HC-05` LED blinks rapidly when unpaired).
2. Open **Android Settings → Bluetooth → Pair new device**.
3. Select **`HC-05`** (or `HC-06`) and enter PIN **`1234`** (or **`0000`**).
4. Open **SmokeMine Scout**, allow **Nearby Devices** permission (or Location on Android 11 and below), and tap **`HC-05`** in the Connect sheet.
   - **SPP UUID:** `00001101-0000-1000-8000-00805F9B34FB`
   - **Serial Baud Rate:** `9600`

---

## Robot Hardware Pin Map (`v5.1` — No Temperature Sensors)

| Subsystem | Component | Arduino UNO Pins |
| :--- | :--- | :--- |
| **Core** | L298N 4WD Motor Driver | `ENA=D5`, `IN1=D2`, `IN2=D3`, `IN3=D4`, `IN4=D7`, `ENB=D6` |
| **Core** | `TMB12A12` Active Buzzer | `D8` |
| **Core** | 16×2 I2C LCD | `A4` (SDA), `A5` (SCL) |
| **Core** | `HC-05` Bluetooth SPP (9600 baud) | `D0` (RX), `D1` (TX) |
| **Front Side** | `MQ-135` Gas Sensor | `A0` |
| **Front Side** | `HC-SR04` Ultrasonic | `D10` (Trig), `D11` (Echo) |
| **Front Side** | `SG90` Servo | `D9` |
| **Back Side** | `MQ-135` Gas Sensor | `A1` |
| **Back Side** | `HC-SR04` Ultrasonic | `D13` (Trig), `D12` (Echo) |
| **Back Side** | `SG90` Servo (independent) | `A2` |
| **Expansion Slot** | Reserved (`NEO-6M` GPS) | `A3` (free) |

> **Power Safety Reminder:** Keep the `L298N +5V Row 1` servo/sensor supply separated from the `Arduino 5V` red `+` rail while keeping a **Common GND** tied across battery, L298N, Arduino UNO, and breadboard rails.

---

## Serial Command Protocol (`v5.1`, 9600 Baud)

### App → Arduino Commands

| Action | Exact Payload | Notes |
| :--- | :--- | :--- |
| Auto Scout Mode | `A` | Autonomous dual-ended gas & obstacle patrol |
| Manual Mode | `M` | Stops motors and enters manual control |
| Room Sentry Mode | `H` | Calibrates 6 sectors (`SMAP`) and arms intruder guard |
| Drive Forward / Back / Left / Right / Stop | `F` / `B` / `L` / `R` / `S` | Hold-to-move; release/cancel always sends `S` |
| Servo Peek Left / Center / Right | `Q` / `C` / `E` | Pans ultrasonic (`150°` / `90°` / `30°`), 350 ms debounced |
| Horn Test (250 ms) | `Z` | Short beep on `D8` buzzer |
| Mute / Unmute Robot Buzzer | `U` / `Y` | Mutes/re-enables hardware buzzer (`D8`) |
| Manual Collision Guard ON / OFF | `W` / `X` | Hardware obstacle stop guard in Manual mode |
| Recalibrate Clean-Air Baseline | `K` | Re-samples Front (`BF`) & Rear (`BR`) baselines |
| Drive Speed PWM (`100–255`) | `V<val>\n` | Example: `V200\n` |
| Turn Speed PWM (`120–255`) | `G<val>\n` | Example: `G190\n` |
| Stop / Avoid Distance (`15–400 cm`) | `P<val>\n` | Example: `P35\n` |
| Gas Thresholds (`w>=20, h>w+15, h<=600`) | `T<warn>,<haz>\n` | Example: `T70,140\n` |

### Arduino → App Messages

- **Primary Telemetry:** `[AUTO|SNTY|MAN] <SAFE|WARN|HAZF|HAZR|HAZB|INTR> | GF:<int> (<±int>) | GR:<int> (<±int>) | BF:<int> | BR:<int> | DF:<int>cm | DR:<int>cm | SPD:<int> | ACT:<str>` *(plus optional trailing `| GPS:<lat>,<lon> | SATS:<int>`)*
- **Warm-Up Countdown:** `WARMUP <sec>s | GF:<raw> GR:<raw>`
- **Ready / Baseline:** `READY | BF:<int> BR:<int>`
- **Mode Sync:** `MODE: AUTO SCOUT` · `MODE: MANUAL` · `MODE: SENTRY`
- **Alerts:** `ALERT: HAZ! FRONT+REAR GAS`, `ALERT: HAZ! FRONT GAS`, `ALERT: HAZ! REAR GAS`, `ALERT: WARN GAS`, `ALERT: AIR SAFE`, `ALERT: FRONT BLOCKED`, `ALERT: REAR BLOCKED`, `ALERT: SENTRY FRONT <ang>deg <dist>cm`, `ALERT: SENTRY REAR <ang>deg <dist>cm`
- **Acknowledgements:** `ACK: ...`
