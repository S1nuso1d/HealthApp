#!/usr/bin/env bash
# Запуск backend без Docker (режим разработки, база SQLite). Linux / macOS.
# Использование: bash scripts/start-dev.sh
set -euo pipefail
cd "$(dirname "$0")/../backend"

if ! command -v python3 >/dev/null 2>&1; then
  echo "Python 3 не найден. Установите Python 3.12." >&2
  exit 1
fi

[ -d .venv ] || { echo "Создаю виртуальное окружение .venv ..."; python3 -m venv .venv; }
# shellcheck disable=SC1091
source .venv/bin/activate

echo "Устанавливаю зависимости (в первый раз это занимает несколько минут) ..."
python -m pip install --upgrade pip >/dev/null
pip install -r requirements.txt

if [ ! -f .env ]; then
  cp .env.example .env
  echo "Создан backend/.env из .env.example."
fi

echo
echo "Запускаю API: http://localhost:8001   Документация: http://localhost:8001/docs"
echo "Код подтверждения при регистрации появится в этом окне. Остановить сервер: Ctrl+C"
echo
exec uvicorn app.main:app --host 0.0.0.0 --port 8001 --reload
