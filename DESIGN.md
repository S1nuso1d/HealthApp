# Визуальная система HealthApp

## Главный экран

UI-00 и UI-01 используют текущие `HealthAppTheme`, `AppTypography` и `Dimens`. Бирюза выделяет основные действия и баланс дня. Сон обозначается сиреневым, вода голубым, движение зелёным, питание янтарным. Цвет передаёт принадлежность показателя, а название и значение доступны текстом. Светлая и тёмная темы используют одинаковые роли цветов.

- Manrope 22 sp для приветствия, 20 sp для секций, 17 sp для метрик и 12–15 sp для подписей и пояснений. Текст может переноситься при увеличении шрифта.
- Поля экрана 16 dp, интервалы внутри секций 8–12 dp, между секциями 16 dp. Скругление карточек 26 dp, зон нажатия и плашек по существующим токенам. Самостоятельные действия используют цель касания 48 dp.
- У дня одно кольцо баланса. У метрик тонкие полосы и общая сетка 2 × 2. Календарь сохраняет недельный и месячный виды, а графики дневников показывают недельный срез.
- У карточек светлая или тёмная поверхность по теме. Цвет применяется в иконках, кольцах, прогрессе и выбранном пункте навигации. Основное действие формы использует `AppButton`. Компактные действия используют иконку либо текстовую кнопку.
- Нижняя панель «Сегодня» использует цвет поверхности и бирюзовую плашку активного раздела. Анимации ограничены изменением прогресса и раскрытием элементов и используют анимации Compose, которые учитывают системный масштаб длительности.

Порядок блоков: приветствие и баланс, самочувствие, показатели дня, календарь, ИИ-чат и разбор, факторы, показатели Health Connect при наличии, рекомендации, действия, инсайт.

## Профиль — HA-PROFILE-DESIGN-001 V3

Гибридный по умолчанию: центральный аватар, четыре быстрых действия, самостоятельные строки с круглыми иконками. Настройки и показатели открываются отдельными представлениями внутри профиля. Минимализм использует компактную горизонтальную шапку без плиток; центр здоровья выводит показатели и цели непосредственно на экран. Цвета и типографика берутся из текущей темы. Нижняя навигация не изменена. Выбор сохраняется в DataStore. Визуальная проверка на устройстве обязательна.

### V4.3 — дневные цели

Форма дневных целей использует общий NumericRingField: шаги — зелёный, сон — сиреневый, вода — голубой. Шаг вращения и кнопок: 100 шагов, 15 минут, 50 мл соответственно. Значения сохраняются существующим обработчиком формы; открытие и отмена регулятора не меняют значение. Диапазоны интерфейса не являются медицинскими рекомендациями. Требуется проверка на устройстве.

### V4.3.1 — шапка гибридного профиля

Центральный аватар 96 dp, имя, никнейм и три равные плитки: Фото, Изменить, Настройки. Используется appPressScale и текущая цветовая схема. Верхняя шестерёнка и отдельный карандаш в гибридном варианте убраны. Остальные варианты и быстрые действия сохранены.

## V5.1 — согласованный пакет B (22.12.2026)

Решение Даниила: **главный экран оставить в текущем виде**; предложенные варианты A/B/C для него не реализованы. Гибридный профиль заменяет старую центральную шапку V4.3.1 горизонтальным аватаром 64 dp, именем/никнеймом и отдельным карандашом, шестерёнка возвращена в общий заголовок. Минимализм и центр здоровья остаются выбираемыми. Строки сгруппированы по здоровью, связи/прогрессу, аккаунту; устройства, достижения и конфиденциальность имеют прямые входы. Фото меняется нажатием на аватар. Настройки без дубликатов импорта и экспорта: оба действия остаются доступны из конфиденциальности. Чёрная нижняя панель основного приложения сохранена.

Сообщество: компактный заголовок, Лента/Друзья/Клубы, один способ создать публикацию для каждого состояния, отдельные error/loading/empty. Существующие истории, челленджи, реакции и клубные записи сохраняются. Достижения: ранги над двумя вкладками «Награды» и «Турнир»; категории наград раскрываются, список рангов API единственный. Центр устройств: Health Connect сначала; наблюдённые источники отличаются от аппаратной пары; прямой BLE экспериментален.

Питание: полноэкранный прокручиваемый редактор приёма пищи, форма без дополнительного блока, действия сохранения/отмены вне scroll, единицы и десятичный ввод с запятой/точкой. В поиске тела списков прокручиваются выше нижней полноширинной строки «Избранное / Мои продукты / Мои блюда» и отдельной карточки «Выберите способ записи еды» (Поиск / Штрихкод / Камера). В таком диалоге глобальная чёрная навигация не отображается. Полный визуальный QA физического устройства остаётся критерием приёмки.

