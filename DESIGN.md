# HealthApp — Design System 2.0

## H06 technical verification

- `Dimens` is the canonical source for spacing, radii, borders, elevations, touch targets, icon sizes and content width.
- `AppButton`, `RoundedSectionTabs`, `AppMessageBanner`, `EmptyStateView`, `ErrorStateView` and `ScreenHeader` use the shared tokens.
- `AppScreen` applies `ContentMaxWidth` without changing phone layouts and keeps safe-drawing/scroll behavior centralized.
- Shared motion remains in `AppMotion`; no screen-specific animation library was introduced.
- Android unit tests, debug APK, lint and isolated E2E APK passed. Manual light/dark/large-font acceptance remains `USER_ACCEPTANCE_PENDING`.

## Статус

H06 находится в разработке поверх существующей Compose-системы. Новые компоненты не создают параллельный визуальный язык.

## Канонические слои

- Экран: `AppScreen` → безопасные insets, фон приложения, единый scroll-контейнер и нижний padding.
- Заголовок: `ScreenHeader` → title, subtitle, leading action и брендовый акцент.
- Поверхности: `AppCard` → радиус `Dimens.RadiusL`, тонкая outline-граница, мягкая elevation.
- Действия: `AppButton`, `AppTextField`, `RoundedSectionTabs`.
- Состояния: `LoadingView`, `EmptyStateView`, `ErrorStateView`, `AppMessageBanner`.
- Анимации: `AppMotion` и существующие navigation transitions; анимация не должна мешать чтению контента.

## Токены

- Отступы: `Dimens.SpaceXs`–`SpaceXxl`, экранный padding `Dimens.ScreenPadding`.
- Радиусы: `Dimens.RadiusS` для малых элементов, `RadiusM` для controls, `RadiusL` для карточек, `RadiusXl` для hero/sheets.
- Типографика: `AppTypography` и локальный Manrope variable font.
- Цвета: `BrandTeal` для бренда; `AccentSleep`, `AccentWater`, `AccentMove`, `AccentFood` для областей здоровья; тёмные варианты обязаны сохранять смысловой контраст.
- Касание: `Dimens.MinTouchTarget` — минимальная область интерактивного элемента.

## Правила состояний

Каждый изменяемый экран обязан иметь применимые loading/content/empty/error/offline/saving/success/validation состояния. Успех отображается только после подтверждения источником данных.

## Accessibility

Не фиксировать высоту текста, не обрезать длинные русские строки, использовать scroll вместо переполнения, сохранять системное масштабирование текста, content descriptions для смысловых иконок и минимум 48dp для действий.

## Темы

Light и dark используют одну семантическую палитру. Нельзя добавлять локальные случайные цвета, радиусы или тени, если для них уже есть токен.
