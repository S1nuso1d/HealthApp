# HealthApp — Project Instructions

## Основная цель

Развивать существующий HealthApp как современный персональный
помощник по здоровью.

Сохранять существующую архитектуру, функциональность,
композицию экранов и пользовательские сценарии.

## Источники требований

- DESIGN.md — существующие дизайнерские решения.
- 1.jpg из ветки main — утвержденная композиция главного экрана.
- docs/redesign/ — техническое задание и референсы, если существуют.
- Последние явные требования пользователя имеют приоритет.

Репозиторий:
https://github.com/S1nuso1d/HealthApp

Утвержденный главный экран:
https://github.com/S1nuso1d/HealthApp/blob/main/1.jpg

## Работа с интерфейсом

- Не проектировать приложение с нуля.
- Сохранять существующее расположение и наполнение блоков.
- Не добавлять несогласованные карточки, показатели и функции.
- Улучшать типографику, отступы, цвета, формы и анимации.
- Использовать существующую дизайн-систему HealthApp.
- Переиспользовать существующие Kotlin и Compose-компоненты.
- Не создавать параллельные реализации компонентов.
- Поддерживать светлую и темную темы.
- Проверять фактический визуальный результат.

## Главный экран

- Использовать 1.jpg из ветки main как утвержденный референс.
- Не использовать последний тестируемый вариант как эталон.
- Не откатывать целые коммиты ради восстановления композиции.
- Сохранять актуальные функциональные улучшения.

## Нижняя навигация

- Использовать единый AppBottomNavigation.
- Черная панель на всех основных экранах по умолчанию.
- В настройках предусмотреть выбор черного или белого оформления.
- Сохранять выбор после перезапуска.
- Не связывать цвет панели с основной темой приложения.
- Сохранять существующие маршруты и вкладки.

## Архитектура

Android:
HealtApp-front/app/src/main/java/com/example/healtapp/

Основные области:
- core/ui/theme
- core/ui/components
- core/ui/design
- core/ui/animation
- core/navigation
- features
- data
- domain

Изучать только области, связанные с текущей задачей.

## Git

- Перед изменениями проверять git status.
- Сохранять существующие незакоммиченные изменения.
- Не выполнять reset, clean или принудительный checkout.
- Не переключать ветки без необходимости.
- Не выполнять commit или push без разрешения пользователя.
- Не изменять несвязанные файлы.

## Инструменты

- RTK — сокращение вывода команд.
- Serena — точечный анализ исходников.
- Graphify — навигация по архитектуре при наличии индекса.
- Context7 — документация при необходимости.
- dk-design-review — визуальное ревью.
- Impeccable — визуальная полировка при применимости.
- dk-android — сложные задачи Android.
- ADB — проверка реального интерфейса.

Не запускать все инструменты и агентов одновременно.

## Тестирование

- Выполнять целевые проверки во время реализации.
- Проверять сборку после завершения пакета.
- Проверять интерфейс на устройстве или эмуляторе.
- Проверять светлую и темную темы.
- Проверять отсутствие наложений и пустых областей.
- Не считать компиляцию доказательством визуального качества.
- Сообщать о проверках, которые невозможно выполнить.

## Рабочий процесс

1. Изучить текущую задачу.
2. Проверить существующую реализацию.
3. Определить минимально необходимый набор изменений.
4. Реализовать согласованный пакет.
5. Проверить сборку и поведение.
6. Выполнить визуальную проверку.
7. Обновить существующую документацию.
8. Предоставить краткий отчет.

Не переходить к следующему пакету автоматически.

@RTK.md

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

When the user types `/graphify`, use the installed graphify skill or instructions before doing anything else.

Rules:
- When graphify-out/graph.json exists, use the graph before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. For a precise structural lookup, run a terse `file:line` command — `graphify def NAME`, `graphify callers NAME` / `graphify callees NAME` (add `--depth 3` for callers of callers), `graphify chain FROM TO`, `graphify importers FILE`, `graphify tests NAME`, or `graphify outline FILE`; `callers` already cross-checks with rg, so do not grep again to confirm. Use `graphify query "<question>"` for a broad question about how a feature spans files. Read raw files only for the lines these commands point to. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- Dirty graphify-out/ files are expected after hooks or incremental updates; dirty graph files are not a reason to skip graphify. Only skip graphify if the task is about stale or incorrect graph output, or the user explicitly says not to use it.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