При активном поиске (после действия «Поиск») поле и кнопка каталога закреплены сразу под заголовком, ниже — прокручиваемые результаты. Такое расположение проверено на реальном Android 14 при открытой клавиатуре. Панель категорий и способов записи в исходном режиме остаётся внизу.

## V5.1 — уточнения второй ручной итерации

Вход, регистрация и восстановление используют предоставленный прозрачный знак HealthApp и тему onPrimary/primary вместо generic MonitorHeart. На главной изменено только представление недельных колец: больше диаметр в пределах ширины дня (до 54 dp), плотнее внешние отступы календаря и визуальная толщина, календарные состояния и данные прежние. На Движении действие sync шагов компактной иконкой рядом с календарём и флажком; отдельная кнопка импорта тренировок скрыта, центральный импорт сохранён. Вес: карточка «Изменения» только при двух или более измерениях за период и конечной разнице, отображаемой ненулевой с точностью 0,1 кг.

В профиле нет шестерёнки и отдельного уровня «Настройки», соответствующие группы расположены непосредственно на главной странице профиля. Убран дубль достижений во вложенном меню сообщества. В дневных целях оставлены сон/вода/шаги без селекторов главной цели и активности; имеющиеся значения и онбординг сохранены. «Конфиденциальность» остаётся возможностью управления аккаунтом, политикой и разрешениями; перенос файлов/отчёт пока скрыты. Сообщество: «Лента / Друзья / Каналы» без блока историй; «Друзья» и «Каналы» используют компактные шапки и сохраняют реальные действия. Следующий продуктовый концепт аналитики отдельно для обсуждения: docs/audit/product-quality/NEXT_PRODUCT_DIRECTION_RU.md.

## Новогоднее оформление (22.12.2026)
Пользователь выбирает режим в Профиле → Персонализация. Master off по умолчанию; независимые шапочка и гирлянда. Палитры разноцветная/тёплая/холодная, постоянный свет/плавное мерцание/волна, живой preview. Верхняя полоска 30 dp Главной не накрывает контент; маленькая шапочка на аватаре собственного профиля. При выключении сохраняется оригинальная композиция. Системное уменьшение анимации даёт статичный свет; нет резкого мигания, фоновая анимация выключена.

## Iteration 16 — social directory refinement (22.12.2026)
- Shared flat social toolbar: Back, section title, one right action (create post/channel or Privacy). Same theme and 48dp touch targets; no outer header card. Existing bottom navigation and festive strip unchanged.
- Friends: search entry opens existing real debounced search sheet; real incoming requests first, responsive actions below identity; compact friend rows with avatar and profile/overflow removal; weekly challenge after the directory only when data exists. Privacy opens existing sheet. No contacts import, invented recommendations, birthdays, call or chat controls.
- Channels: one scrollable directory with actual search by name/description across memberships and available channels, responsive avatar grid for memberships and flat discovery list with real open/join actions and creation sheet. No fabricated visit history, unread counts or recommendations.

## Iteration 17 — social overlay and post interaction policy (22.12.2026)
- Social navigation overlays full-screen content rather than splitting the background. Lists reserve actual pill height plus system navigation inset as end padding, while the black/white AppBottomNavigation component and main screen are unchanged.
- Personal feed only: real reaction counters in compact emoji chips, separate comments row, author-configured comments and reaction palette at creation (30 supported emoji, 1–7 distinct, empty selection means disabled). Existing comments/reactions preserved. Channel posts still have their existing poll only; do not imply comment/reaction functionality there.
- API settings are additive and validated server-side after visibility/authorization: omitted/null palette preserves prior five defaults, explicit [] disables, old rows retain enabled comments. Feed capabilities distinguish new and older servers. Canonical additive migration 0011_feed_interaction_policy from 7217297a4e06; QA DB is an explicitly unversioned create_all fixture, so the exact migration operations were applied on a rehearsal backup then to QA only, without stamp or resetting databases. Online backup and integrity checks succeeded; all 42 table row counts and existing 4 posts preserved. Original working DB and production untouched.
- QA backend restarted on port 18005 only, healthz dev/database ok. Real authenticated private-fixture HTTP checks verified capability, legacy defaults, disabled interactions, one emoji, disallowed writes, repeat toggling and invalid selection; both temporary posts removed, prior IDs unchanged. Test suite and device checks recorded separately.

