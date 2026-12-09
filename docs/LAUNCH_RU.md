# Как запустить HealthApp: пошаговая инструкция

Инструкция написана для Windows (PowerShell). Команды для Linux и macOS даны рядом.
Блоки «Что вы увидите» показывают **примерный** вид консоли: номера процессов, время, пути и версии у вас будут другими.
Если вывод заметно отличается и в нём есть слова `ERROR`, `Traceback` или `failed`, переходите к разделу «Если что-то пошло не так» в конце.

---

## 0. Что нужно установить

| Что | Зачем | Где взять |
|---|---|---|
| **Python 3.12** | запуск backend | python.org. При установке поставьте галочку **Add python.exe to PATH** |
| **Android Studio** (свежая версия) | сборка и запуск приложения | developer.android.com/studio. В SDK Manager установите **Android SDK Platform 36** |
| **Docker Desktop** | только для пути А (backend + PostgreSQL одной командой) | docker.com |
| **Tesseract OCR** | необязательно: распознавание фото этикеток. Для русских этикеток нужны данные языка `rus` | Windows: установщик «tesseract-ocr-w64-setup» (проект UB-Mannheim); Linux: `sudo apt install tesseract-ocr tesseract-ocr-rus` |

Проверьте, что Python и Docker доступны (PowerShell):

```powershell
python --version
docker --version
```

Что вы увидите:

```
Python 3.12.x
Docker version 2x.x.x, build xxxxxxx
```

Если PowerShell пишет, что выполнение скриптов запрещено, один раз выполните в этом же окне:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
```

---

## 1. Два способа запустить backend

| | Путь Б. Без Docker (режим разработки) | Путь А. Docker + PostgreSQL |
|---|---|---|
| База данных | файл SQLite, ничего ставить не нужно | PostgreSQL в контейнере |
| Документация API | есть: http://localhost:8001/docs | **скрыта** (режим production) |
| Код подтверждения при регистрации | печатается в консоль сервера | если почта настроена (Brevo или SMTP) — письмом; если нет — печатается в логе контейнера: `docker compose logs -f api` |
| Подходит | чтобы попробовать и разрабатывать | чтобы проверить «как в бою» |

**Если вы запускаете впервые, берите путь Б:** он проще, документация API открыта, а код подтверждения виден прямо в окне сервера. Путь А нужен, чтобы проверить работу «как в бою».

---

## 2. Путь Б. Backend без Docker (рекомендуется для начала)

### 2.1. Одной командой (Windows)

```powershell
cd путь\к\HealthApp-back
powershell -ExecutionPolicy Bypass -File .\scripts\start-dev.ps1
```

Скрипт сам создаст виртуальное окружение, установит зависимости, создаст файл `backend\.env` и запустит сервер.
Первый запуск занимает несколько минут (скачиваются numpy, pandas, scikit-learn и другие библиотеки).

### 2.2. Вручную (Windows PowerShell)

```powershell
cd путь\к\HealthApp-back\backend
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload
```

### 2.2а. Вручную (Linux / macOS)

```bash
cd путь/к/HealthApp-back/backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload
```

Или одной командой: `bash scripts/start-dev.sh`.

### Что вы увидите при установке зависимостей

```
(.venv) PS C:\...\backend> pip install -r requirements.txt
Collecting fastapi==...
...
Successfully installed fastapi-... numpy-... pandas-... scikit-learn-... uvicorn-... (и ещё несколько десятков пакетов)
```

В начале строки появляется `(.venv)`: окружение активно.

### Что вы увидите после запуска сервера

```
INFO:     Will watch for changes in these directories: ['C:\\...\\backend']
INFO:     Uvicorn running on http://0.0.0.0:8001 (Press CTRL+C to quit)
INFO:     Started reloader process [12345] using StatReload
INFO:     Started server process [23456]
INFO:     Waiting for application startup.
2026-10-29 12:00:00,123 INFO     [-] app.main: ...                  <- строки приложения (время, уровень, request_id, модуль)
INFO:     Application startup complete.
```

Главное: строки `Uvicorn running on http://0.0.0.0:8001` и `Application startup complete.` Сервер работает, окно **не закрывайте**.
Остановить сервер: **Ctrl + C**.

