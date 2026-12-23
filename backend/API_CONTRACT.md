# PetPulse API Contract (для интеграции в Android — Этап 6Б)

Базовый URL: `https://<your-domain>` (локально внутри сервера: `http://127.0.0.1:8085`).

## Общие правила

- **Формат времени:** все timestamp — UTC epoch milliseconds (`Long` в Kotlin), кроме `timesOfDayMinutes` (`0..1439`).
- **Авторизация:** `Authorization: Bearer <accessToken>` (кроме `/health`, `/v1/auth/register`, `/v1/auth/login`, `/v1/auth/refresh`, `/v1/auth/logout`, `/v1/admin/*`).
- **Admin API:** заголовок `X-Admin-Token: <ADMIN_TOKEN>`. Если `ADMIN_TOKEN` пуст, все `/v1/admin/*` возвращают `503 ADMIN_DISABLED`.
- **Единый формат ошибок:**
  ```json
  {
    "code": "PREMIUM_REQUIRED",
    "message": "Функция доступна в Premium-подписке"
  }
  ```

### Ключевые коды ошибок

| HTTP | `code` | Когда возникает |
|---|---|---|
| 400 | `INVALID_ENTITY_TYPE` | В `/v1/sync` передан `entityType` вне списка 14 таблиц |
| 400 | `OWNER_CANNOT_LEAVE` | Владелец пытается покинуть домохозяйство с другими участниками |
| 400 | `UNSUPPORTED_MEDIA_TYPE` | Файл не JPEG/PNG/WebP/PDF |
| 400 | `INVALID_FILE_SIGNATURE` | Содержимое файла не совпадает с MIME |
| 401 | `UNAUTHORIZED` / `INVALID_TOKEN` / `TOKEN_EXPIRED` | Нет или недействителен access-токен |
| 401 | `INVALID_CREDENTIALS` | Неверный email или пароль |
| 401 | `TOKEN_REVOKED` | Повторная попытка использовать уже ротированный/отозванный refresh-токен |
| 403 | `PREMIUM_REQUIRED` | Нет активного Premium у пользователя или владельца его домохозяйства |
| 404 | `FILE_NOT_FOUND` | Файл не найден или принадлежит чужому домохозяйству |
| 409 | `EMAIL_ALREADY_EXISTS` | Повторная регистрация email |
| 409 | `INVITE_ALREADY_USED` | Инвайт-код уже использован |
| 410 | `INVITE_EXPIRED` | Срок действия инвайт-кода истёк (24 ч) |
| 413 | `FILE_TOO_LARGE` | Файл больше `MAX_UPLOAD_MB` (по умолчанию 10 МБ) |
| 422 | `VALIDATION_ERROR` | Ошибка валидации Pydantic |
| 429 | `AI_QUOTA_EXCEEDED` | Исчерпана месячная квота ИИ |
| 502 | `AI_PROVIDER_ERROR` / `AI_INVALID_RESPONSE` / `AI_SCHEMA_MISMATCH` | Ошибка ответа ИИ-провайдера |
| 503 | `AI_NOT_CONFIGURED` | Не задан `AI_API_KEY` |
| 503 | `ADMIN_DISABLED` | Не задан `ADMIN_TOKEN` |

---

## Сверка enum-значений с Android

### 14 допустимых `entityType` для `/v1/sync` (из `PetPulseBackupPayload`)

1. `pets`
2. `weightRecords`
3. `temperatureRecords`
4. `breathingRecords`
5. `symptomLogs`
6. `treatmentEpisodes`
7. `medicationSchedules`
8. `preventativeRecords`
9. `foodProfiles`
10. `foodTransitions`
11. `taskActionLogs`
12. `vetClinics`
13. `vetDoctors`
14. `vetVisits`

### Enum-ы в `proposedMedications` (сверено с Kotlin-кодом)

- **`dosageUnitName`** (сверено с `MicroDosageLogic.kt` -> `enum class DosageUnit`):
  - `"ML"`, `"TABLET"`, `"DROP"`, `"GRAM"`
  - **Внимание:** именно единственное число **`DROP`** и **`GRAM`** (не `DROPS` / `GRAMS`!).
- **`route`** (`CareModels.kt` -> `MedicationRoute`):
  - `"ORAL"`, `"INJECTION"`, `"DROPS_EYES_EARS"`, `"TOPICAL"`, `"INHALATION"`, `"OTHER"`
- **`pattern`** (`CareModels.kt` -> `SchedulePattern`):
  - `"DAILY_FIXED_TIMES"`, `"INTERVAL_HOURS"`, `"EVERY_N_DAYS"`
- **`priority`** (`CareModels.kt` -> `ReminderPriority`):
  - `"CRITICAL"`, `"REGULAR"`, `"ADVANCE"`

---

## 1. Health

### `GET /health`
Ответ `200`:
```json
{
  "status": "ok",
  "db": "ok",
  "serverTime": 1735000000000
}
```

