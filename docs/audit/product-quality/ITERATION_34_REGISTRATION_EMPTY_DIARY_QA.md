# Iteration 34 - registration controls and new-account empty diary

Date: 2026-12-22. Baseline 6f0a044. Android-only changes; QA backend, Mail.ru and Ollama settings unchanged.

## Findings and changes
- User screenshot showed successful navigation to dashboard but a false partial diary error. Redacted QA logs confirm register/complete HTTP 200 and hydration, activity and meal HTTP 200. No private records inspected. The cycle endpoint 403 is expected for an ineligible profile and does not participate in this banner.
- `/meal/today` legitimately returns JSON null when there are no meal records. Retrofit 2.11 naked suspend `MealDto?` incorrectly takes its non-null await path and throws KotlinNullPointerException. Repository now receives `Response<MealDto>` and handles successful empty body as `Result.success(null)`; genuine HTTP errors and malformed JSON remain failures. No fabricated meal record; no backend semantic change.
- Registration personal data: Male/Female choices use the profile icons, adaptive accessible selection group; height and weight reuse the profile's shared haptic NumericRingField with optional numeric entry, existing registration limits 100–250 cm and 30–300 kg, weight precision 0.1 kg, and no mutation on cancel.

## Regression and verification
- RED: real Retrofit + Gson and in-process OkHttp interceptor test failed on 200 JSON null as expected: KotlinNullPointerException, other 3 cases passed. Tests cover no meal, populated meal, 503, malformed JSON.
- Independent fresh registration in disposable ASGI SQLite memory with providers disabled: all 3 diary reads HTTP 200; meal is JSON null, activity is [] with X-Has-More:false, hydration total 0 and records []. This confirms the backend contract and that a server restart is unnecessary.
- GREEN: 210 JVM tests (72 suites, zero failures/errors/skips), assembleDebug PASS; QA APK installed via adb install -r Success, SHA-256 B17310175A21DA1ED60020397F7B76DF0D43E2160EDC733A0C17C2DE32573E61 matches device. lintDebug PASS.
- Graphify update: 10200 nodes.
- Real registration already returned success on QA; no additional real mail sent, no account switched/cleared, no live data modified. Manual acceptance: reopen installed QA using current newly registered account, verify banner absent; revisit registration on a separate account only if user wishes, check both picker values and cancel. No production deployment.
