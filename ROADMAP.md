# WearDNS roadmap

These are proposed maintenance priorities. [Released features](CHANGELOG.md) are tracked separately.

| Question | Next step | Evidence to publish |
|---|---|---|
| Which watches support activation? | Collect [model and firmware reports](https://github.com/KamidashiVM/WearDNS/issues/new?template=compatibility.md) for Helper and on-watch activation separately. | Link each result to a report and show untested steps explicitly in the [compatibility table](README.md#compatibility). |
| **In progress** · Custom DNS over Bluetooth | Fix DNS lookups when the watch uses the phone’s internet connection. Custom DNS currently works only on Wi-Fi. | Verify that apps on a physical watch resolve names through the selected provider over Bluetooth and still work after switching back to Wi-Fi. |
| Can users recover after a failed switch? | Extend [settings tests](app/src/test/java/ru/wear/dns/RulesTest.kt) to cover interrupted recovery and permission loss. | A reproducible test showing which settings remain after each failure. |
| Which dependency warnings affect pairing? | Review Android Lint trust manager reports for the ADB and certificate libraries against the calls used by [activation](activation/src/main/). | Document affected code paths, safeguards and any remaining limitations. |

For a first contribution, compare the [English](README.md#installation-and-activation) and [Russian](README.ru.md#установка-и-активация) setup instructions with the labels on your watch. Include the firmware version when suggesting a correction.
