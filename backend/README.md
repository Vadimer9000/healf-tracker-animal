# PetPulse Backend (ARM64)

Лёгкий self-hosted бэкенд для экосистемы **PetPulse (`com.petpulse.tracker`)**:
FastAPI + SQLite (WAL) + локальное хранилище файлов + ИИ-модуль анализа ветдокументов и сборки анамнеза.

Спроектирован для ARM64 SBC (`rk3318-box`, 4 ГБ RAM): без PostgreSQL/Redis/MinIO и без компиляции C/Rust-зависимостей (пароли хэшируются через стандартный `hashlib.scrypt`).

## Быстрый старт (Docker Compose)

```bash
cd backend
cp .env.example .env
# Заполните JWT_SECRET, ADMIN_TOKEN и AI_API_KEY
nano .env

docker compose up -d --build
```

Проверка:

```bash
curl -s http://127.0.0.1:8085/health
```

Контейнер слушает **только** `127.0.0.1:8085` (порт 8000 внутри), лимит памяти — `256m`, данные хранятся в `./data/petpulse.db` и `./data/uploads/`.

## Пример настройки Caddy (reverse proxy)

```caddyfile
api.petpulse.example.com {
    reverse_proxy 127.0.0.1:8085
}
```

## Управление Premium (CLI)

```bash
# Выдать Premium на 365 дней с лимитом 50 ИИ-запросов в месяц
docker exec -it petpulse-api python -m app.cli grant-premium user@example.com --days 365 --ai-quota 50

# Выдать бессрочный Premium
docker exec -it petpulse-api python -m app.cli grant-premium user@example.com --lifetime --ai-quota 100

# Отозвать Premium
docker exec -it petpulse-api python -m app.cli revoke-premium user@example.com

# Посмотреть список пользователей и расход квоты
docker exec -it petpulse-api python -m app.cli list-users
```

## Тесты и контракт

- Полный контракт для Android (Этап 6Б): [`API_CONTRACT.md`](./API_CONTRACT.md)
- Автотесты:
  ```bash
  pip install -r requirements-dev.txt
  pytest
  ```
