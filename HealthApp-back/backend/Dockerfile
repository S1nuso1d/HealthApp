FROM python:3.12-slim

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential libpq-dev \
    tesseract-ocr tesseract-ocr-rus tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .

# Не root: при взломе приложения у процесса не будет прав на весь контейнер.
# /app/uploads — аватары и фото еды; в compose сюда монтируется именованный том.
RUN useradd --system --uid 10001 app \
    && mkdir -p /app/uploads \
    && chown -R app:app /app/uploads
USER app

ENV PYTHONUNBUFFERED=1
EXPOSE 8001

CMD ["sh", "-c", "alembic upgrade head && uvicorn app.main:app --host 0.0.0.0 --port 8001"]
