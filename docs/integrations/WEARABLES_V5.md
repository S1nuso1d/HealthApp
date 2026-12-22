# Wearable evidence and acceptance (V5-03)

Health Connect first. Manufacturer app must actually write supported records; do not display a connected hardware model merely because permission exists. Writer package is source, hardware metadata optional. Test actual band, firmware, app region/version and time range. No physical compatibility confirmed.

- Xiaomi [Band 9 third-party sync](https://www.mi.com/uk/support/faq/details/KA-230357/) and [Band 10 FAQ](https://www.mi.com/uk/support/faq/details/KA-579104/) do not establish direct Health Connect export.
- [Gadgetbridge Xiaomi support matrix](https://gadgetbridge.org/gadgets/wearables/xiaomi/) lists newer devices with model/firmware-specific limitations and pairing requirements. Separate [Health Connect exporter](https://gadgetbridge.org/basics/integrations/health-connect/) is documented; no embedding AGPL code.
- Existing direct BLE requires key for Mi Band, no reliable generic historical import. Do not market as key-free.
- Samsung/Amazfit/Huawei/Fitbit/Garmin/Wear OS: compatibility must be confirmed by actual device writer/export and metric. Wear OS quick-water listener is not sensor sync.

## Implemented V5-03 first slice
- Integration Center now starts with manufacturer app → Health Connect guidance; secondary BLE is marked experimental and key-required. Explicit seven-day source probe shows contributors by app package only, not hardware model or connected status. Distinct not checked, checking, permission required, unsupported, empty, observed and error states; stale diagnostics clear on permission refresh.
- Source probe uses Health Connect aggregation contributor metadata, not numeric metrics or raw records; no additional permissions, network writes, device pairing or paid services.
- [Official aggregate origin metadata](https://developer.android.com/reference/kotlin/androidx/health/connect/client/aggregate/AggregationResult#dataOrigins()). Kotlin tests and debug build: 62/62 PASS. User must grant permission and use an actual supported writer/device to verify compatibility. A named device is not yet confirmed.

## V5.1: выбор приложения-источника

Это матрица документированных способов экспорта, а не список устройств, проверенных в HealthApp. Наличие приложения, выданное разрешение и участие приложения в расчёте шагов не подтверждают модель браслета или его текущее подключение.

| Устройство или приложение | Что подтверждено и где искать настройку |
| --- | --- |
| Xiaomi / Mi Fitness | Для [Smart Band 11 Active (Q25)](https://www.mi.com/global/support/faq/details/KA-728033/) Xiaomi описывает «Профиль → Сторонние данные → Health Connect» и требует включить облачную синхронизацию Mi Fitness. Для [REDMI Watch 6 Active (Q15)](https://www.mi.com/global/support/faq/details/KA-728115/) документирован экспорт тренировок; [Watch S4](https://www.mi.com/uk/product/xiaomi-watch-s4/) также заявляет поддержку Health Connect. Для Band 8/9/10, конкретного региона и отдельных метрик проверяйте наличие переключателя и появление записей. Google Fit или Strava в меню не подтверждают экспорт в Health Connect. |
| Старые Mi Band / Zepp Life | Zepp Life и Zepp — разные приложения. Сначала проверьте, какое приложение поддерживает ваше устройство; [разделение по моделям](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/) описано в документации Gadgetbridge. Прямой экспорт Zepp Life в Health Connect не подтверждён. |
| Amazfit / Zepp | [Google перечисляет Zepp](https://support.google.com/googlehealth/answer/14236613?hl=en-GB) как источник через Health Connect, включая активность, сон и пульс при наличии. Сначала синхронизируйте часы с Zepp, затем разрешите ему запись нужных категорий. Не переносите возможности Zepp на Zepp Life. |
| Galaxy Watch / Samsung Health | [Samsung Health 6.22.5+](https://developer.samsung.com/health/health-connect-faq.html) пишет шаги, тренировки, пульс и сон через Android-телефон при наличии разрешений. После выдачи разрешений откройте Samsung Health и дождитесь синхронизации часов. |
| Garmin Connect | [Garmin документирует экспорт](https://support.garmin.com/en-GB/?faq=JToBEy0jfe6pIygark2Ui5). Сначала обновите данные в Garmin Connect, затем проверьте права на запись и наличие реально записанных категорий. Не обещаем поддержку каждой модели или метрики. |
| Fitbit / Google Health | [Google Health документирует запись](https://support.google.com/googlehealth/answer/14506680?hl=en-GB) через Health Connect на Android: используйте аккаунт Google и включите запись каждого нужного типа. В HealthApp разрешите чтение тех же типов. |
| Huawei Health | Прямой экспорт в Google Health Connect не подтверждён. Huawei Health Kit не является подтверждением такого экспорта. |
| Wear OS | [Health Services](https://developer.android.com/health-and-fitness/health-services) предоставляет измерения приложению на часах, но сам по себе не подтверждает наличие экспортирующего приложения на телефоне. Кнопка воды HealthApp для Wear OS не означает импорт сенсоров. |
| Gadgetbridge | [Экспорт Health Connect](https://gadgetbridge.org/basics/integrations/health-connect/) доступен из отдельного приложения: «Настройки → Внешние интеграции → Health Connect»; выберите записывающие устройства и типы данных. [Совместимость](https://gadgetbridge.org/gadgets/wearables/xiaomi/) зависит от модели и прошивки; отдельные модели требуют ключ сопряжения. Код Gadgetbridge не встраивается. |

Проверка: синхронизируйте одно приложение-источник, включите запись шагов, разрешите HealthApp чтение шагов, затем в «Интеграции → Часы и браслеты» нажмите «Проверить источники шагов». Проверка показывает только приложения, участвовавшие в расчёте за последние семь дней. Источник, который не участвовал в расчёте, может всё равно быть доступен в журнале Health Connect. Для воспроизводимости запишите модель, прошивку, регион, версии приложений и проверенную категорию; не записывайте сами измерения.
