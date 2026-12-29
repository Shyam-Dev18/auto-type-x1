# AutoTypeX1

Turn your Android phone into a wireless **Bluetooth HID Keyboard** with human-like typing, saved scripts, and live karaoke-style script following.

**Version:** `v1.2.0` · **Min Android:** 9.0 (API 28) · **Keyboard Layout:** US QWERTY · **Offline & Private** (zero internet permission)

---

## Features

- **Bluetooth HID Keyboard Emulation**: Registers your phone as a standard 63-byte USB/Bluetooth HID keyboard (`BluetoothProfile.HID_DEVICE`) — no companion software needed on the target laptop, desktop, or phone.
- **Human-Like Typing Engine**:
  - Configurable WPM range (5–500 WPM), timing jitter, burst variation, word boundary delays, punctuation multipliers, thinking pauses, typo simulation & backspace correction pauses.
  - Presets (**Slow**, **Normal**, **Fast**, **Speed Demon**) plus **Custom** detection and **Reset to defaults**.
  - Respects the host computer's **Caps Lock** LED state.
  - Mutex-guarded HID report sender with automatic key release on pause, stop, disconnect, or interruption.
- **Karaoke-Style Live Script Following**:
  - Highlights the active word in real time directly from the typing engine's committed character position.
  - Smoothly scrolls to keep the current line centered while distinguishing completed text from upcoming text.
- **Script Manager (Room)**:
  - Create, edit, and select scripts stored locally in Room.
  - Draft auto-save, unsaved-changes confirmation, 100,000-character editor support, and live detection of unsupported non-US-QWERTY characters.
- **Reliable Connection Management**:
  - Scan, pair, connect, reconnect from Home, or make phone discoverable for host-initiated pairing.
  - Foreground service with live notification controls (**Pause**, **Resume**, **Stop**, **Disconnect**) and elapsed active typing timer.
- **Themes & Privacy**:
  - **Light**, **Dark** (AMOLED black), and **System** themes with Android 12+ themed splash screen and adaptive/monochrome launcher icon.
  - Zero `INTERNET` permission — all scripts, saved devices, and settings stay on your device.

---

## Screenshots

| Home | Add Device | Typing Session (Karaoke) | Settings |
| :---: | :---: | :---: | :---: |
| ![Home](docs/screenshots/home.png) | ![Add Device](docs/screenshots/add_device.png) | ![Typing Session](docs/screenshots/typing_session.png) | ![Settings](docs/screenshots/settings.png) |

---

## Keyboard Layout & HID Specification

- **Layout:** US QWERTY (printable ASCII, `\n` → Enter, `\t` → Tab, `\r` ignored; unsupported characters are flagged in the editor and skipped safely during typing).
- **Report Descriptor:** 63-byte standard boot/report keyboard descriptor (no Report ID).
- **Input Report:** 8 bytes (`[modifiers, reserved, key1..key6]`).
- **Output Report:** 1 byte LED state (`0x01` Num Lock, `0x02` Caps Lock).

---

## Project Structure

- `:core` — Pure Kotlin module (no Android dependencies): US QWERTY keymap, HID descriptor, keyboard geometry, `HumanTypingEngine`, `TypingPlanner`, `TypingSettings`, input validation, and unit tests.
- `:app` — Jetpack Compose + Material 3 UI, Navigation 3, Room database, `HidConnectionManager`, `HidConnectionService`, and ViewModels with manual DI (`AppContainer`).

---

## Building & Signed Releases

### Debug Build & Unit Tests

```bash
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
```

### Signed Release APKs (`arm64-v8a`, `armeabi-v7a`, `universal`)

Release builds are configured with ABI splits producing **only** `arm64-v8a`, `armeabi-v7a`, and `universal` APKs (minified + resource-shrunk).

See [docs/RELEASE.md](docs/RELEASE.md) for full instructions on creating your `.jks` keystore, building signed APKs, generating SHA-256 checksums, and publishing the `v1.2.0` GitHub Release.

---

## Privacy & Licence

- **Privacy:** AutoTypeX1 has no `INTERNET` permission and collects or transmits no analytics or telemetry. See the in-app **Privacy Policy** screen for details.
- **Licence:** Apache License 2.0. See [LICENSE](LICENSE).
