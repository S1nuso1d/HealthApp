# HealthApp V5 — запуск на Windows через PowerShell

Ветка: `feature/backend-data-integrations-v5`. Это QA/разработка, не production. Обычный сервер на 8001 и основной checkout не затрагиваются. Тестовая сборка Android имеет отдельный пакет `com.healthapp.android.debug.qa` и порт 18005.

## 1. Получить код

Для текущего checkout:

```powershell
cd C:\Project\HealthApp-v5
git status --short
git pull --ff-only origin feature/backend-data-integrations-v5
```

Не выполнять pull с незакоммиченными изменениями. На другом ПК:

```powershell
git clone --branch feature/backend-data-integrations-v5 https://github.com/S1nuso1d/HealthApp.git HealthApp-v5
cd HealthApp-v5
```

## 2. Запустить существующую QA (два окна PowerShell)

Первое окно, корень `HealthApp-v5`. Узнать актуальный IPv4 компьютера через `ipconfig`. Телефон и компьютер должны быть в одной доверенной частной сети Wi-Fi; не открывайте порт в интернет.

```powershell
$ip = '192.168.1.10' # заменить на фактический IPv4 ПК
powershell -NoProfile -File .\scripts\qa\start-qa.ps1 -LanAddress $ip
```

Лаунчер на этом ПК находит ранее созданную изолированную конфигурацию, тот же SQLite `qa.db`, ключи, настройки локального Ollama и Mail.ru (если включено). Не подменяет базу, не применяет production-миграции, не останавливает другой сервер. Если сервер уже на этом адресе и здоров, сообщает об этом. Оставить окно открытым; для остановки своего процесса Ctrl+C. Диагностика без запуска: добавить `-CheckOnly`.

При необходимости явно передать `-ControlDir <локальная-папка-QA>` и `-PythonPath <путь-к-python.exe-в-venv>`. Можно также задать `HEALTHAPP_QA_CONTROL` и `HEALTHAPP_QA_PYTHON` в окружении. Для существующего профиля нужны `database-url.txt`, `ui-b-test-secret.txt`, а при включенной почте — локальные файлы настроек и зашифрованный DPAPI пароль. Конфигурация и база содержат приватные данные и не входят в Git. Не очищать их автоматически; временные каталоги Windows могут удаляться. Для переноса состояния сначала сделать локальную защищенную резервную копию базы, ключей и uploads; DPAPI пароль привязан к пользователю Windows и не переносится как обычная строка. На новом ПК без этих файлов используйте чистую dev-конфигурацию, а не production.

Проверка из второго окна (тот же актуальный IP):

```powershell
$ip = '192.168.1.10' # фактический IPv4 ПК
Invoke-RestMethod "http://${ip}:18005/healthz"
```

Если IP изменился, пересобрать QA с новым значением. При блокировке Windows Firewall разрешить только TCP 18005 для профиля Private и LocalSubnet; не отключать брандмауэр. Не использовать HTTP LAN на публичном Wi-Fi.

## 3. Android: сборка, проверки, установка

Требуются Android SDK 36, platform-tools, JDK 21 (для текущего рабочего окружения), корректный `HealtApp-front/local.properties` с `sdk.dir`. При первом запуске Gradle требуется сеть для зависимостей; после кеширования можно добавить `--offline`.

```powershell
cd C:\Project\HealthApp-v5\HealtApp-front
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jdk-21" # или свой путь к JDK
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$ip = '192.168.1.10' # фактический IPv4 ПК
.\gradlew.bat "-PhealthappUiAudit=true" "-PhealthappQaLanAddress=$ip" :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb install -r .\app\build\ui-audit\outputs\apk\debug\app-debug.apk
```

При нескольких устройствах использовать `& $adb -s <serial> install -r ...`. APK лежит по указанному пути, обычная debug/production сборка не заменяется. `-r` сохраняет данные установленного QA-пакета. После установки открыть HealthApp QA на телефоне. Для ежедневного использования провод не нужен: backend на ПК должен работать, телефон — находиться в той же сети. Для беспроводной установки включить «Беспроводная отладка» Android и выполнить `adb pair IP:порт_сопряжения`, затем `adb connect IP:порт_отладки` (это разные порты, отображаемые Android).

Вариант USB: запускать QA на `127.0.0.1` (без `-LanAddress`) и собирать без `-PhealthappQaLanAddress`, затем `adb reverse tcp:18005 tcp:18005`. Не запускать одновременно два сервера на 18005.

## 4. Локальный ИИ и письма

Ollama используется только на `127.0.0.1:11434`, проверка `ollama list`; если сервер не запущен, в отдельном окне `ollama serve`. Существующий QA профиль уже задаёт установленные модели; не скачивать новые, если они уже есть. SMTP включается только через существующие приватные настройки QA. Не публиковать пароль приложения, токены, ключи или реальные адреса пользователей и не добавлять их в репозиторий. Если локальный профиль утерян, настройка SMTP выполняется заново с отдельным паролем приложения.

## 5. Чистый dev (другой ПК, новые данные)

Альтернативная обычная среда, порт 8001, без существующего QA-профиля. Следовать [LAUNCH_RU.md](LAUNCH_RU.md) и `.env.example`; установить зависимости в отдельной venv. Не направлять эту среду на действующую базу. Для отдельной QA на новом компьютере нужен отдельный SQLite-профиль, длинные случайные ключи и собственные локальные настройки. Не копировать production `.env`.

## 6. Проверенный checkpoint

На 22.12.2026 код приложения `eb6ef13`: 210 Android unit-тестов, lint и сборка успешно; QA APK установлен; предыдущий backend regression suite — 438 passed, 4 skipped, после него изменения Android-only. Физическая проверка всех сценариев, PostgreSQL и production deployment не заявлены. Подробности — `PROJECT_STATUS.md` и `docs/audit/product-quality/ITERATION_34_REGISTRATION_EMPTY_DIARY_QA.md`.
