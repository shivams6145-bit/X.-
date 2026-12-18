# EXTREME GAME BOOSTER (Android 13–16)

Native Kotlin + Jetpack Compose Android Game Booster built strictly with **legitimate Android APIs** (`minSdk 33`, `targetSdk 36`, `compileSdk 36`).

## Implemented Real Features
- **Persistent Foreground Service (`GameMonitorService`)**: Android 14–16 compliant `specialUse` foreground service with ongoing notification showing live RAM free, battery °C, thermal state, and quick **Boost Now** / **Stop** actions.
- **Automatic Game Detection & Restore**: Uses `UsageStatsManager` + `ApplicationInfo.CATEGORY_GAME` (plus user custom allow-list) to automatically activate Game Mode on launch and cleanly deactivate (restore previous DND filter, release ADPF session, release wake lock, release Wi-Fi lock, hide overlay) when the game exits.
- **Auto-Start After Reboot (`BootCompletedReceiver`)**: Restarts monitoring after device reboot or app update when enabled.
- **Quick Settings Tile (`GameBoosterTileService`)**: Toggle Game Booster directly from the Android Quick Settings shade.
- **ADPF Performance Hint (`PerformanceHintController`)**: Official `PerformanceHintManager` (API 31–36) frame-deadline session requesting maximum safe SoC scheduler headroom (`Balanced` / `Pro Turbo` / `Max Safe`).
- **Real GPU, RAM, Thermal, FPS & Network Monitoring**: `EGL14/GLES20` GPU hardware identity, `ActivityManager.getMemoryInfo`, `BatteryManager.EXTRA_TEMPERATURE`, `PowerManager.getThermalHeadroom(10)`, `Choreographer` frame pacing, and multi-sample TCP ping/jitter/packet loss (`NetworkDiagnostics`).
- **Safe Cache Cleanup (`SafeCacheCleaner`)**: Clears only this app's own temporary cache directories and reports exact KB cleared, with shortcut to Android Storage Settings.
- **Thermal Protection Always Active**: Hardware throttling and safety limits are never disabled.

## Option 1: Build APK via GitHub Actions (Recommended, Free)
1. Push this extracted folder to a GitHub repository.
2. Open **Actions → Build Extreme Game Booster APK**.
3. Download **`extreme-game-booster-debug-apk`** directly on your phone and install.
4. For a **signed release APK**, add repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.

## Option 2: Build Locally in Android Studio
1. Open the extracted folder in **Android Studio Ladybug / Meerkat (2024.2+)** with JDK 17.
2. Sync Gradle (`AGP 8.9.1`, `Gradle 8.11.1`, `compileSdk 36`).
3. Run `gradle assembleDebug` (or connect phone with USB debugging and press **Run**).

## Real Device Testing & Permission Setup (Android 13–16)
1. **Notifications (`POST_NOTIFICATIONS`)**: Allow on first launch so the persistent foreground notification and thermal advisories appear.
2. **Usage Access (`PACKAGE_USAGE_STATS`)**: Grant in **Tuning → Android System Access** for automatic foreground game launch/exit detection.
3. **Do Not Disturb Policy (`ACCESS_NOTIFICATION_POLICY`)**: Grant so Priority Only DND suppresses interruptions during gaming and restores automatically on exit.
4. **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`)**: Optional — grant for the live `Choreographer` FPS & battery temperature overlay.
5. **Unrestricted Battery (Pixel / Samsung / OnePlus)**: Open **Tuning → Unrestricted Battery Settings** and set `EXTREME GAME BOOSTER` to **Unrestricted** so OEM battery killers do not stop `GameMonitorService`.
6. **Quick Settings Tile**: Pull down the shade, tap **Edit**, and drag **Game Booster** into your active tiles.