Строки приложения в режиме разработки могут содержать предупреждения вида `конфигурация: ...`. Например, что не настроена почта или задан ключ по умолчанию. Для локального запуска это нормально.

### Проверка

Откройте второе окно PowerShell:

```powershell
curl http://localhost:8001/healthz
```

Что вы увидите:

```
{"status":"ok","version":"1.1.0","environment":"dev","database":"ok"}
```

В браузере откройте **http://localhost:8001/docs**: должна открыться интерактивная документация API (Swagger).

---

## 3. Путь А. Backend в Docker (PostgreSQL)

Нужен запущенный **Docker Desktop** (значок кита в трее, статус «Running»).

```powershell
cd путь\к\HealthApp-back
powershell -ExecutionPolicy Bypass -File .\scripts\start-api.ps1
```

При первом запуске скрипт создаст файл `.env.compose` со случайными `SECRET_KEY`, `DATA_ENCRYPTION_KEY` и `POSTGRES_PASSWORD` (образец — файл `.env.compose.example`; вручную его создавать не нужно). Пароль базы больше не «healthapp» по умолчанию.
**Сохраните этот файл:** потеряете `DATA_ENCRYPTION_KEY`, и подключения сторонних сервисов придётся делать заново. Пароль PostgreSQL задаётся при первом создании базы; если у вас уже есть база со старым паролем, скрипт сохранит прежний пароль и напомнит его сменить (команда — в `.env.compose.example`).

По умолчанию API в Docker слушает только этот компьютер (`API_BIND=127.0.0.1`): эмулятор и USB с `adb reverse` работают. Чтобы открыть API телефону по Wi-Fi, задайте в `.env.compose` `API_BIND=0.0.0.0` и перезапустите.

Что вы увидите:

```
Created .env.compose with new SECRET_KEY
[+] Building ...
...
 ✔ Container healthapp-back-db-1   Healthy
 ✔ Container healthapp-back-api-1  Started
API: http://localhost:8001/healthz
```

Имена контейнеров зависят от имени папки.

### Смотреть логи

```powershell
docker compose logs -f api
```

При первом запуске база создаётся миграциями; в логе будут строки вида:

```
INFO  [alembic.runtime.migration] Context impl PostgresqlImpl.
INFO  [alembic.runtime.migration] Will assume transactional DDL.
INFO  [alembic.runtime.migration] Running upgrade  -> 0001_initial, ...
INFO  [alembic.runtime.migration] Running upgrade 0001_initial -> 0002_schema_catch_up, ...
INFO  [alembic.runtime.migration] Running upgrade 0002_schema_catch_up -> 0003_day_tags, ...
INFO  [alembic.runtime.migration] Running upgrade 0003_day_tags -> 0004_composite_indexes, ...
INFO  [alembic.runtime.migration] Running upgrade 0004_composite_indexes -> 0005_idempotency_keys, ...
INFO:     Application startup complete.
```

### Проверка

```powershell
curl http://localhost:8001/healthz
```

```
{"status":"ok","version":"1.1.0","environment":"production","database":"ok"}
```

### Остановка и сброс

| Команда | Что делает |
|---|---|
| `docker compose down` | останавливает контейнеры, **данные сохраняются** |
| `docker compose down -v` | останавливает и **удаляет базу и загруженные фото**. Осторожно! После этого `.env.compose` с новым паролем создаст пустую базу заново |

---

## 4. Регистрация в приложении (путь Б)

1. В приложении нажмите «Регистрация», введите email и пароль.
2. Посмотрите в окно, где запущен сервер (для Docker — `docker compose logs -f api`). Там появится строка:

```
[HealthApp mail dev] Код подтверждения для you@example.com: 123456 (действует 15 мин.)
```

