# PetPulse — Трекер здоровья домашних животных

Нативное Android-приложение на **Kotlin + Jetpack Compose + Material 3 + Hilt + DataStore + Haze (Liquid Glass)** для мультивидового контроля здоровья питомцев (кошки, собаки, крысы, морские свинки, попугаи и кастомные виды).

> **Этап 1:** фундамент проекта, CI/CD, дизайн-система *Warm Linen / Deep Sage Slate*, пользовательские настройки (DataStore), 7 кастомных контролов и интерактивная витрина `DesignShowcaseScreen`.

## Сборка в GitHub Actions

Локальная сборка не требуется — при push в `main` или ручном запуске (`workflow_dispatch`) воркфлоу `.github/workflows/build-and-deliver.yml`:
1. Декодирует `KEYSTORE_BASE64` в `app/release.keystore`.
2. Запускает `./gradlew testDebugUnitTest`.
3. Собирает подписанный minified APK `./gradlew assembleRelease`.
4. Переименовывает APK в `PetPulse-v<versionName>.apk`, публикует artifact и отправляет файл в Telegram.

## Необходимые секреты GitHub Actions (6 шт.)

Настраиваются в **Settings → Secrets and variables → Actions**:

| Секрет | Назначение |
| --- | --- |
| `KEYSTORE_BASE64` | Содержимое `release.keystore`, закодированное в Base64 (одной строкой) |
| `KEYSTORE_PASSWORD` | Пароль от хранилища ключей |
| `KEY_ALIAS` | Алиас ключа подписи (например, `petpulse`) |
| `KEY_PASSWORD` | Пароль от ключа подписи |
| `TG_BOT_TOKEN` | Токен Telegram-бота (от `@BotFather`) |
| `TG_CHAT_ID` | ID чата / пользователя для доставки APK |

## Генерация `release.keystore` и Base64

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias petpulse \
  -keyalg RSA -keysize 2048 -validity 10000

# Linux
base64 -w 0 release.keystore > release.keystore.b64

# macOS
base64 -i release.keystore | tr -d '\n' > release.keystore.b64
```

> Храните `release.keystore` и пароли в безопасном месте — они не должны попадать в git (уже добавлены в `.gitignore`). При `CI=true` сборка без секретов подписи намеренно завершается ошибкой.
