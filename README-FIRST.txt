HealthApp v13 — интеграционный кандидат 2026-11-05
ЗАПУСК НА РУССКОМ: docs/LAUNCH_RU.md  (команды, примерный вывод консоли, ошибки)
Что проверять после запуска: docs/FIRST_BUILD.md

Layout: HealthApp-back/ (FastAPI), HealtApp-front/ (Android + Wear), docs/, .github/
Secrets/local data are NOT included; recreate from the .example files. Rotate any secret from files you uploaded earlier.
Android code was not compiled in the preparation environment; backend tests could not start because bcrypt/python-jose are unavailable. CI is expanded in this candidate to validate tests, PostgreSQL migrations, Android compilation and Release R8. Migrations: 0002..0005.

Интеграция стабильных проверок GitHub main и тестов v13: docs/INTEGRATION_V13_TESTS.md