---

## 2. Авторизация (`/v1/auth/*`)

### `POST /v1/auth/register` (`201 Created`)
Запрос:
```json
{
  "email": "anna@example.com",
  "password": "StrongPassword123",
  "displayName": "Анна",
  "householdName": "Семья Анны"
}
```
Ответ `201`:
```json
{
  "accessToken": "<jwt>",
  "refreshToken": "<opaque-token>",
  "tokenType": "bearer",
  "expiresInSeconds": 3600,
  "user": {
    "id": "uuid",
    "email": "anna@example.com",
    "displayName": "Анна",
    "householdId": "uuid",
    "createdAt": 1735000000000,
    "updatedAt": 1735000000000,
    "isPremium": false,
    "premiumUntil": null,
    "aiQuotaLimit": 50,
    "aiQuotaUsedThisMonth": 0,
    "aiQuotaRemaining": 50,
    "premiumStatus": {
      "isPremium": false,
      "hasOwnPremium": false,
      "inheritedFromHouseholdOwner": false,
      "premiumUntil": null,
      "aiQuotaLimit": 50,
      "aiQuotaUsedThisMonth": 0,
      "aiQuotaRemaining": 50,
      "quotaScope": "USER"
    },
    "household": {
      "id": "uuid",
      "name": "Семья Анны",
      "ownerUserId": "uuid",
      "members": [
        { "id": "uuid", "displayName": "Анна", "email": "anna@example.com", "isOwner": true }
      ],
      "activeInviteCode": null,
      "activeInviteExpiresAt": null
    }
  }
}
```

### `POST /v1/auth/login` (`200 OK`)
Запрос: `{ "email": "anna@example.com", "password": "StrongPassword123" }`  
Ответ: тот же формат `AuthTokensResponse`.

### `POST /v1/auth/refresh` (`200 OK`)
Запрос: `{ "refreshToken": "<opaque-token>" }`  
Ответ: новый `AuthTokensResponse` (старый refresh-токен сразу помечается `revoked=1`).

### `POST /v1/auth/logout` (`200 OK`)
Запрос: `{ "refreshToken": "<opaque-token>" }`  
Ответ: `{ "status": "ok" }`.

### `GET /v1/auth/me` (`200 OK`, Bearer)
Ответ: объект `UserProfile` (как поле `user` выше).

**Правило семейного Premium и ИИ-квоты:**
- Если у пользователя активен личный Premium (`hasOwnPremium: true`), используется его `aiQuotaLimit`, учёт расхода по `user_id` (`quotaScope: "USER"`).
- Если пользователь унаследовал Premium от владельца домохозяйства (`inheritedFromHouseholdOwner: true`), используется лимит владельца и общий расход домохозяйства (`quotaScope: "HOUSEHOLD"`).

---

## 3. Admin API (`/v1/admin/*`, заголовок `X-Admin-Token`)

### `POST /v1/admin/premium/grant`
Запрос: `{ "email": "anna@example.com", "days": 365, "aiQuota": 50 }` (или `"lifetime": true`).

### `POST /v1/admin/premium/revoke`
Запрос: `{ "email": "anna@example.com" }`.

### `GET /v1/admin/users`
Ответ: `{ "users": [ ... ] }`.

---

## 4. Семейный доступ (`/v1/households/*`)

### `GET /v1/households/current` (Premium)
Возвращает `HouseholdSummary`.

### `POST /v1/households/invite` (Premium, `201 Created`)
Ответ:
```json
{
  "code": "AB23CD",
  "householdId": "uuid",
  "expiresAt": 1735086400000
}
```
Код состоит из 6 символов верхнего регистра без `0/O/1/I`, действует 24 часа.

### `POST /v1/households/join` (Bearer)
Запрос: `{ "code": "AB23CD" }`  
Пользователь переходит в целевое домохозяйство (допускается вход free-аккаунта в Premium-домохозяйство по действующему коду). После успеха Android-клиент должен сбросить `lastSyncAt = 0` и выполнить `/v1/sync`.

### `POST /v1/households/leave` (Premium)
Выводит участника из чужого домохозяйства и создаёт новое личное. Владелец с другими участниками получает `400 OWNER_CANNOT_LEAVE`.

---

## 5. Delta-Sync (`POST /v1/sync`, Premium)

Запрос:
```json
{
  "sinceServerTs": 0,
  "changes": [
    {
      "entityType": "pets",
      "uuid": "pet-1",
      "updatedAt": 1735000000000,
      "isDeleted": false,
      "payload": { "uuid": "pet-1", "name": "Барсик", "species": "CAT", "updatedAt": 1735000000000 }
    }
  ]
}
```
Ответ `200`:
```json
{
  "serverTime": 1735000000123,
  "acceptedUuids": ["pet-1"],
  "changes": [
    {
      "entityType": "weightRecords",
      "uuid": "w-2",
      "updatedAt": 1735000000050,
      "isDeleted": false,
      "payload": { "uuid": "w-2", "petUuid": "pet-1", "weightGrams": 4200.0 },
      "serverModifiedAt": 1735000000100
    }
  ]
}
```
- LWW-правило: `incoming.updatedAt >= existing.updated_at` перезаписывает запись на сервере.
- Если серверная запись новее (`existing.updated_at > incoming.updatedAt`), она **не перезаписывается** и обязательно возвращается в `changes`, чтобы клиент обновился до неё.
- Сохраняйте `serverTime` как новый курсор `sinceServerTs`.

