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
