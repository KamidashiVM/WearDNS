# WearDNS 1.0.0 · Compatibility

| Component | Requirements and limitations |
|---|---|
| Watch | Wear OS, Android API 30 or later, Android watch feature. Reading and writing Private DNS depends on the device firmware |
| Helper | Android 11 or later. Installation requires wireless debugging on the watch and a trusted shared Wi-Fi network. Manual entry of a private IPv4 address and both ports is available if mDNS discovery fails |
| Local activation | Requires WearDNS already installed and the pairing window to remain valid when switching apps. Use Helper if loopback or the pairing screen is blocked |
| Transfer | Local document picker or an explicit transfer between paired devices using Bluetooth Classic RFCOMM. Bluetooth transfer requires nearby device access on recent Android versions |
| Rules | Wi-Fi or Bluetooth must be identifiable as the default transport. If a vendor hides the phone proxy, the current DNS is preserved. Some firmwares restrict background service restart |
| Tile | Requires a compatible Wear OS tile host. The layout varies with available size. The application remains usable without the tile |

## Local checks for 1.0.0

The watch dashboard uses Wear Compose Material 3 with Navigation 3. The existing JUnit 4 suite uses a fake settings port for DNS rules and Robolectric with Compose UI tests for navigation, editing, localization and credits. Run `:app:testDebugUnitTest` with the Gradle wrapper. The watch suite has 22 tests.

The visual review uses Wear OS API 34 emulators with 192 × 192, 225 × 225 and 233 × 233 dp round displays and a 204 × 228 dp rectangular display. It covers English and Russian at 100% and 130% font scale. The home screen in the banner was captured on Xiaomi Watch 2.

Public APKs use a dedicated release signing key. Android blocks in-place updates from pre-release builds signed with a development key. Export your profiles and restore the original DNS before removing an old build. Installation through Helper and the favorites layout were confirmed on Xiaomi Watch 2 in a pre-release build. The final package has not been tested on physical hardware.
