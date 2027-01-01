[Русский](README.ru.md) · [Installation](#installation-and-activation) · [Compatibility](#compatibility)

<p align="center">
  <img src="docs/media/cover-en.svg" width="100%" alt="WearDNS — Private DNS on your wrist. Home with Cloudflare active and two favorite shortcuts">
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/tag/v1.0.0"><img src="docs/media/version.svg" height="27" alt="Version 1.0.0"></a>
  <img src="docs/media/wear.svg" height="27" alt="Wear OS">
  <img src="docs/media/android.svg" height="27" alt="Android 11+">
  <a href="LICENSE"><img src="docs/media/license.svg" height="27" alt="GPL-3.0-only"></a>
</p>

<p align="center">
  <strong>Private DNS profiles for Wear OS</strong><br>
  <strong>Custom DNS currently works only over Wi-Fi.</strong><br>
  We’re working on a fix for Bluetooth connections through your phone.
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk"><img src="docs/media/helper-en.svg" width="225" alt="Download WearDNS Helper for Android"></a>
  &nbsp;
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS.apk"><img src="docs/media/watch-en.svg" width="214" alt="Download the standalone watch APK"></a>
</p>

<p align="center">
  For phone installation, <strong>Helper</strong> includes the watch app.<br>
  <a href="#installation-and-activation">Installation</a> · <a href="#user-guide">User guide</a> · <a href="#compatibility">Compatibility</a> · <a href="README.ru.md">Русский</a> · <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/SHA256SUMS.txt">SHA-256</a>
</p>

[Report watch compatibility](https://github.com/KamidashiVM/WearDNS/issues/new?template=compatibility.md) · [Contribute](CONTRIBUTING.md) · [Roadmap](ROADMAP.md) · [CI checks](https://github.com/KamidashiVM/WearDNS/actions/workflows/check.yml)

## On your wrist

<p align="center">
  <img src="docs/media/favorites-en.svg" width="32%" alt="Favorites with controls to reorder or remove profiles">
  <img src="docs/media/settings-en.svg" width="32%" alt="Settings with auto switch, favorites and diagnostics">
  <img src="docs/media/diagnostics-en.svg" width="32%" alt="Diagnostics showing the current connection and a DNS check">
</p>

**Three favorites.** The active profile sits at the top. Tap another to switch, or hold it to edit. Add the WearDNS tile to reach your favorites from the watch face.

**Switch back to Automatic on Bluetooth.** Swipe left from the right edge and open **Auto switch**. Choose your DNS profile for Wi-Fi and **Automatic** for Bluetooth. This lets Android handle DNS when your watch uses your phone’s connection.

**Check and recover.** Tap the status to see the hostname, lookup time and Android’s Private DNS status. If the server stops responding, restore the last working profile. The watch keeps the last 20 changes.

<sub>All four screens were captured in WearDNS 1.0.0 on a round Wear OS emulator (API 34, 233 × 233 dp) with the app set to English.</sub>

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
> Before uninstalling, disable auto switch and restore the original DNS under **Settings → Diagnostics**. Check that you can get online. Uninstalling or revoking permission leaves the current system DNS in place.

## User guide

Profiles, rules and recovery data stay on the watch. No account is required.

<details>
<summary><strong>Navigation, language and app details</strong></summary>

Home shows the network, active DNS and check result. Swipe left from the right edge or tap the gear at the end of the list to open **Settings**. Swipe right to go back one level or exit from Home. Scroll with your finger or the crown.

Choose English, Russian or the watch language in Settings. Your custom profile names stay the same. **Settings → About** shows the app version, build number, credits, DNS permission, license and version history offline.

</details>

<details>
<summary><strong>Editing profiles and why Home may show only two shortcuts</strong></summary>

Under **Settings → Favorites**, choose, replace or reorder up to three profiles. When one of the three is active, it appears at the top of Home. The other two appear as shortcuts. The active profile stays in Favorites. The tile adjusts the number of shortcuts to fit the screen. Tap its title to open WearDNS.

To edit a profile without applying it, open **All profiles → Manage**. For DNS-over-TLS, enter just the hostname, without `https://`, a port or a path.

</details>

<details>
<summary><strong>When auto switch applies a rule</strong></summary>

Enable the rules under **Settings → Auto switch**. WearDNS applies a rule after three seconds on the same connection. The Bluetooth rule requires internet access through the phone. Pairing alone won’t trigger it.

A manual choice stays in effect until the watch switches between Wi-Fi and Bluetooth. Tap **Use rules** to resume sooner. Disabling rules leaves the current DNS in place.

</details>

<details>
<summary><strong>Diagnostics, recovery and history</strong></summary>

After a profile change, WearDNS waits for Android to confirm the DNS mode and asks the system resolver to look up `example.com` once. The time shown covers only that lookup. A successful response cannot identify the upstream DNS provider. Android’s automatic mode may use unencrypted DNS. Some phone connections do not support strict DNS-over-TLS.

In Diagnostics, retry the check or restore the original DNS, the previous setting or the last working profile for the current connection type. History shows the time, network, profile, reason and result of each change. Clear it in Settings.

</details>

<details>
<summary><strong>Transferring profiles, favorites and rules</strong></summary>

Under **Settings → Transfer**, export or import a JSON file up to 256 KiB. If your watch has no file manager, use Bluetooth.

1. On the watch, choose to send or receive via Helper and select the paired phone.
2. In Helper, open **Transfer profiles**, choose the opposite action and select the watch. Allow access to nearby devices.
3. Review the changes before importing. Confirming replaces the profile list, favorites and assignments, disables rules and leaves the current system DNS unchanged.

</details>

## Compatibility

| Environment | Evidence | What it covers |
|---|---|---|
| Xiaomi Watch 2 | Android 14 · [Screenshots](README.ru.md#на-запястье) | MagicDNS worked on Wi-Fi. Over Bluetooth through the phone, DNS lookups failed with MagicDNS and succeeded in **Automatic** mode. |
| Wear OS emulator, API 34 | Visual checks | Round 192, 225 and 233 dp, rectangular 204 × 228 dp, English and Russian at 100% and 130% font scale |
| Robolectric, API 30, 33 and 34 | [UI tests](app/src/test/java/ru/wear/dns/CompatibilityTest.kt) | Profile navigation and editor controls on three screen configurations |
| Robolectric, API 35 | [Language test](app/src/test/java/ru/wear/dns/CompatibilityTest.kt) | Switching to Russian preserves profiles on a 225 dp round screen |

Firmware can affect pairing, permission grants and route detection. [Share a result](https://github.com/KamidashiVM/WearDNS/issues/new?template=compatibility.md) for the steps you tried, even if they all worked.

### Requirements

| Component | Requirements and limitations |
|---|---|
| Watch | Wear OS on Android 11 or later (API 30+) with the `android.hardware.type.watch` feature. Firmware determines whether WearDNS can read and change Private DNS |
| Phone | Android 11+ for installation and updates via Helper. Both devices must share a trusted Wi-Fi network. Enable wireless debugging on the watch during setup |
| Networks | Custom DNS works only over Wi-Fi. Over Bluetooth, use **Automatic** until the fix is ready. Bluetooth profile transfers still work. VPN, cellular, mixed and unknown routes keep the current DNS |
| Profiles | DNS-over-TLS hostname, Android automatic mode or Private DNS off |
| Interface | English and Russian, round and rectangular screens, rotary scrolling |

<details>
<summary><strong>Firmware, connectivity and transfer limitations</strong></summary>

- **Installation.** If mDNS discovery fails, enter the watch’s private IPv4 address and both ports manually in Helper.
- **On-watch activation.** WearDNS must already be installed. The pairing dialog must stay active when switching apps. Use Helper if the firmware closes the dialog or blocks loopback connections to `127.0.0.1`.
- **Auto switch.** If the firmware hides the phone proxy, WearDNS keeps the current DNS. Some devices restrict background service restarts.
- **Transfer.** Use the system file picker or start a Bluetooth Classic (RFCOMM) transfer between paired devices. Recent Android versions require nearby device access for Bluetooth transfer.
- **Tile.** A compatible Wear OS tile host is required. The layout adapts to the available space. All app features work without the tile.

</details>

[Build from source](#developer-build) · [Release notes](CHANGELOG.md)

## Developer build

<details>
<summary><strong>Requirements, build order and APK signing</strong></summary>

The watch UI uses Wear Compose Material 3 and Navigation 3. The four project-local [Android Skills](https://github.com/android/skills) are in [`.agents/skills`](.agents/skills/). They cover Wear OS, Compose performance, Android CLI and testing. They are excluded from both APKs.

Use JDK 17, Android SDK platform `platforms;android-37.0`, Build Tools 36.0.0 and the included Gradle wrapper. Set `ANDROID_HOME` or configure `sdk.dir` in a local `local.properties`.

Build `:app:assembleRelease` and sign the watch APK. Supply that file to `:phone:assembleRelease -PsignedWatchApk=/path/to/WearDNS.apk` and sign the resulting Helper APK separately. Keep keys outside the project. Updates require compatible signing identities.

The watch module uses JUnit 4. DNS rule tests use a fake settings interface. Compose UI tests with Robolectric cover navigation, editing, localization and credits. Run them with the Gradle wrapper using `./gradlew :app:testDebugUnitTest`.

</details>

[GPL-3.0-only](LICENSE). See [licensing options](LICENSING.md).

---

Original idea by [KamidashiVM](https://github.com/KamidashiVM) · Developed with ChatGPT and [Codex](https://openai.com/codex/)

## Установка и активация

[Установка, обновление и переход с тестовой сборки](README.ru.md#установка-и-активация) · [Руководство](README.ru.md#руководство)

## Совместимость

[Требования, проверенные экраны и ограничения прошивок](README.ru.md#совместимость)
