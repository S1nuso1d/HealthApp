# QA deployment: iteration 5, 22.12.2026

Approved QA-only deployment. Code baseline `37c7455`; package `com.healthapp.android.debug.qa` 1.1.0-qa (2). Installed via ADB `install -r` (Success), cold start Status: ok. On-device SHA-256 verified: `949388ab8a9f19fa09aa0031cf22284fe6ebda011e486523296a9cfe696dac35`.

## Server and data

- QA only: `http://192.168.31.198:18005`; `healthz` status/database ok, dev 1.1.0. Original listener 8001 PID 26396 unchanged. No production, push, or working database migration.
- QA SQLite online backup before restarting; quick_check ok. Existing test account diary/profile row counts unchanged in initial post-deploy comparison. Original signing/encryption secret and QA DB reused, no real data read or transfer.
- External LLM, email credentials and Receptoria disabled. Authenticated Receptoria status `{enabled:false,linked:false,import_enabled:false}`; unauthenticated 401.

## Real HTTP smoke (read-only except login)

| Scenario | Result |
|---|---|
| Login synthetic test account, profile | PASS 200 |
| Sleep history | PASS 200 |
| Local food catalog generic query | PASS 200 |
| Food search missing mandatory q | PASS expected 422 |
| Activity history | PASS 200 |
| AI recommendations without LLM, analytics recommendations/overview/insights | PASS 200 |
| Receptoria status and unauthorized | PASS 200 / 401 |

Prior full source test results are recorded in ITERATION_5_SELECTED_RU.md; this is a real deployment smoke run, not another full suite or exhaustive device certification.

## Physical Android smoke (synthetic fixture)

- UX-07 PARTIAL PASS: existing synthetic diary meal editor rejected a negative number, displayed validation text accepting comma, disabled the Save action; cancelled without save. Individual field tint and network failure not checked.
- UX-12 PARTIAL: notifications route opened; denied-OS-permission branch BLOCKED by existing grant; no OS settings changed.
- UX-13 PARTIAL: editable profile fields reached; invalid submit / failed-server recovery not verified.
- UX-14 PARTIAL PASS: weight history explicitly states profile weight with measurement date/source unspecified; no fabricated today/source shown. Dated/source branches not tested.
- PROD-05 PARTIAL: recommendations route opened; evidence action not reached in device probe (NOT_RUN), no actual LLM request.
- PROD-11/12 PASS for disabled config: no Receptoria card in observed upper/lower Device Center; live linking/import NOT_RUN and intentionally disabled.
- UX-04/05, UX-09, PROD-14 physical edge cases: not certified by this smoke; automated checks remain the evidence in previous report. No HC/BLE permissions or physical wearable sync; no release acceptance.

Final: test@test.com restored on Dashboard; QA SQLite quick_check ok and diary/profile counts unchanged versus backup. 255 structured HTTP response records, zero 5xx and ERROR logs at final check. Original 8001 listener unchanged. QA remains running over Wi-Fi, user may unplug USB. No changes to user data or OS permissions.
