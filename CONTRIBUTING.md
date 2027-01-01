# Contributing to WearDNS

English and Russian are welcome. Можно писать по-русски.

## Report a result

- [Watch compatibility](https://github.com/KamidashiVM/WearDNS/issues/new?template=compatibility.md) — a result from one watch and firmware version is useful, even if you tried only one feature.
- [Bug report](https://github.com/KamidashiVM/WearDNS/issues/new?template=bug.md) — include the smallest sequence that reproduces the problem.
- [Feature request](https://github.com/KamidashiVM/WearDNS/issues/new?template=feature.md) — describe the task you want to complete on the watch.

Search [existing reports](https://github.com/KamidashiVM/WearDNS/issues?q=is%3Aissue) first. Add a comment if you have the same model, firmware and symptom. Remove pairing codes, network addresses, DNS hostnames, device identifiers and personal information. Keep full device logs and exported profiles private.

## Find the relevant code

| Area | Start here | Focused check |
|---|---|---|
| Profile selection and settings writes | [Model.kt](app/src/main/java/ru/wear/dns/Model.kt) | `RulesTest` |
| Connection changes | [Monitor.kt](app/src/main/java/ru/wear/dns/Monitor.kt) | `PortabilityTest` for route selection |
| Watch screens and languages | [WatchUi.kt](app/src/main/java/ru/wear/dns/WatchUi.kt) | `CompatibilityTest`, `ResourcesTest` |
| Pairing and installation | [activation](activation/src/main/) and [phone](phone/src/main/) | `ActivationTest` for input validation |

Use the [build requirements](README.md#developer-build). For a focused watch test, run `./gradlew :app:testDebugUnitTest --tests 'ru.wear.dns.RulesTest'`. On Windows use `.\gradlew.bat` in place of `./gradlew`.

The [CI workflow](.github/workflows/check.yml) runs these checks without a connected device or release signing keys.

```sh
./gradlew :app:testDebugUnitTest :activation:testDebugUnitTest
./gradlew :app:lintDebug :activation:lintDebug :phone:lintDebug
./gradlew :app:assembleDebug :phone:assembleDebug
```

## Send a change

Describe the old and new behavior, link a relevant issue if one exists, and list the checks you ran. For a rule change, include a regression test with fake settings. For layout changes, give the screen size, shape, language and font scale. Distinguish Robolectric, emulator and physical watch results. Keep English and [Russian](README.ru.md) instructions in sync when changing setup or behavior.

A debug build uses a different signing key from the release. Read [Moving from a test build](README.md#installation-and-activation) before switching builds on a watch with saved profiles.