3. Введите шесть цифр в приложении.

Так же для сброса пароля: `[HealthApp mail dev] Код сброса пароля для you@example.com: 123456`.
Если в `.env` настроена реальная почта (Brevo или SMTP), код придёт письмом, а в консоль не печатается: так сделано намеренно, чтобы коды не попадали в логи.

---

## 5. Запуск Android-приложения

### 5.1. Подготовка

1. Откройте **Android Studio** → **Open** → выберите папку `HealtApp-front`.
2. Дождитесь завершения **Gradle sync** (полоса прогресса внизу; в первый раз 3–10 минут).
3. Скопируйте `local.properties.example` в `local.properties` (в той же папке) и отредактируйте:

| Ключ | Значение |
|---|---|
| `sdk.dir` | путь к Android SDK. Android Studio обычно подставляет его сама |
| `API_BASE_URL` | адрес backend для debug-сборки (см. ниже) |
| `PROD_API_BASE_URL` | адрес для release; обязательно `https://…`, иначе release-сборка остановится |

### 5.2. Какой адрес указать в `API_BASE_URL`

| Где запускаете приложение | Адрес | Дополнительно |
|---|---|---|
| **Эмулятор Android** | `http://10.0.2.2:8001/` | `10.0.2.2` — это «компьютер» глазами эмулятора |
| **Телефон по USB** | `http://127.0.0.1:8001/` | перед запуском выполните `.\scripts\adb-reverse-api.ps1` (в папке `HealtApp-front`) |
| **Телефон по Wi-Fi** | `http://IP-компьютера:8001/` | телефон и компьютер в одной сети; сервер запущен с `--host 0.0.0.0`; Windows может спросить про брандмауэр: разрешите |

Для USB включите на телефоне «Отладку по USB» (Настройки → Для разработчиков). Скрипт `adb-reverse-api.ps1` при успехе печатает:

```
OK. Текущий reverse:
host-20 tcp:8001 tcp:8001
```

После **каждого** переподключения кабеля скрипт нужно запускать заново.

### 5.3. Запуск

В Android Studio выберите устройство (эмулятор или телефон) и нажмите зелёный треугольник **Run ▶**.

Или из командной строки (в папке `HealtApp-front`):

```powershell
.\gradlew.bat assembleDebug
```

Что вы увидите в конце сборки:

```
BUILD SUCCESSFUL in 1m 23s
```

Установить собранное приложение на подключённое устройство:

```powershell
.\gradlew.bat installDebug
```

После запуска откроется экран входа. Если backend запущен правильно, регистрация дойдёт до экрана с кодом.

---

## 6. Миграции базы данных вручную (обычно не нужно)

В режиме production (Docker) миграции выполняются автоматически при старте. Чтобы выполнить их вручную, из папки `backend` (с активным `.venv`):

```powershell
alembic upgrade head
```

Что вы увидите: строки `Running upgrade ...` для тех миграций, которые ещё не применены (до `0005_idempotency_keys`). Если все уже применены, строк `Running upgrade` не будет. Повторный запуск безопасен.

Какая версия применена сейчас:

```powershell
alembic current
```

Для боевой базы **сначала сделайте копию**.

---

## 7. Тесты (по желанию)

Из папки `backend` с активным `.venv`:

```powershell
pip install pytest
pytest -q
```

Что вы увидите: ряд точек и итоговую строку вида `NN passed in 1x.xxs`. Строки `failed` или `error` пришлите разработчику вместе с текстом ошибки.
Тесты фото этикеток пропускаются (`skipped`), если не установлен Tesseract: это нормально.

Тесты Android (папка `HealtApp-front`):

```powershell
.\gradlew.bat testDebugUnitTest
```

---

## 8. Как остановить и начать заново