## Iteration 18 — channel and friend details (22.12.2026)
- Channel: compact flat toolbar, actual avatar above title, consolidated identity/description/rules, status and participant count, actions in overflow. No pretend cover upload, messages or promotion; real avatar editing remains in settings. Full-width `+ Создать` for members on the feed tab replaces bottom FAB overlapping system navigation. Tabs wrap in narrow layouts.
- Friend profile: flat toolbar, compact actual avatar/name/no duplicate nickname/status and existing real profile fields, no empty oversized card; responsive tabs and existing friend/block actions; read-only post counters remain accurate. Existing private activity/achievement behavior unchanged.
- Both detail routes use the same floating social bottom navigation with end scroll clearance; active tab maps to Friends/Channels, reselect returns to directory, another tab replaces the social stack without destroying the non-social parent. Normal system Back remains original hierarchy. Direct QA/detail entry falls back to replacing only that detail. Seasonal garland and crossfade are shared with other social screens.
- UI-only change; no backend, database or production changes.

## Iteration 19 — channel subpages, segmented friend tabs, create form (22.12.2026)
- The channel default is its feed. Top gear beside overflow is admin-only; membership row shows actual count and opens separate members route for members. Dedicated members page uses flat list of actual avatars, names, roles and existing admin actions. Dedicated admin settings page uses theme fields and actual photo flow. Same social bottom bar, back hierarchy and access gates; channel-scoped state retained across child navigation. No new backend permissions or fake actions.
- Friend profile has three equal-width segments in one row. Selected segment uses theme surface; large fonts/narrow widths use labelled accessible icons rather than wrapping. Existing content and privacy are unchanged.
- New channel is full-screen, with safeDrawing/IME padding, compact toolbar and 72dp circular photo control with real gallery/camera menu, selected photo and remove action. Removed promo blocks and duplicate preview. Name 3–128; description/rules optional, existing data upload/create path retained. Creation pending/error state remains in form until success; no automatic create when choosing media. Real channel avatar uses first Unicode letter of name (or ? if no alphabetic character) if no image/failed load; handles punctuation and non-Latin titles.
- UI-only source change, QA backend/database remain intact.

## Iteration 20 — dashboard, own social profile, dated nutrition, map and haptics (22.12.2026)
- Main screen order: greeting/balance/wellbeing, four diary tiles and week, four equal quick links (AI / Community, Review / Factors), personalised recommendations and existing additional sections. Removed requested daytime caption and Sleep/Nutrition/Activity subtitles; only Sleep has centered title. No existing diary functions removed.
- Fourth social tab «Профиль» is the authenticated current account's public-facing projection; same server account, owner/origin verified across request, existing friend visibility/privacy, achievements/workouts/posts and inline existing composer with real publish/settings. Refresh from AppRefreshBus; profile photo update/delete triggers actual owner-only social image revision and re-read. No second profile store.
- Nutrition weeks select exact nonfuture date with real meals/nutrients/water. Month preview does not select diary; its edit action opens chosen day with all meal categories expanded. Selected-day meal and water edits preserve date/source; newly entered prior meals use disclosed slot time (08/13/16/19), new water current clock on chosen date; existing timestamps preserved. Offline queued water retains explicit timestamp; pending shown separately. Unknown nutrient data and capped history are not shown as confirmed zero. No new backend endpoint or migration.
- Workout map: CARTO key absent in original and isolated local configs. No unauthenticated watermark tile request or new location disclosure; local GPS route schematic without basemap and honest status, no fabricated coordinates. Authenticated CARTO mode requires valid owner-provided key configured locally; official https://carto.com/basemaps/apikey/; no external location request tested. Existing tracking preserved. Numeric distance/kcal wheels and ring controls receive system-respecting discrete ticks only on real user changes; existing sleep/water haptics unchanged.

## Iteration 21 — OpenFreeMap opt-in workout map (22.12.2026)
- User approved new provider and QA. Replaced legacy key-dependent CARTO/osmdroid rendering with native MapLibre Android OpenGL 13.0.2 (compatible Kotlin 2.0.21/OkHttp 4.12), public OpenFreeMap Liberty/Dark styles. Existing GPS tracking remains independent and works locally without any map tiles. Old build key/config/dependency removed; no paid integration or registration.
- Default local schematic: top map icon requests explicit per-workout opt-in with disclosure of IP/visible-area tile requests and provider privacy link. On consent and valid position only, mounts network map; turning off destroys view, cancels requests, returns recorded route schematic. Invalid/unknown/polar fix, render timeout or network/style failures safely use local schematic. Dedicated unauthenticated HTTPS GET client allows only tiles.openfreemap.org, no redirects/auth/cookies/referrer, unique app User-Agent. No tile prefetch, no bulk/offline downloads, no GPS-history/identifier upload; line and marker GeoJSON local. Required visible attribution and clickable information, no paid key. Public service as-is/no SLA; see https://openfreemap.org/tos/ and https://openfreemap.org/privacy/.
- QA-only preview route uses fixed public synthetic Moscow coordinates and route, no GPS or workout service. One public synthetic vector tile HTTP 200 on desktop (0.50s) plus styles/TileJSON verified, no personal position. Real device render/disable and exact regression results tracked separately.
