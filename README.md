# OLED Keyboard Lamp

An Android app (targetSdk 37, minSdk 36) for Samsung One UI devices that turns the physical keyboard toolbar/suggestion strip into a localized **Super HDR** OLED keyboard lamp—illuminating physical keyboard keys in the dark without increasing the brightness of the rest of the screen.

## Features
- **Physical Keyboard + Typing Trigger Only:** Uses an `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`) to activate only when a hardware keyboard is connected, a typing field is focused, and the One UI physical keyboard toolbar (`TYPE_INPUT_METHOD`) is visible.
- **True Localized Super HDR:** Renders an alpha-compensated Ultra HDR `Gainmap` (`COLOR_MODE_HDR` + `desiredHdrHeadroom`) inside a full-screen transparent HDR layer so Samsung's `HighBrightnessModeController` (`minimumHdrPercentOfScreen ≥ 50%`) unlocks full Super HDR hardware headroom while keeping the rest of the display dim and touch-passthrough.
- **Readable Toolbar Modes:** Choose between **Translucent**, **Clear Center** (bright HDR top/bottom rails with a clear center band for `<` and `F1`–`F4`), and **Solid**, plus an **Overlay Opacity** slider and **Warm White / Pure White** toggle.
- **Auto-Dimming:**
  - **Display Brightness Auto-Dim:** Peaks at `0%` screen brightness and smoothly fades to `0%` (off) above a configurable cutoff (default `30%`).
  - **Ambient Light Auto-Dim:** Optional `Sensor.TYPE_LIGHT` curve that peaks at `0 lux` and smoothly fades to `0%` in well-lit rooms.
- **Quick Settings Tile & Test Bar:** Toggle the lamp from Quick Settings or preview alignment live without typing.
- **In-App GitHub Updater:** Automatically checks GitHub Releases for `Nessuno6/OledKeyboardLamp`, downloads the latest APK, and launches the installer.

## Quick Install (ADB)
```bash
adb install -r OledKeyboardLamp-v1.0.0.apk
```
Enable the Accessibility Service in **Settings → Accessibility → Installed apps → OLED Keyboard Lamp** (or via `adb shell settings put secure enabled_accessibility_services ...`).
