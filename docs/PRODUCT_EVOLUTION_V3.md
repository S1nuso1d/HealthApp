# Product Evolution v3

## Package C status

- P10/P11/P12 READY_FOR_TESTING: nutrition and hydration retain the existing data sources, while hydration now exposes a reusable amount wheel with 100/200/250/500 ml presets and manual input.
- The water flow keeps existing quick actions, edit/delete history and pending-sync behavior; the new sheet guards against duplicate confirmation.
- Existing food search, saved dishes, custom products, barcode scanner and camera-related flows remain unchanged and continue to use the current MealViewModel contracts.
- Automated verification: `compileDebugKotlin`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `git diff --check` passed. Device installation and launch completed; visual acceptance remains with the user.

## Package B status

- P04/P05 READY_FOR_TESTING: calendar day cells now use four progress rings; month/week switching and existing day-detail flow remain available.
- P07/P08/P09 READY_FOR_TESTING: sleep and activity charts expose 7/14/30-day periods, load a 30-day source window, and keep missing days empty instead of rendering fake values.
- P06 READY_FOR_TESTING: sleep entry includes a draggable 24-hour dial with start/end handles, midnight-crossing duration and haptic feedback.
- Main header refinement: the expanded balance ring is centered; the collapsed state places one compact ring at the right of the greeting/date header.
- Automated verification: `compileDebugKotlin`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `git diff --check` passed. Device installation and launch completed; visual acceptance remains with the user.

## Рабочая точка

База stable/v14-tested, 9448762. Ветка feature/product-evolution-v3 создана от этой базы. Исходная рабочая копия чистая.

## Статусы

- P00 REVIEWED. Ветка и исходный коммит проверены. Архитектура FastAPI и Compose подтверждена исходниками. Сборка и тесты переданы для запуска пользователю.
- P01 READY_FOR_TESTING. Главный экран содержит приветствие, сжимаемый круг баланса, самочувствие, четыре карточки, календарь, быстрые переходы, влияние, рекомендации и отдельный инсайт. Убраны лишние карточки и план действий.
- P02 READY_FOR_TESTING. Карточка питания использует фактические калории и БЖУ, скрывает строку БЖУ при нулевых значениях с сохранением высоты. Четыре карточки имеют общую минимальную высоту. Быстрое добавление воды убрано.
- P03–P30 NOT_STARTED.

## Проверки и продолжение

git diff --check успешен. Сборка, тесты и миграции не запускались по регламенту пользователя. Устройство запускалось ранее для проверки текущего debug APK. Статусы VERIFIED и DONE требуют результатов самостоятельной проверки.

Следующее действие — проверить P01–P02 на устройстве, включая сжатие круга при прокрутке, доступность карточек при крупном шрифте и реактивное обновление пищевых показателей. Затем P03.

Пользовательская проверка — открыть Сегодня, проверить порядок блоков, переходы, БЖУ относительно дневника, цели, быстрое добавление воды и обновление после возврата. Проверить пустой дневник, офлайн, крупный шрифт и обе темы.
