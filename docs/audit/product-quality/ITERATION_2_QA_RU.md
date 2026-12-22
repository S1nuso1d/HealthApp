# Вторая итерация — QA и проверка API

22.12.2026 · Android 14 Xiaomi 2109119DG, 1080×2400 · только com.healthapp.android.debug.qa на приватном Wi-Fi. Согласованный объём: ITERATION_2_RU.md.

## Backend
- Полная изолированная регрессия: 248 passed / 2 skipped / 3 existing deprecation warnings. В том числе manual/GPS workout CRUD, owner isolation, 422 invalid time intervals, explicit zero precedence, idempotency, три PUT→GET теста сохранения ручных КБЖУ при изменении имени, дневных целей и диеты.
- QA actual before update: healthz OK, /activity/history, /activity/today and /activity/{id} 200 на отдельном синтетическом профиле. После обновления invalid reversed interval POST 422 and history GET 200. Не отправляли реальных медицинских данных и не выводили значения.
- Согласованно перезапущен только 18005 с тем же QA SQLite и прежним ключом сессии. Backup quick_check OK; количество строк тестового аккаунта во всех пяти таблицах (профиль и четыре дневника) совпадало. Основной процесс 8001 не тронут. No real migration.

## Android и устройство
- Первая полная сборка пакета: 86 unit tests PASS, assembleDebug PASS, lintDebug PASS (0 errors, 182 warnings, 14 hints).
- Отдельная Wi-Fi QA собрана, manifest проверен: com.healthapp.android.debug.qa (UI_AUDIT, LAN endpoint), install-r PASS. Уточнение meaningful weight delta собрано повторно (SHA-256 AC1AF095EA80011FF01F72DC5F8D6CC79F93246E3525154BAEC7C2A3BA792CDF), тот же QA пакет установлен, сессия test@test.com сохранена, Dashboard возвращён. Не делали сброс, не выдавали разрешения и не меняли дневники.
- Реальный synthetic login PASS, auth logo (тематический знак) расположен и виден; на главной все семь более крупных колец и подписи/календарь помещаются, свайп pager не тестировался.
- Activity: sync иконка рядом с календарём/флажком визуально, реальный workout API отдельно проверен. Физические детали workout, ручное создание/редактирование, sync действие, отказ/ошибка permission — NOT RUN.
- Profile: inline settings, выход через профиль, цели открываются, политика видна; полные состояния всех форм, отсутствие каждого переноса/селектора на всём scroll, реальное удаление аккаунта NOT RUN. Weight meaningful delta визуальный runtime NOT RUN; проверка автоматизированная.
- Community: Feed/Friends/Channels, Stories нет в наблюдавшемся состоянии; реальные переходы Friends/Channels, кнопки search/privacy/create и tabs видны. Создание/публикация/роли NOT RUN. Wire /social/clubs и история сохранены.
- В ходе физического нахождения отдельного аккаунта обнаружено, что ранее выданное системное HC разрешение позволяет приложению получить live шаги с устройства даже после смены профиля. Новые разрешения или импорт не запускались; кадры с такими значениями не сохранялись для передачи. Это отдельная P1 privacy/reliability задача до релиза: привязать согласие/контекст источника к аккаунту, проверить смену аккаунта, не выводить и не отправлять чужие измерения. Не утверждаем факт передачи чужих данных на сервер.
- Пользователь может отключить USB после установки: тестовый endpoint продолжает работать по Wi-Fi. Конкретный браслет/модель/прошивка, pairing и экспорт HC не подтверждены.

Продуктовая концепция [Наблюдение → проверка привычки](mockups/HealthApp_Insight_Concept.html) — только демонстрация. [План аналитики и сравнение](NEXT_PRODUCT_DIRECTION_RU.md). Требуется отдельное согласование реализации.

Финальная полная проверка после уточнения meaningful weight delta: Android 88 tests PASS, assembleDebug PASS, lintDebug PASS (0 errors, 182 warnings, 14 hints). Нет вывода блока при пустом, единственном, одинаковом или малом (менее 0,05 кг) наблюдаемом изменении, обе стороны порога и знак проверены unit-тестами. QA APK final installed with preserved session. Пользователь уведомлён, что может тестировать по Wi-Fi.

Точная модель пользователя: Xiaomi Smart Band 8 + Mi Fitness. [FAQ Xiaomi](https://www.mi.com/global/support/faq/details/KA-231471/) подтверждает штатную привязку Mi Fitness, Zepp Life — перенос старых записей в Mi Fitness, не внешний экспорт с Band 8. В предоставленном меню Mi Fitness не виден Health Connect. Проверять наличие Mi Fitness среди приложений, реально записывающих Steps/Sleep в Health Connect; отсутствие источника не доказывает аппаратную неисправность. [Gadgetbridge](https://gadgetbridge.org/gadgets/wearables/xiaomi/#mi-band-8) документирует модель, но нужна отдельная авторизация сопряжения, экспериментальная совместимость. Не сбрасывать/отвязывать исправный браслет для проверки. [Его интеграция Health Connect](https://gadgetbridge.org/basics/integrations/health-connect/) опциональна. Физическое подключение Band 8 не проверено. Точные значения и ключи не запрашивали.

Локальные source commits: 42cc43a (Activity/API, retry), aac0224 (Profile/Weight), 043f3bc (Channels), 3d04a70 (brand/week). No push. Final report commit follows.