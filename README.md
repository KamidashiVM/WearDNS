<p align="center">
  <img src="docs/media/cover.svg" width="100%" alt="WearDNS — частный DNS на запястье. Главный экран на Xiaomi Watch 2">
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/tag/v1.0.0"><img src="docs/media/version.svg" height="27" alt="Версия 1.0.0"></a>
  <img src="docs/media/wear.svg" height="27" alt="Wear OS">
  <img src="docs/media/android.svg" height="27" alt="Android 11+">
  <a href="LICENSE"><img src="docs/media/license.svg" height="27" alt="GPL-3.0-only"></a>
</p>

<p align="center">
  <strong>Меняйте DNS одним касанием или доверьте выбор часам.</strong><br>
  Задайте отдельные профили для Wi-Fi и подключения через телефон.<br>
  После настройки WearDNS работает на часах самостоятельно.
</p>

<p align="center">
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk"><img src="docs/media/helper.svg" width="225" alt="Скачать WearDNS Helper для Android"></a>
  &nbsp;
  <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS.apk"><img src="docs/media/watch.svg" width="214" alt="Скачать отдельный APK для часов"></a>
</p>

<p align="center">
  Для установки с телефона достаточно <strong>Helper</strong>. Приложение часов уже внутри.<br>
  <a href="ACTIVATION.ru.md">Установка</a> · <a href="README.ru.md">Руководство</a> · <a href="https://github.com/KamidashiVM/WearDNS/tree/english#readme">English</a> · <a href="https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/SHA256SUMS.txt">SHA-256</a>
</p>

## На запястье

<p align="center">
  <img src="docs/media/favorites.svg" width="32%" alt="Избранное на Xiaomi Watch 2. Список профилей с кнопками изменения порядка">
  <img src="docs/media/settings.svg" width="32%" alt="Настройки. Автосмена, избранное и диагностика">
  <img src="docs/media/diagnostics.svg" width="32%" alt="Диагностика. Кнопка проверки DNS и сведения о текущем соединении">
</p>

**Три избранных профиля.** Активный DNS виден вверху, остальные доступны одним касанием. Удерживайте профиль, чтобы отредактировать его. Для быстрого доступа с циферблата добавьте плитку WearDNS.

**Свои правила для каждой сети.** Проведите от правого края влево и откройте «Автосмена». Например, дома по Wi-Fi можно использовать свой DNS, а при переходе на Bluetooth вернуть автоматический режим Android. Ручной выбор действует до смены сети или возврата к правилам.

**Проверка и возврат.** Нажмите на статус, чтобы увидеть домен, время ответа и состояние частного DNS в Android. Если сервер перестал отвечать, вернитесь к последнему рабочему профилю. Часы хранят 20 последних изменений.

<sub>Главный экран и избранное сняты на Xiaomi Watch 2. Настройки и диагностика — в эмуляторе Wear OS, 233 × 233 dp.</sub>

## Как установить

1. Установите **[WearDNS Helper](https://github.com/KamidashiVM/WearDNS/releases/download/v1.0.0/WearDNS-Helper.apk)** на телефон. Подключите телефон и часы к одной доверенной сети Wi-Fi.
2. На часах включите беспроводную отладку и откройте «Подключить новое устройство». В Helper выберите часы, сверьте адрес и введите код сопряжения.
3. Нажмите «Сопрячь и проверить» → «Установить и активировать». После установки выключите отладку. Helper можно закрыть.

> [!IMPORTANT]
> Для смены системного DNS требуется расширенное разрешение `WRITE_SECURE_SETTINGS`. WearDNS меняет только режим и домен частного DNS. Перед удалением отключите автосмену и восстановите исходный DNS в диагностике.

## Совместимость

| | Требования |
|---|---|
| Часы | Wear OS на Android 11 и новее, API 30+. Прошивка должна разрешать изменение системного DNS |
| Телефон | Android 11+ для установки и обновлений через Helper |
| Сети | Правила для Wi-Fi и Bluetooth через телефон. При VPN, мобильной сети или неопределённом маршруте DNS сохраняется |
| Профили | Домен DNS-over-TLS, автоматический режим Android или отключение частного DNS |
| Интерфейс | Русский и английский, круглые и прямоугольные экраны, прокрутка колёсиком |

[Ограничения прошивок](COMPATIBILITY.md) · [Ручная настройка портов](ACTIVATION.ru.md) · [Исходники и сборка](README.ru.md#сборка-для-разработчика) · [История версий](CHANGELOG.md)

---

Автор идеи — [KamidashiVM](https://github.com/KamidashiVM) · Разработка — ChatGPT и [Codex](https://github.com/codex)
