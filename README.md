<p align="center">
  <img src="docs/media/cover-en.svg" width="100%" alt="WearDNS — Private DNS on your wrist. Home on Xiaomi Watch 2">
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/tag/v1.0.0"><img src="docs/media/version.svg" height="27" alt="Version 1.0.0"></a>
  <img src="docs/media/wear.svg" height="27" alt="Wear OS">
  <img src="docs/media/android.svg" height="27" alt="Android 11+">
  <a href="LICENSE"><img src="docs/media/license.svg" height="27" alt="GPL-3.0-only"></a>
</p>

<p align="center">
  <strong>Switch DNS with a tap, or let your watch choose.</strong><br>
  Set separate profiles for Wi-Fi and your phone’s Bluetooth connection.<br>
  Once configured, WearDNS runs on the watch itself.
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk"><img src="docs/media/helper-en.svg" width="225" alt="Download WearDNS Helper for Android"></a>
  &nbsp;
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS.apk"><img src="docs/media/watch-en.svg" width="214" alt="Download the standalone watch APK"></a>
</p>

<p align="center">
  For phone installation, <strong>Helper</strong> includes the watch app.<br>
  <a href="README.en.md#install-from-an-android-phone">Installation</a> · <a href="README.en.md">User guide</a> · <a href="https://github.com/KamidashiVM/WearDNS#readme">Русский</a> · <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/SHA256SUMS.txt">SHA-256</a>
</p>

## On your wrist

<p align="center">
  <img src="docs/media/favorites-en.svg" width="32%" alt="Favorites on Xiaomi Watch 2, with controls to reorder profiles">
  <img src="docs/media/settings-en.svg" width="32%" alt="Settings with auto switch, favorites and diagnostics">
  <img src="docs/media/diagnostics-en.svg" width="32%" alt="Diagnostics showing the current connection and a DNS check">
</p>

**Three favorites.** The active profile sits at the top. Tap another to switch, or hold it to edit. Add the WearDNS tile to reach your favorites from the watch face.

**A profile for each network.** Swipe left from the right edge and open Auto switch. Use your own DNS at home on Wi-Fi and Android’s automatic mode on Bluetooth. A manual selection stays in effect until the network changes or you resume the rules.

**Check and recover.** Tap the status to see the hostname, lookup time and Android’s Private DNS status. If the server stops responding, restore the last working profile. The watch keeps the last 20 changes.

<sub>Home and Favorites were captured on Xiaomi Watch 2. Settings and Diagnostics were captured in a 233 × 233 dp Wear OS emulator. Screenshots show the Russian interface.</sub>

## Installation

1. Install **[WearDNS Helper](https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk)** on your phone. Connect both devices to the same trusted Wi-Fi network.
2. Enable wireless debugging on the watch and open **Pair new device**. In Helper, select the watch, verify its address and enter the pairing code.
3. Pair and inspect the watch, then install and activate WearDNS. Turn off debugging and close Helper.

> [!IMPORTANT]
> WearDNS needs `WRITE_SECURE_SETTINGS` to change the system DNS mode and hostname. Before uninstalling, disable auto switch and restore the original DNS in Diagnostics.

## Compatibility

| | Requirements |
|---|---|
| Watch | Wear OS on Android 11 or later, API 30+. Firmware must allow system DNS changes |
| Phone | Android 11+ for installation and updates via Helper |
| Networks | Wi-Fi and Bluetooth via phone. VPN, mobile and unknown routes keep the current DNS |
| Profiles | DNS-over-TLS hostname, Android automatic mode or Private DNS off |
| Interface | English and Russian, round and rectangular screens, rotary scrolling |

[Device limitations](COMPATIBILITY.md) · [Build from source](README.en.md#developer-build) · [Release notes](CHANGELOG.md)

---

Original idea by [KamidashiVM](https://github.com/KamidashiVM) · Developed with ChatGPT and [Codex](https://github.com/codex)
