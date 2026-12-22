# Food sources audit (V5-01)

- Open Food Facts: about 5M products per [2026 recap](https://blog.openfoodfacts.org/en/news/our-collectives-achievements-in-2026). RU locale supported, not a measured RU SKU hit rate. Product photos/nutrients as available. Public reads; identify User-Agent. [API](https://openfoodfacts.github.io/openfoodfacts-server/api/) limits 15 product and 10 search/min/IP; license/attribution ODbL and photo CC BY-SA. [Cache](https://openfoodfacts.github.io/openfoodfacts-server/api/tutorials/creating-a-local-cache-of-open-food-facts-data/).
- USDA FoodData Central: [450k+ branded products Aug 2026](https://fdc.nal.usda.gov/docs/USDA_GBFPD_Next_Steps_v1.5_August2026.pdf#page=2) (not entire FDC), free data.gov key, 1000/h/IP, CC0. [Guide](https://fdc.nal.usda.gov/api-guide/). Generic foods fallback, no verified Russian stock/locale or dedicated barcode endpoint.
- FatSecret: [2.3M worldwide](https://platform.fatsecret.com/platform-api), RU localization exists, free US-only and storage restrictions: [editions](https://platform.fatsecret.com/api-editions), [storage rules](https://platform.fatsecret.com/docs/guides/storable-data). OAuth credentials; do not enable paid RU coverage or durable cache without verified permissions.
- Open Products Facts: non-food; exclude for nutrition.

No production data or keys transmitted. Next: existing food_catalog_service and OFF client: distinguish errors/null/zero, basis, throttle/cache, barcode/source ID and valid GTIN, deterministic pagination, preserve personal edits and existing diary snapshots. Test barcode, labels, catalog integrity and portions.

## Implementation slice 1
- Existing OFF client: bounded TTL/LRU and per-process request budget, genuine positive/negative cache, no unreachable/malformed/name-less product caching; strict explicit per-100g macros with known zero preserved. No new dependency or paid service.
- Local casefold/literal name-brand-barcode search; deterministic bounded merged pages (limit/offset/has_more), GTIN/row-ID dedup and explicit selection persistence via barcode, not write-on-search. Remote status success/local_only/rate_limited/unavailable.
- Android typing queries only the local catalog; explicit button or keyboard action searches the provider; cache avoids empty/transient responses; selecting a transient named product resolves its barcode before use, fallback retains available data.
- Actual direct OFF smoke: barcode 3017620422003 returned Nutella; Russian query kefir returned 12 real hits. Subsequent authenticated HTTP provider probe returned unavailable, so no complete live end-to-end catalog acceptance claimed. Stubbed upstream tests validate cache/error/selection semantics; provider outages stay visible.
- Extended nutrients/serving basis, cross-source provenance and USDA opt-in mapping, full remote pagination, quota shared across workers, and Android next-page UX remain pending. No license-incompatible data imported.
