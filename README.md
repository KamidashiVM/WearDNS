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
  <a href="#installation-and-activation">Installation</a> · <a href="README.en.md">User guide</a> · <a href="https://github.com/KamidashiVM/WearDNS#readme">Русский</a> · <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/SHA256SUMS.txt">SHA-256</a>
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

## Installation and activation

1. Install [**WearDNS Helper**](https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk) on a phone running Android 11 or later. Connect both devices to the same trusted Wi-Fi network.
2. On the watch, enable **Developer options → Wireless debugging**. If Developer options is hidden, tap the build number repeatedly in the watch’s software information.
3. In Helper, tap **Find watch** and select the address shown on your watch. On the watch, tap **Pair new device**. Leave the pairing dialog open.
4. Wait for both ports to appear. Enter the six-digit code in Helper, then tap **Pair and check → Install and grant**. Keep the code private.
5. Wait for confirmation that installation and permission setup succeeded. Open WearDNS on the watch and disable wireless debugging. You can forget the pairing and close Helper.

<details>
<summary><strong>Watch not found or pairing code expired</strong></summary>

Discovery uses mDNS. If the network blocks it, tap **Enter manually**. Read the watch’s private IPv4 address and **connection port** from the main wireless debugging screen. The **pairing port** and code appear in the pairing dialog. The ports differ and may change. After a network change, check both again. If the code expires, reopen **Pair new device** for a fresh code and pairing port.

</details>

<details>
<summary><strong>Updates and access recovery</strong></summary>

| Watch status | Next step |
|---|---|
| Older version with a matching signature | Choose **Update WearDNS** to keep your data. Grant access if prompted. |
| Permission missing | Choose **Grant access** to restore it without reinstalling. |
| Same or newer version with permission | Close Helper. It will keep the installed version. |
| Connection interrupted | Pair again with a fresh code. Helper checks the installed version and permission again. |
| Signature mismatch | Keep the installed app and use a build with the same signature, or back up your profiles before migrating. |
| Firmware blocks permission | You can still view and edit saved profiles. Applying DNS changes requires permission. |

</details>

<details>
<summary><strong>Activate on the watch without a phone</strong></summary>

If WearDNS is already installed, tap **Activate** on the watch. Enable wireless debugging, note the connection port and open **Pair new device**. Keep the dialog open and return to WearDNS via Recents. Check both ports, enter the code and tap **Grant access**. Use Helper if the firmware closes the dialog or blocks local pairing.

</details>

<details>
<summary><strong>Moving from a test build</strong></summary>

Public releases use a dedicated signing key. If the signatures differ, export profiles under **Settings → Transfer** and confirm the backup is accessible outside the app. Disable auto switch and restore the original DNS in Diagnostics. Remove both old apps, install the public Helper and use it to install WearDNS. Import your profiles, check assignments and enable auto switch if needed.

</details>

<details>
<summary><strong>Permissions and security</strong></summary>

- WearDNS uses the broad `WRITE_SECURE_SETTINGS` permission only for `private_dns_mode` and `private_dns_specifier`. Granting permission leaves the current DNS unchanged.
- [libadb-android](https://github.com/MuntashirAkon/libadb-android) does not use a conventional CA trust chain for ADB peer authentication. Use trusted Wi-Fi, verify the watch address and use a new code for each pairing. Helper accepts private IPv4 addresses. Local activation only uses 127.0.0.1.
- Nearby device access is needed only for Bluetooth profile transfer.

</details>

> [!IMPORTANT]
> Before uninstalling, disable auto switch and restore the original DNS under **Settings → Diagnostics**. Uninstalling or revoking permission leaves the current system DNS in place.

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