| Нужно | Команда |
|---|---|
| Остановить сервер (путь Б) | **Ctrl + C** в его окне |
| Выйти из виртуального окружения | `deactivate` |
| Сбросить базу SQLite (путь Б) | остановите сервер и удалите файл `backend\healthapp.db` (все данные пропадут) |
| Остановить Docker | `docker compose down` |
| Удалить данные Docker | `docker compose down -v` |

---

## 9. Если что-то пошло не так

| Что видите | Причина и что делать |
|---|---|
| `python` не найден | Python не в PATH. Переустановите с галочкой **Add python.exe to PATH** и откройте новое окно PowerShell |
| «выполнение сценариев отключено» при активации `.venv` | выполните `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` и повторите |
| `pip` долго «Building wheel» или падает на `scikit-learn`, `numpy`, `pandas` | нужен Python **3.12** (3.14 пока может не подходить); обновите pip: `python -m pip install --upgrade pip` |
| `[Errno 10048]` / «порт 8001 уже занят» | найдите процесс: `netstat -ano \| findstr :8001`, закройте его или запустите на другом порту: `--port 8002` (и поправьте `API_BASE_URL`) |
| `Cannot connect to the Docker daemon` | запустите Docker Desktop и дождитесь статуса «Running» |
| `variable is not set: SECRET_KEY` или `POSTGRES_PASSWORD` (Docker) | запускайте через `scripts\start-api.ps1`: он создаёт `.env.compose` и передаёт ключи |
| API в Docker не подключается к базе после обновления (`password authentication failed`) | база была создана со старым паролем, а в `.env.compose` указан другой. Верните прежний (`POSTGRES_PASSWORD=healthapp`) или смените пароль в самой базе командой из `.env.compose.example` |
| В Docker письмо с кодом не приходит | если почта не настроена, код печатается в логе: `docker compose logs -f api` (строка `[HealthApp mail dev] Код подтверждения ...`). Чтобы коды приходили письмом, задайте `BREVO_API_KEY` или `SMTP_*` в `.env.compose` |
| Контейнер `api` сразу завершается, в логе `APP_ENV=production, но конфигурация небезопасна` | сервер намеренно не стартует с небезопасными значениями: в списке ниже этой строки указано, что исправить (например, слишком короткий `SECRET_KEY`) |
| `/docs` отвечает 404 | в production документация скрыта (путь А) |
| Android: `SDK location not found` | в `local.properties` укажите правильный `sdk.dir` |
| Android: `Unsupported class file major version` или ошибка JDK | в Android Studio: Settings → Build Tools → Gradle → **Gradle JDK** = встроенный JDK (JetBrains Runtime 21) |
| Android: приложение пишет «нет соединения» | backend не запущен или неверный `API_BASE_URL`. Эмулятор → `10.0.2.2`; USB → `127.0.0.1` и скрипт `adb-reverse-api.ps1` |
| Android: `Cleartext HTTP traffic not permitted` | это release-сборка (в ней разрешён только https) или адрес не из списка debug. Используйте debug-сборку |
| Release-сборка: «PROD_API_BASE_URL должен начинаться с https://» | так задумано: в `local.properties` укажите https-адрес |
| Код подтверждения не приходит | путь Б: смотрите окно сервера, код печатается там. Лимит: 3 запроса кода на один email за 15 минут. При превышении ответ 429, подождите |
| Приложение просит «Обновить приложение» (ответ 426) | в `.env` задан `APP_MIN_VERSION_CODE` выше версии установленного приложения. Верните `0` или соберите приложение новее |
| `alembic ... Can't locate revision` | база создана другой версией проекта. Для разработки удалите `healthapp.db`; для боевой базы пришлите вывод `alembic current` |

### Сообщить об ошибке

Скопируйте из консоли сервера **весь** блок вокруг `Traceback` или `ERROR` и приложите:
1. версию Python (`python --version`);
2. способ запуска (путь А или Б, эмулятор или телефон);
3. что нажимали в приложении, когда ошибка появилась.

Не присылайте файлы `.env`, `.env.compose`, `local.properties` и ключи: в них секреты.
