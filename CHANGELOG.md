# Changelog

All notable changes to **AutoTypeX1** are documented in this file.

## [1.2.0] - 2026-12-30

### Added
- **App Icon & Branding:** Integrated the Bluetooth + Keyboard adaptive launcher icon (`mipmap-anydpi-v26`), Android 13+ monochrome themed icon, monochrome notification small icon, and Home screen logo badge.
- **Karaoke-Style Live Script Following:** Synchronized active-word highlighting and smooth line-centered auto-scrolling in `TypingSessionScreen`, driven directly by `TypingState.committed`.
- **Dedicated About & Privacy Policy Screens:** Moved About and Privacy Policy out of inline Settings cards into their own Navigation 3 screens, and added **US QWERTY** keyboard layout details in About.
- **Release Packaging:** Configured ABI splits for `arm64-v8a`, `armeabi-v7a`, and `universal` release APKs with keystore signing support.

### Changed
- **Light Theme Refresh:** Updated Light Mode palette (`#F4F6FA` background, `#2A62FE` primary, `#FFFFFF` cards with `#E8EAF0` borders, and `#FFF4D8` / `#B77900` amber disconnected indicators) while preserving Dark Mode.
- **Responsive UI:** Improved compact-height and landscape scrolling across `HomeScreen`, `AddDeviceScreen`, `ScriptsScreen`, `AddEditScriptScreen`, `TypingSessionScreen`, `SettingsScreen`, and `PermissionsScreen`.
- **Scripts Edit Save Button:** Styled the Save action as a primary Material 3 pill button matching the rest of the app.

### Fixed
- **Keyboard Overlap on Scripts Edit:** Added `windowSoftInputMode="adjustResize"` and removed duplicate `imePadding()` in `AddEditScriptScreen` so the editor and Save button remain unobstructed when the keyboard opens.

## [1.1.0] - 2026-12-29

### Added
- **Human-Like Typing Engine:** Integrated `HumanTypingEngine` and `TypingPlanner` with WPM range, jitter, burst variation, typo/correction simulation, word boundary delays, punctuation multipliers, thinking pauses, and presets.
- **Typing Settings UI:** Added preset chips and range/value sliders with persistence and reset to defaults.
- **Navigation Transitions & Splash:** Added horizontal slide transitions and theme-matched Android 12+ splash backgrounds.

## [1.0.0] - 2026-12-27

### Added
- Initial release with Bluetooth HID keyboard registration (`BluetoothProfile.HID_DEVICE`), device scanning/pairing/reconnection, Room script storage, foreground service with notification actions, US QWERTY keymap, and Light/Dark/System themes.
