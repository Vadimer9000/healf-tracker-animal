from __future__ import annotations

import hashlib
import os
import uuid
from pathlib import Path

import aiosqlite
from fastapi import APIRouter, Depends, File, Header, Response, UploadFile, status
from fastapi.responses import FileResponse

from app.config import ALLOWED_MIME_EXTENSIONS, Settings, get_settings
from app.db import get_db
from app.errors import AppError
from app.premium import AccessContext, require_premium
from app.schemas import FileUploadResponse
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/files", tags=["files"])


def detect_valid_magic(data: bytes, mime_type: str) -> bool:
    if mime_type == "image/jpeg":
        return data.startswith(b"\xff\xd8\xff")
    if mime_type == "image/png":
        return data.startswith(b"\x89PNG\r\n\x1a\n")
    if mime_type == "image/webp":
        return len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP"
    if mime_type == "application/pdf":
        return data.startswith(b"%PDF-")
    return False


async def read_and_validate_upload(
    upload: UploadFile,
    max_bytes: int,
) -> tuple[bytes, str, str]:
    mime_type = (upload.content_type or "").split(";", 1)[0].strip().lower()
    if mime_type not in ALLOWED_MIME_EXTENSIONS:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "UNSUPPORTED_MEDIA_TYPE",
            f"Неподдерживаемый формат файла: {mime_type or 'unknown'}. "
            "Разрешены JPEG, PNG, WebP и PDF.",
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

    file_id = str(uuid.uuid4())
    ext = ALLOWED_MIME_EXTENSIONS[mime_type]
    rel_path = f"{household_id}/{file_id}{ext}"
    abs_path = _resolve_safe_path(settings.uploads_path, rel_path)
    abs_path.parent.mkdir(parents=True, exist_ok=True)
    abs_path.write_bytes(data)

    ts = now_ms()
    try:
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
        await db.commit()
    except Exception:
        abs_path.unlink(missing_ok=True)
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
        },
    )
