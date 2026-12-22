# HealthApp V5.1 — инвентарь Android UI

Срез исходников: `31c355f`, проверка графа начата на `c0ab136`, сравнение навигации с текущим SHA выполнено. Обозначение **И**: реализация найдена в исходниках, визуальная проверка не выполнена этой инвентаризацией. Таблица не является результатом приёмки. Файлы даны относительно `HealtApp-front/app/src/main/java/com/example/healtapp/`; обычный путь `features/<модуль>/ui/<файл>.kt`. Приоритет — порядок проверки, а не тяжесть дефекта.

|#|Маршрут|Модуль / файл|Компоненты и источник состояния|Проверка|
|--:|---|---|---|---|
|1|splash|core/navigation/AppNavGraph|Старт и переход с учётом сессии, TokenStorage / ProfileRepository / ProfileCache|P1 · И|
|2|login|auth/LoginScreen|Форма, вход / навигация в регистрацию и восстановление; AuthRepository|P1 · И|
|3|forgot_password|auth/ForgotPasswordScreen|Шаги восстановления; AuthRepository|P1 · И|
|4|register|auth/RegisterScreen|Форма регистрации; AuthRepository; после успеха напрямую dashboard|P1 · И|
|5|register_setup|settings/IntegrationsScreen|Режим регистрации, продолжение в onboarding; Health Connect / ImportRepository / IntegrationsApi|P1 · И|
|6|onboarding|onboarding/OnboardingScreen|Первичная настройка, завершение в dashboard; ProfileRepository / TokenStorage|P1 · И|
|7|dashboard|dashboard/DashboardScreen → DashboardClassicScreen|Самочувствие, метрики, быстрые переходы, недельный/месячный календарь, рекомендации, витальные показатели; профиль, дневники, Wellness/AI, DashboardApi/HealthApi, Health Connect и кэши|P1 · И|
|8|profile|profile/ProfileScreen|Внутренние страницы и формы ниже; ProfileEditViewModel, профиль/Auth, тема, локальная история веса, Health Connect / ExportApi|P1 · И|
|9|server_connection|settings/ServerConnectionScreen|Состояние и параметры сервера; ApiServerConfig / RealtimeUpdatesClient|P1 · И|
|10|data_privacy|settings/DataPrivacyScreen|Управление данными и сессией, переход в импорт; AuthRepository / TokenStorage|P1 · И|
|11|data_import|settings/DataImportScreen|Системный выбор файла и статус импорта; ImportRepository|P1 · И|
|12|integrations|settings/IntegrationsScreen|Доступность, разрешения, ручной импорт разрешённых показателей и переход к Mi Band; HealthConnectReader, ImportRepository, IntegrationsApi|P1 · И|
|13|miband_ble|miband/MiBandConnectionScreen|Подключение BLE и состояние; MiBandRepository|P1 · И|
|14|health_vitals|health/HealthVitalsScreen|Витальные показатели и ошибки; HealthApi / ActivityRepository|P1 · И|
|15|weekly_review|weekly/WeeklyReviewScreen|Недельный обзор и WeeklyStoryCard; WellnessRepository / AnalyticsApi|P2 · И|
|16|influence_factors|insights/InfluenceFactorsScreen|Факторы и данные анализа; WellnessRepository|P2 · И|
|17|notifications|settings/NotificationsScreen|Настройки напоминаний, время; NotificationPrefs|P2 · И|
|18|sleep|sleep/SleepScreen|График, история, редактор, запись звука; Sleep/Profile/AI, Health Connect и локальные хранилища записи|P1 · И|
|19|nutrition|nutrition/NutritionHubScreen|Вкладки питания, блюд, воды и голодания; MealViewModel/HydrationViewModel, FastingPrefs|P1 · И|
|20|nutrition_photo|nutrition/NutritionHubScreen|Вход с openFoodCamera=true, питание; Meal/AI и камера|P1 · И|
|21|activity|activity/ActivityScreen|Главная активности, шаги, история и тренировки; Activity/Import/Profile/Wellness + Health Connect и настройки тренировок|P1 · И|
|22|hydration|nutrition/NutritionHubScreen|Вход на вкладку 2, без нижней навигации и без callback планировщика; HydrationRepository / профиль / очередь / prefs|P1 · И|
|23|recommendations|recommendations/RecommendationsScreen|Рекомендации и состояния выдачи; AiRepository|P2 · И|
|24|timeline|timeline/TimelineScreen → social/CommunityFeedScreen|Лента, истории, реакции и комментарии; SocialRepository|P1 · И|
|25|meal_planner|meal/MealPlannerScreen|Загрузка/формирование плана; AiRepository|P2 · И|
|26|action_plan|actionplan/ActionPlanScreen|Самостоятельный экран плана действий; WellnessRepository|P2 · И|
|27|ai_assistant|aicoach/AiAssistantScreen|Чат, выбор истории, ожидание и повтор при подключении; AiRepository / очередь / replay gate|P1 · И|
|28|achievements|achievements/AchievementsScreen|Достижения; GamificationRepository|P2 · И|
|29|friends|social/FriendsScreen|Друзья, челлендж, поиск и приватность; SocialRepository|P1 · И|
|30|clubs|social/ClubsScreen|Мои / поиск клубов, создание; SocialRepository|P1 · И|
|31|club_detail/{clubId}|social/ClubDetailScreen|Лента, участники, настройки по роли, посты; SocialRepository|P1 · И|
|32|cycle|cycle/CycleScreen|Дневник цикла и добавление; CycleRepository|P1 · И|
|33|pills|pills/PillsScreen|Напоминания и отметки; HealthRepository / локальный PillDoseLogStore|P1 · И|
|34|fasting|fasting/FastingScreen|Самостоятельный экран голодания; FastingPrefs; одноимённая вкладка доступна в Питании|P2 · И|
|35|friend_profile/{userId}|social/FriendProfileScreen|Лента, активность, достижения; заявка / блокировка / разблокировка; SocialRepository|P1 · И|

