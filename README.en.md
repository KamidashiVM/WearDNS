# WearDNS 1.0.0

[Русский](https://github.com/KamidashiVM/WearDNS#readme) · [Compatibility](COMPATIBILITY.md) · [Licensing](LICENSING.md)

WearDNS manages system Private DNS on Wear OS watches running Android API 30 or later. Select a DNS-over-TLS hostname, use Android automatic mode, or disable Private DNS. Profiles, recovery snapshots and rules stay on the watch. Daily use requires no account or continuously connected helper.

## Install from an Android phone

1. Install **[WearDNS-Helper.apk](https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk)** on Android 11 or later. It contains the signed watch app. Connect the phone and watch to the same trusted Wi-Fi network. Enable developer options and wireless debugging on the watch.
2. In Helper, find the watch and match the address to the watch display. On the watch, tap **Pair new device**. Keep the code screen open and enter the six-digit pairing code on the phone.
3. If discovery is unavailable, enter the watch’s private IPv4 address and both ports. The main wireless debugging screen shows the connection port. The pairing dialog shows a separate pairing port. These values may change.
4. Pair and inspect the device. Select the offered operation to install and grant access, update a compatible installation, or restore access. A newer watch app will be kept. If the connection drops, pair again with a fresh code. Helper reads the installed state again. An incompatible signing certificate blocks the update without deleting user data.
5. After setup, forget the pairing and disable debugging. You can close Helper. If WearDNS is already installed, you can also tap **Activate** on the watch. Return from the pairing dialog via Recents, leaving the code screen open. Use Helper if local pairing is blocked.

WearDNS requires the broad `WRITE_SECURE_SETTINGS` permission. It writes only `private_dns_mode` and `private_dns_specifier`. Granting access does not change DNS. Firmware may still block writes. The shared [libadb-android](https://github.com/MuntashirAkon/libadb-android) client does not use a conventional CA trust chain for ADB peer authentication. Use trusted Wi-Fi and trusted APKs, confirm the device address and keep pairing codes private.

## On the watch

- Home shows the network, active DNS and status. Tap the status to see the domain, protection state and lookup time. The active favorite stays in your saved list and on the tile, while the other favorites appear as shortcuts on Home.
- Swipe left from the right edge of Home or tap the gear at the end of the list to open **Settings**. Swipe right to go back one level or exit from Home. Scroll vertically or use the crown to move through the current list.
- Tap a favorite to apply it or hold it to edit. Use **All profiles → Manage** to edit without applying. Enter the DNS-over-TLS hostname without a URL, port or path. Under **Settings → Favorites**, reorder or replace up to three profiles. The tile adapts the number of shortcuts to screen size.
- **Settings → Auto switch** applies the rule for the default Wi-Fi or Bluetooth phone proxy after three stable seconds. Cellular, VPN, mixed and unknown routes keep the current DNS. Manual selection overrides rules until a stable transport change or **Use rules**. Disabling rules leaves the current DNS in place.
- Automatic mode may fall back to unencrypted DNS. Some phone proxies cannot use strict mode. **Diagnostics** compares network properties with the selected mode and tests the system resolver with a single query for `example.com`. Timing reflects the lookup and does not identify the upstream server. Retry or restore the original, previous or last working setting. The last 20 changes are available in history.
- **Settings → Transfer** exports and imports profiles, favorites and rules as JSON up to 256 KiB. For Bluetooth transfer, select the paired phone on the watch, then choose the corresponding receive or send action in Helper and select the watch. This optional path requires nearby device access. Review the changes before replacing the list. Import disables rules and leaves system DNS unchanged.
- Choose English, Russian or the system language in Settings. Before uninstalling, disable rules and restore **Original DNS**. Revoking access or removing WearDNS does not reset system DNS.
- **Settings → About** shows the watch app version, build number, credits, DNS permission, license and version history offline.

## Developer build

The watch UI uses Wear Compose Material 3 and Navigation 3. The four project-local [Android Skills](https://github.com/android/skills) are in [`.agents/skills`](.agents/skills/). They cover Wear OS, Compose performance, Android CLI and testing. They are excluded from both APKs.

Use JDK 17, Android SDK platform `platforms;android-37.0`, Build Tools 36.0.0 and the included Gradle wrapper. Set `ANDROID_HOME` or configure `sdk.dir` in a local `local.properties`. Build `:app:assembleRelease` and sign the watch APK. Supply that file to `:phone:assembleRelease -PsignedWatchApk=/path/to/WearDNS.apk` and sign the resulting Helper APK separately. Keep keys outside the project. Updates require compatible signing identities.

[GPL-3.0-only](LICENSE). See [licensing options](LICENSING.md).
