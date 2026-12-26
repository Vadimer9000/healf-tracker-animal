from __future__ import annotations

import asyncio
import hashlib
import os
import uuid
from pathlib import Path

import aiosqlite
from fastapi import APIRouter, Depends, File, Header, Response, UploadFile, status
from fastapi.responses import FileResponse

from app.config import (
    ALLOWED_AUDIO_EXTENSIONS,
    ALLOWED_DOCUMENT_EXTENSIONS,
    ALLOWED_MIME_EXTENSIONS,
    Settings,
    get_settings,
)
from app.db import db_transaction, get_db
from app.errors import AppError
from app.premium import AccessContext, require_premium
from app.schemas import FileUploadResponse
from app.security import SlidingRateLimiter
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/files", tags=["files"])
_upload_limiter = SlidingRateLimiter()


def normalize_provider_mime(mime_type: str) -> str:
    lower = (mime_type or "").split(";", 1)[0].strip().lower()
    if lower in ("audio/m4a", "audio/x-m4a"):
        return "audio/mp4"
    if lower == "audio/x-wav":
        return "audio/wav"
    return lower


def detect_valid_magic(data: bytes, mime_type: str) -> bool:
    if mime_type == "image/jpeg":
        return data.startswith(b"\xff\xd8\xff")
    if mime_type == "image/png":
        return data.startswith(b"\x89PNG\r\n\x1a\n")
    if mime_type == "image/webp":
        return len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP"
    if mime_type == "application/pdf":
        return data.startswith(b"%PDF-")
    if mime_type in ("audio/mp4", "audio/m4a", "audio/x-m4a"):
        return len(data) >= 12 and data[4:8] == b"ftyp"
    if mime_type == "audio/aac":
        return (
            (len(data) >= 2 and data[0] == 0xFF and (data[1] & 0xF0) == 0xF0)
            or (len(data) >= 12 and data[4:8] == b"ftyp")
        )
    if mime_type == "audio/ogg":
        return data.startswith(b"OggS")
    if mime_type == "audio/webm":
        return data.startswith(b"\x1a\x45\xdf\xa3")
    if mime_type in ("audio/wav", "audio/x-wav"):
        return len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WAVE"
    if mime_type == "audio/mpeg":
        return data.startswith(b"ID3") or (
            len(data) >= 2 and data[0] == 0xFF and (data[1] & 0xE0) == 0xE0
        )
    return False


async def read_and_validate_upload(
    upload: UploadFile,
    max_bytes: int,
    allowed_extensions: dict[str, str] | None = None,
) -> tuple[bytes, str, str]:
    allowed = allowed_extensions or ALLOWED_MIME_EXTENSIONS
    mime_type = (upload.content_type or "").split(";", 1)[0].strip().lower()
    if mime_type not in allowed:
        if allowed is ALLOWED_AUDIO_EXTENSIONS:
            hint = "Разрешены аудио M4A/MP4, AAC, OGG, WebM, WAV и MP3."
        elif allowed is ALLOWED_DOCUMENT_EXTENSIONS:
            hint = "Разрешены JPEG, PNG, WebP и PDF."
        else:
            hint = "Разрешены JPEG, PNG, WebP, PDF и аудио M4A/MP4/AAC/OGG/WebM/WAV/MP3."
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "UNSUPPORTED_MEDIA_TYPE",
            f"Неподдерживаемый формат файла: {mime_type or 'unknown'}. {hint}",
        )

    chunks: list[bytes] = []
    total = 0
    chunk_size = 64 * 1024
    while True:
        chunk = await upload.read(chunk_size)
        if not chunk:
            break
        total += len(chunk)
        if total > max_bytes:
            raise AppError(
                status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                "FILE_TOO_LARGE",
                f"Размер файла превышает допустимый лимит ({max_bytes // (1024 * 1024)} МБ)",
            )
        chunks.append(chunk)

    data = b"".join(chunks)
    if not data:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "EMPTY_FILE",
            "Загруженный файл пуст",
        )
    if not detect_valid_magic(data, mime_type):
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_FILE_SIGNATURE",
            "Содержимое файла не соответствует заявленному формату",
        )

    original_name = os.path.basename(upload.filename or f"file{ALLOWED_MIME_EXTENSIONS[mime_type]}")[:180]
    return data, mime_type, original_name


def _resolve_safe_path(uploads_root: Path, rel_path: str) -> Path:
    root_resolved = uploads_root.resolve()
    candidate = (root_resolved / rel_path).resolve()
    if not candidate.is_relative_to(root_resolved):
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_FILE_PATH",
            "Некорректный путь к файлу",
        )
    return candidate