### Вложенные экраны, окна и состояния

|Поверхность|Вложенность и компоненты, обнаруженные в исходниках|
|---|---|
|Главная|Быстрые действия, колесо воды `WaterAmountWheelSheet`, `DashboardGoalsCalendarBlock → GoalsDayDetailContent → CalendarRecordEditor`, гид; skeleton, ошибка, повтор и сообщение действия.|
|Профиль|Страницы `home/body/weight/health/community/settings`; карточки показателей и целей, история/добавление веса; аватар и два modal bottom sheet; формы целей/привычек, основных данных, питания, оформления (layout и тема), пароля; результат сохранения и гид.|
|Сон|График/история, карточка записи звуков, история календаря; диалог редактирования сна, `SleepDateSheetPicker` через поля формы, гид.|
|Питание / блюда|Цели КБЖУ; `MealSearchSheet` как полноэкранный dialog, поиск/порции и выбранная единица, формы недостающих нутриентов и своего продукта; сканер штрихкода, камера и `MealPhotoPrompt`, черновик/подтверждение; три локальных AlertDialog в MealTabContent; `SavedDishApplyDialog` и `DishBuilderSheet` на вкладке блюд.|
|Вода|Колесо добавления в главной, питании и вкладке воды; два AlertDialog вкладки; очередь синхронизации, локальные prefs и сетевой источник (поведение проверить).|
|Движение|Меню, история с «Показать ещё», диалоги редактирования и удаления; каталог тренировок, журнал, `RunWorkoutScreen` с обратным отсчётом, `WorkoutSummaryScreen`; полноэкранная тренировка и гид.|
|ИИ|ModalBottomSheet / AiChatHistorySheet.|
|Лента|Комментарии, создание поста и истории (sheets), StoryViewerScreen, подтверждение удаления поста.|
|Друзья и клубы|PrivacySheet, sheet поиска, профиль друга с тремя вкладками; CreateClubSheet; ClubPostComposerSheet и выбор изображения, вкладки по членству/роли.|
|Цикл / таблетки|CycleAddSheet; PillReminderSheet в режимах добавления и редактирования.|
|Общие поверхности|UpdateRequiredDialog, AchievementUnlockOverlay, ClubNotificationOverlay, общие навигационные сообщения; в отдельных разделах — FeatureGuideOverlay.|

### Карта переходов

- Splash → вход или главная по состоянию сессии. Вход → регистрация / восстановление; регистрация → главная. В зарегистрированной цепочке setup → onboarding → главная setup не имеет штатного входа из Android UI.
- Главная → сон, питание, движение, лента, ИИ, витальные сведения, недельный обзор, факторы, а быстрый ввод воды открывает колесо.
- Профиль → приватность, интеграции, Mi Band, уведомления, достижения, лента, друзья, клубы, таблетки, цикл, сервер, импорт. Приватность также ведёт в импорт; интеграции → Mi Band.
- Питание → планировщик; лента → друг/друзья/клуб, друзья → профиль друга, список клубов → клуб, клуб → профиль друга.
- Нижние разделы по `AppDestinations` в порядке исходника: Главная, Сон, Питание, Движение, Профиль. Панель не выводится за пределами этих маршрутов; в полноэкранных сценариях Движения она скрывается специально. QA-only маршрутизатор работает после входа и не доказывает доступность перехода в обычной сборке.
- `goals_calendar` и `political_recommendations` объявлены, но не зарегистрированы. Календарь представлен вложенной поверхностью Главной; PoliticalRecommendationsScreen не вызывается. `HydrationScreen` и `MealScreen` не являются экранами активного графа: используются вкладки NutritionHub.
