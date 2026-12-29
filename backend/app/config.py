from __future__ import annotations

from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict

# Strict whitelist matching all 19 record lists synced with Android PetPulse
SYNC_ENTITY_TYPES: tuple[str, ...] = (
    "pets",
    "weightRecords",
    "temperatureRecords",
    "breathingRecords",
    "symptomLogs",
    "treatmentEpisodes",
    "medicationSchedules",
    "preventativeRecords",
    "foodProfiles",
    "foodTransitions",
    "taskActionLogs",
    "vetClinics",
    "vetDoctors",
    "vetVisits",
    "aiChatThreads",
    "aiChatMessages",
    "aiChangeLogs",
    "customMetrics",
    "customMetricRecords",
)
SYNC_ENTITY_TYPES_SET: frozenset[str] = frozenset(SYNC_ENTITY_TYPES)

ALLOWED_DOCUMENT_EXTENSIONS: dict[str, str] = {
    "image/jpeg": ".jpg",
    "image/png": ".png",
    "image/webp": ".webp",
    "application/pdf": ".pdf",
}

ALLOWED_AUDIO_EXTENSIONS: dict[str, str] = {
    "audio/mp4": ".m4a",
    "audio/m4a": ".m4a",
    "audio/x-m4a": ".m4a",
    "audio/aac": ".aac",
    "audio/ogg": ".ogg",
    "audio/webm": ".webm",
    "audio/wav": ".wav",
    "audio/x-wav": ".wav",
    "audio/mpeg": ".mp3",
}

ALLOWED_MIME_EXTENSIONS: dict[str, str] = {
    **ALLOWED_DOCUMENT_EXTENSIONS,
    **ALLOWED_AUDIO_EXTENSIONS,
}

INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
INVITE_CODE_LENGTH = 6
INVITE_TTL_MS = 24 * 60 * 60 * 1000


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    jwt_secret: str = Field(default="dev-insecure-change-me-in-production")
    environment: Literal["dev", "development", "test", "production"] = Field(default="production")
    admin_token: str = Field(default="")
    admin_emails: str = Field(default="v181101@gmail.com")

    database_path: str = Field(default="/data/petpulse.db")
    uploads_dir: str = Field(default="/data/uploads")

    access_token_minutes: int = Field(default=1440, ge=1)
    # Default 100 years so sessions stay active until explicit logout / logout-all / password reset
    refresh_token_days: int = Field(default=36500, ge=0)

    ai_provider: Literal["gemini", "openai_compatible"] = Field(default="gemini")
    ai_api_key: str = Field(default="")
    ai_model: str = Field(default="gemini-2.5-flash")
    ai_fallback_models: str = Field(
        default="gemini-2.5-flash-lite,gemini-2.0-flash,gemini-flash-lite-latest"
    )
    ai_base_url: str = Field(default="")
    ai_proxy_url: str = Field(default="")
    ai_timeout_seconds: int = Field(default=60, ge=5, le=300)
    ai_total_budget_seconds: int = Field(default=180, ge=15, le=600)

    default_ai_monthly_quota: int = Field(default=50, ge=0)
    free_ai_trial_limit: int = Field(default=3, ge=0, le=50)
    free_ai_trial_per_ip_limit: int = Field(default=6, ge=0, le=200)
    max_household_members: int = Field(default=2, ge=1, le=20)
    household_member_cooldown_days: int = Field(default=30, ge=0, le=365)
    entitlements_private_key_pem: str = Field(default="")
    entitlements_token_ttl_hours: int = Field(default=168, ge=1, le=720)
    max_upload_mb: int = Field(default=10, ge=1, le=50)
    max_total_ai_upload_mb: int = Field(default=20, ge=1, le=100)
    max_household_storage_mb: int = Field(default=500, ge=10, le=10000)
    max_total_storage_gb: float = Field(default=5.0, ge=0.1, le=100.0)
    ai_rate_limit_per_minute: int = Field(default=12, ge=1, le=120)
    auth_rate_limit_per_minute: int = Field(default=20, ge=1, le=300)
    file_upload_rate_limit_per_minute: int = Field(default=60, ge=1, le=600)

    # SMTP settings for password recovery emails
    smtp_host: str = Field(default="")
    smtp_port: int = Field(default=587, ge=1, le=65535)
    smtp_username: str = Field(default="")
    smtp_password: str = Field(default="")
    smtp_from_email: str = Field(default="")
    smtp_use_tls: bool = Field(default=True)
    smtp_use_ssl: bool = Field(default=False)
    password_reset_ttl_minutes: int = Field(default=15, ge=5, le=120)
    password_reset_max_attempts: int = Field(default=5, ge=1, le=10)

    @property
    def parsed_admin_emails(self) -> set[str]:
        return {
            raw.strip().lower()
            for raw in self.admin_emails.split(",")
            if raw.strip()
        }

    @property
    def smtp_configured(self) -> bool:
        return bool(self.smtp_host.strip() and (self.smtp_from_email.strip() or self.smtp_username.strip()))

    @property
    def parsed_ai_fallback_models(self) -> list[str]:
        primary = self.ai_model.strip()
        seen: set[str] = {primary} if primary else set()
        out: list[str] = []
        for raw in self.ai_fallback_models.split(","):
            model = raw.strip()
            if not model or model in seen:
                continue
            seen.add(model)
            out.append(model)
        return out

    @property
    def max_upload_bytes(self) -> int:
        return self.max_upload_mb * 1024 * 1024

    @property
    def max_total_ai_upload_bytes(self) -> int:
        return self.max_total_ai_upload_mb * 1024 * 1024

    @property
    def max_household_storage_bytes(self) -> int:
        return self.max_household_storage_mb * 1024 * 1024

    @property
    def max_total_storage_bytes(self) -> int:
        return int(self.max_total_storage_gb * 1024 * 1024 * 1024)

    @property
    def db_path(self) -> Path:
        return Path(self.database_path)

    @property
    def uploads_path(self) -> Path:
        return Path(self.uploads_dir)


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    return Settings()
