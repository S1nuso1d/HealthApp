# Wearable evidence and acceptance (V5-03)

Health Connect first. Manufacturer app must actually write supported records; do not display a connected hardware model merely because permission exists. Writer package is source, hardware metadata optional. Test actual band, firmware, app region/version and time range. No physical compatibility confirmed.

- Xiaomi [Band 9 third-party sync](https://www.mi.com/uk/support/faq/details/KA-230357/) and [Band 10 FAQ](https://www.mi.com/uk/support/faq/details/KA-579104/) do not establish direct Health Connect export.
- [Gadgetbridge Xiaomi support matrix](https://gadgetbridge.org/gadgets/wearables/xiaomi/) lists newer devices with model/firmware-specific limitations and pairing requirements. Separate [Health Connect exporter](https://gadgetbridge.org/basics/integrations/health-connect/) is documented; no embedding AGPL code.
- Existing direct BLE requires key for Mi Band, no reliable generic historical import. Do not market as key-free.
- Samsung/Amazfit/Huawei/Fitbit/Garmin/Wear OS: compatibility must be confirmed by actual device writer/export and metric. Wear OS quick-water listener is not sensor sync.