---

## 6. Файлы (`/v1/files/*`, Premium)

### `POST /v1/files` (`201 Created`, multipart/form-data)
Поле формы: `file` (JPEG / PNG / WebP / PDF, до `MAX_UPLOAD_MB`).  
Ответ:
```json
{
  "fileId": "uuid",
  "sha256": "...",
  "mimeType": "image/jpeg",
  "sizeBytes": 123456,
  "originalName": "analysis.jpg",
  "deduplicated": false,
  "createdAt": 1735000000000
}
```
При повторной загрузке идентичного файла в том же домохозяйстве возвращается существующий `fileId` с `deduplicated: true`.

### `GET /v1/files/{fileId}` (Premium)
Возвращает бинарное содержимое файла с `Content-Type` и `ETag: "<sha256>"`. Поддерживает `If-None-Match` (`304 Not Modified`).

---

## 7. ИИ-модуль (`/v1/ai/*`, Premium + месячная квота)

### `POST /v1/ai/analyze-document` (`multipart/form-data`)
Поля формы:
- `petContextJson` (JSON-строка `PetContext`):
  ```json
  {
    "name": "Буся",
    "species": "RAT",
    "ageText": "1 г. 4 мес.",
    "weightGrams": 410,
    "allergies": null,
    "chronicConditions": "Микоплазмоз",
    "currentMedications": ["Юнидокс Солютаб"]
  }
  ```
- `files` — от 1 до 5 файлов (JPEG/PNG/WebP/PDF).

Ответ `200`:
```json
{
  "documentType": "PRESCRIPTION",
  "summary": "Назначен антибактериальный и противовоспалительный курс на 14 дней.",
  "diagnosis": "Респираторный синдром",
  "labParameters": [],
  "proposedMedications": [
    {
      "medicationName": "Энрофлоксацин 2.5%",
      "dosageValue": 0.16,
      "dosageUnitName": "ML",
      "dosageDisplay": "0.16 мл",
      "route": "ORAL",
      "pattern": "DAILY_FIXED_TIMES",
      "timesOfDayMinutes": [540, 1260],
      "intervalHours": null,
      "intervalDays": null,
      "durationDays": 14,
      "priority": "CRITICAL",
      "instructions": "Строго после еды"
    }
  ],
  "speciesRisks": [
    {
      "severity": "WARNING",
      "title": "Контроль микродозы",
      "detail": "Сверьте расчёт дозы по фактическому весу 410 г с врачом."
    }
  ],
  "watchFor48h": ["Усиление одышки или хрипов", "Отказ от еды и воды"],
  "questionsForVet": ["Нужно ли корректировать дозу при снижении веса?"],
  "disclaimer": "Ответ сформирован ИИ исключительно в справочных целях...",
  "quotaRemaining": 49
}
```

### `POST /v1/ai/anamnesis` (`application/json`)
Запрос:
```json
{
  "pet": {
    "name": "Буся",
    "species": "RAT",
    "ageText": "1 г. 4 мес.",
    "weightGrams": 410,
    "chronicConditions": "Микоплазмоз",
    "currentMedications": ["Юнидокс Солютаб"]
  },
  "periodDays": 30,
  "weightSummary": "Снижение с 435 г до 410 г (-5.7%)",
  "temperatureSummary": "37.8–38.2 °C (норма)",
  "breathingSummary": "Спящий ЧДД 125–140/мин (выше нормы 70–115)",
  "symptoms": ["Порфирин", "Чихание / хрипы"],
  "medications": ["Юнидокс Солютаб 1/16 табл 2р/д"],
  "foodSummary": "Аппетит снижен последние 3 дня",
  "recentVisits": ["2026-12-01: осмотр ратолога, рентген без выраженного отёка"],
  "ownerQuestion": "Нужна ли коррекция терапии?"
}
```
Ответ `200`:
```json
{
  "clinicalSummary": "Крыса, 1 г. 4 мес., вес 410 г (-5.7% за 30 дней)...",
  "keyTrends": ["Снижение массы на 5.7% за месяц", "Повышение ЧДД во сне выше 115/мин"],
  "redFlags": ["Потеря веса > 3% для крысы", "Рост ЧДД во сне"],
  "questionsForVet": ["Нужен ли повторный рентген грудной клетки?"],
  "disclaimer": "Ответ сформирован ИИ исключительно в справочных целях...",
  "quotaRemaining": 48
}
```