@router.post("", response_model=FileUploadResponse, status_code=status.HTTP_201_CREATED)
async def upload_file(
    file: UploadFile = File(...),
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> FileUploadResponse:
    _upload_limiter.check(
        f"upload:{ctx.user['id']}",
        settings.file_upload_rate_limit_per_minute,
        error_code="UPLOAD_RATE_LIMITED",
        message="Слишком много загрузок файлов. Попробуйте немного позже.",
    )
    data, mime_type, original_name = await read_and_validate_upload(
        file, settings.max_upload_bytes
    )
    sha256_hex = hashlib.sha256(data).hexdigest()
    household_id = ctx.user["household_id"]

    async with db.execute(
        """
        SELECT file_id, sha256, mime_type, size_bytes, original_name, created_at
        FROM stored_files
        WHERE household_id = ? AND sha256 = ?
        LIMIT 1
        """,
        (household_id, sha256_hex),
    ) as cur:
        existing = await cur.fetchone()

    if existing is not None:
        return FileUploadResponse(
            fileId=existing["file_id"],
            sha256=existing["sha256"],
            mimeType=existing["mime_type"],
            sizeBytes=int(existing["size_bytes"]),
            originalName=existing["original_name"],
            deduplicated=True,
            createdAt=int(existing["created_at"]),
        )

    async with db.execute(
        "SELECT COALESCE(SUM(size_bytes), 0) AS hh_bytes FROM stored_files WHERE household_id = ?",
        (household_id,),
    ) as cur:
        hh_bytes = int((await cur.fetchone())["hh_bytes"])
    if hh_bytes + len(data) > settings.max_household_storage_bytes:
        raise AppError(
            status.HTTP_507_INSUFFICIENT_STORAGE,
            "HOUSEHOLD_STORAGE_FULL",
            f"Достигнут лимит хранилища семьи ({settings.max_household_storage_mb} МБ)",
        )

    async with db.execute(
        "SELECT COALESCE(SUM(size_bytes), 0) AS total_bytes FROM stored_files"
    ) as cur:
        total_bytes = int((await cur.fetchone())["total_bytes"])
    if total_bytes + len(data) > settings.max_total_storage_bytes:
        raise AppError(
            status.HTTP_507_INSUFFICIENT_STORAGE,
            "SERVER_STORAGE_FULL",
            "На сервере недостаточно места для сохранения файла",
        )

    file_id = str(uuid.uuid4())
    ext = ALLOWED_MIME_EXTENSIONS[mime_type]
    rel_path = f"{household_id}/{file_id}{ext}"
    abs_path = _resolve_safe_path(settings.uploads_path, rel_path)
    await asyncio.to_thread(lambda: (abs_path.parent.mkdir(parents=True, exist_ok=True), abs_path.write_bytes(data)))

    ts = now_ms()
    try:
        async with db_transaction(db):
            await db.execute(
                """
                INSERT INTO stored_files (
                    file_id, household_id, sha256, mime_type, size_bytes,
                    original_name, storage_rel_path, uploaded_by_user_id, created_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    file_id,
                    household_id,
                    sha256_hex,
                    mime_type,
                    len(data),
                    original_name,
                    rel_path,
                    ctx.user["id"],
                    ts,
                ),
            )
    except Exception:
        await asyncio.to_thread(lambda: abs_path.unlink(missing_ok=True))
        raise

    return FileUploadResponse(
        fileId=file_id,
        sha256=sha256_hex,
        mimeType=mime_type,
        sizeBytes=len(data),
        originalName=original_name,
        deduplicated=False,
        createdAt=ts,
    )


@router.get("/{file_id}")
async def download_file(
    file_id: str,
    if_none_match: str | None = Header(default=None, alias="If-None-Match"),
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> Response:
    async with db.execute(
        """
        SELECT file_id, household_id, sha256, mime_type, original_name, storage_rel_path
        FROM stored_files
        WHERE file_id = ? AND household_id = ?
        """,
        (file_id, ctx.user["household_id"]),
    ) as cur:
        row = await cur.fetchone()

    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "FILE_NOT_FOUND",
            "Файл не найден",
        )

    etag = f'"{row["sha256"]}"'
    if if_none_match and if_none_match.strip() == etag:
        return Response(status_code=status.HTTP_304_NOT_MODIFIED, headers={"ETag": etag})

    abs_path = _resolve_safe_path(settings.uploads_path, row["storage_rel_path"])
    if not abs_path.is_file():
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "FILE_MISSING_ON_DISK",
            "Файл отсутствует в хранилище",
        )

    return FileResponse(
        path=str(abs_path),
        media_type=row["mime_type"],
        headers={
            "ETag": etag,
            "Cache-Control": "private, max-age=86400",
            "X-Content-Type-Options": "nosniff",
        },
    )
