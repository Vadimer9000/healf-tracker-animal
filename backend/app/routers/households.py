from __future__ import annotations

import asyncio
import json
import shutil
import uuid
from pathlib import Path
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, status

from app.config import INVITE_TTL_MS, Settings, get_settings
from app.db import db_transaction, get_db
from app.errors import AppError
from app.premium import AccessContext, is_flag_active, require_premium
from app.routers.auth import build_household_summary
from app.schemas import HouseholdInviteResponse, HouseholdJoinRequest, HouseholdSummary
from app.security import generate_invite_code, get_current_user
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/households", tags=["households"])

_PET_SCOPED_ENTITY_TYPES: frozenset[str] = frozenset(
    {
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
        "vetVisits",
        "customMetrics",
        "customMetricRecords",
    }
)


def _rewrite_file_ids(payload_str: str, id_map: dict[str, str]) -> str:
    updated = payload_str
    for old_id, new_id in id_map.items():
        if old_id and old_id != new_id and old_id in updated:
            updated = updated.replace(old_id, new_id)
    return updated


def _safe_disk_path(uploads_root: Path, rel_path: str) -> Path | None:
    root_resolved = uploads_root.resolve()
    candidate = (root_resolved / rel_path).resolve()
    if not candidate.is_relative_to(root_resolved):
        return None
    return candidate


def _ensure_pet_owner(payload_json: str, default_owner_id: str) -> str:
    try:
        obj = json.loads(payload_json)
        if not isinstance(obj, dict):
            return payload_json
        owner = obj.get("ownerUserId")
        if not isinstance(owner, str) or not owner.strip():
            obj["ownerUserId"] = default_owner_id
            return json.dumps(obj, ensure_ascii=False, separators=(",", ":"))
    except Exception:
        return payload_json
    return payload_json


def _effective_pet_owner(payload_json: str, fallback_owner_id: str) -> str:
    try:
        obj = json.loads(payload_json)
        if isinstance(obj, dict):
            owner = obj.get("ownerUserId")
            if isinstance(owner, str) and owner.strip():
                return owner.strip()
    except Exception:
        pass
    return fallback_owner_id


def _apply_fs_ops(
    uploads_root: Path,
    moves: list[tuple[str, str]],
    copies: list[tuple[str, str]],
    deletes: list[str],
    cleanup_dir: str | None = None,
) -> None:
    for old_rel, new_rel in moves:
        src = _safe_disk_path(uploads_root, old_rel)
        dst = _safe_disk_path(uploads_root, new_rel)
        if src and dst and src.is_file() and src != dst:
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(src), str(dst))
    for old_rel, new_rel in copies:
        src = _safe_disk_path(uploads_root, old_rel)
        dst = _safe_disk_path(uploads_root, new_rel)
        if src and dst and src.is_file() and src != dst:
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(str(src), str(dst))
    for rel in deletes:
        path = _safe_disk_path(uploads_root, rel)
        if path and path.is_file():
            path.unlink(missing_ok=True)
    if cleanup_dir:
        d = _safe_disk_path(uploads_root, cleanup_dir)
        if d and d.is_dir():
            shutil.rmtree(d, ignore_errors=True)


@router.get("/current", response_model=HouseholdSummary)
async def get_current_household(
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> HouseholdSummary:
    return await build_household_summary(db, ctx.user["household_id"], settings=settings)


@router.post("/invite", response_model=HouseholdInviteResponse, status_code=status.HTTP_201_CREATED)
async def create_invite(
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> HouseholdInviteResponse:
    ts = now_ms()
    expires_at = ts + INVITE_TTL_MS
    household_id = ctx.user["household_id"]
    user_id = ctx.user["id"]
    max_members = max(1, int(settings.max_household_members))
    cooldown_ms = max(0, int(settings.household_member_cooldown_days)) * 86_400_000

    for _ in range(10):
        code = generate_invite_code()
        try:
            async with db_transaction(db):
                async with db.execute(
                    "SELECT COUNT(*) AS cnt FROM users WHERE household_id = ?",
                    (household_id,),
                ) as cur:
                    member_count = int((await cur.fetchone())["cnt"])
                if member_count >= max_members:
                    raise AppError(
                        status.HTTP_409_CONFLICT,
                        "HOUSEHOLD_FULL",
                        f"В семье может быть не более {max_members} участников",
                    )

                async with db.execute(
                    "SELECT last_member_removed_at FROM households WHERE id = ?",
                    (household_id,),
                ) as cur:
                    hh_row = await cur.fetchone()
                if (
                    hh_row is not None
                    and hh_row["last_member_removed_at"]
                    and cooldown_ms > 0
                    and int(hh_row["last_member_removed_at"]) + cooldown_ms > ts
                ):
                    until = int(hh_row["last_member_removed_at"]) + cooldown_ms
                    days_left = max(1, (until - ts + 86_399_999) // 86_400_000)
                    raise AppError(
                        status.HTTP_409_CONFLICT,
                        "HOUSEHOLD_COOLDOWN_ACTIVE",
                        f"Заменить второго участника семьи можно через {days_left} дн.",
                    )

                # Strictly 1 active invite code per household at a time
                await db.execute(
                    "DELETE FROM household_invites WHERE household_id = ? AND used_by_user_id IS NULL",
                    (household_id,),
                )
                await db.execute(
                    """
                    INSERT INTO household_invites (
                        code, household_id, created_by_user_id, expires_at, used_by_user_id, used_at
                    )
                    VALUES (?, ?, ?, ?, NULL, NULL)
                    """,
                    (code, household_id, user_id, expires_at),
                )
            return HouseholdInviteResponse(
                code=code,
                householdId=household_id,
                expiresAt=expires_at,
            )
        except aiosqlite.IntegrityError:
            continue

    raise AppError(
        status.HTTP_500_INTERNAL_SERVER_ERROR,
        "INVITE_GENERATION_FAILED",
        "Не удалось сгенерировать уникальный код приглашения",
    )


@router.post("/join", response_model=HouseholdSummary)
async def join_household(
    body: HouseholdJoinRequest,
    user: dict = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> HouseholdSummary:
    """Join a household using a 6-character invite code.

    Merges all pets, records, files, and AI history from the joining user's solo household
    into the target household while preserving each pet's ownerUserId.
    """
    ts = now_ms()
    code = body.code
    fs_moves: list[tuple[str, str]] = []
    fs_deletes: list[str] = []
    cleanup_old_hh_dir: str | None = None

    async with db_transaction(db):
        async with db.execute(
            """
            SELECT i.code, i.household_id, i.expires_at, i.used_by_user_id,
                   h.owner_user_id, h.last_member_removed_at
            FROM household_invites i
            JOIN households h ON h.id = i.household_id
            WHERE i.code = ?
            """,
            (code,),
        ) as cur:
            invite = await cur.fetchone()

        if invite is None:
            raise AppError(
                status.HTTP_404_NOT_FOUND,
                "INVITE_NOT_FOUND",
                "Код приглашения не найден",
            )
        if invite["used_by_user_id"] is not None:
            raise AppError(
                status.HTTP_409_CONFLICT,
                "INVITE_ALREADY_USED",
                "Код приглашения уже был использован",
            )
        if int(invite["expires_at"]) <= ts:
            raise AppError(
                status.HTTP_410_GONE,
                "INVITE_EXPIRED",
                "Срок действия кода приглашения истёк",
            )

        target_hh_id = invite["household_id"]
        max_members = max(1, int(settings.max_household_members))
        cooldown_ms = max(0, int(settings.household_member_cooldown_days)) * 86_400_000

        # Anti-abuse: enforce user cooldown after leaving a household
        user_last_left = user.get("last_household_left_at")
        if user_last_left and cooldown_ms > 0 and int(user_last_left) + cooldown_ms > ts:
            until = int(user_last_left) + cooldown_ms
            days_left = max(1, (until - ts + 86_399_999) // 86_400_000)
            raise AppError(
                status.HTTP_409_CONFLICT,
                "USER_HOUSEHOLD_COOLDOWN_ACTIVE",
                f"Вы недавно вышли из семьи. Вступить в новую можно через {days_left} дн.",
            )

        # Anti-abuse: enforce target household cooldown after member removal
        hh_last_removed = invite["last_member_removed_at"]
        if hh_last_removed and cooldown_ms > 0 and int(hh_last_removed) + cooldown_ms > ts:
            until = int(hh_last_removed) + cooldown_ms
            days_left = max(1, (until - ts + 86_399_999) // 86_400_000)
            raise AppError(
                status.HTTP_409_CONFLICT,
                "HOUSEHOLD_COOLDOWN_ACTIVE",
                f"Заменить второго участника семьи можно через {days_left} дн.",
            )

        # Atomic check of household member limit inside BEGIN IMMEDIATE transaction
        async with db.execute(
            "SELECT id, is_premium, premium_until FROM users WHERE household_id = ?",
            (target_hh_id,),
        ) as cur:
            target_members = await cur.fetchall()
        if len(target_members) >= max_members:
            raise AppError(
                status.HTTP_409_CONFLICT,
                "HOUSEHOLD_FULL",
                f"В семье может быть не более {max_members} участников",
            )

        target_has_premium = any(
            is_flag_active(m["is_premium"], m["premium_until"], ts)
            for m in target_members
        )
        user_own_active = is_flag_active(user["is_premium"], user["premium_until"], ts)
        if not (target_has_premium or user_own_active):
            raise AppError(
                status.HTTP_403_FORBIDDEN,
                "PREMIUM_REQUIRED",
                "Функция доступна в Premium-подписке",
            )

        current_hh_id = user["household_id"]
        if target_hh_id == current_hh_id:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "ALREADY_IN_HOUSEHOLD",
                "Вы уже состоите в этом домохозяйстве",
            )

        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (current_hh_id,),
        ) as cur:
            cur_hh = await cur.fetchone()
        async with db.execute(
            "SELECT COUNT(*) AS cnt FROM users WHERE household_id = ?",
            (current_hh_id,),
        ) as cur:
            cnt_row = await cur.fetchone()
        current_member_count = int(cnt_row["cnt"]) if cnt_row else 1

        if cur_hh is not None and cur_hh["owner_user_id"] == user["id"] and current_member_count > 1:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "OWNER_CANNOT_LEAVE",
                "Нельзя покинуть домохозяйство с другими участниками",
            )

        # Merge solo household's files, sync records, AI jobs and usage logs into target household
        if current_member_count <= 1:
            file_id_map: dict[str, str] = {}
            async with db.execute(
                "SELECT file_id, sha256, storage_rel_path FROM stored_files WHERE household_id = ?",
                (current_hh_id,),
            ) as cur:
                old_files = await cur.fetchall()

            async with db.execute(
                "SELECT file_id, sha256 FROM stored_files WHERE household_id = ?",
                (target_hh_id,),
            ) as cur:
                target_sha_to_id = {r["sha256"]: r["file_id"] for r in await cur.fetchall()}

            for frow in old_files:
                old_fid = frow["file_id"]
                sha = frow["sha256"]
                old_rel = frow["storage_rel_path"]
                if sha in target_sha_to_id:
                    file_id_map[old_fid] = target_sha_to_id[sha]
                    fs_deletes.append(old_rel)
                    await db.execute("DELETE FROM stored_files WHERE file_id = ?", (old_fid,))
                else:
                    ext = Path(old_rel).suffix
                    new_rel = f"{target_hh_id}/{old_fid}{ext}"
                    fs_moves.append((old_rel, new_rel))
                    await db.execute(
                        "UPDATE stored_files SET household_id = ?, storage_rel_path = ? WHERE file_id = ?",
                        (target_hh_id, new_rel, old_fid),
                    )
                    target_sha_to_id[sha] = old_fid

            async with db.execute(
                "SELECT MAX(server_modified_at) AS max_ts FROM sync_records WHERE household_id = ?",
                (target_hh_id,),
            ) as cur:
                t_max_row = await cur.fetchone()
            next_ts = max(ts, (int(t_max_row["max_ts"]) if (t_max_row and t_max_row["max_ts"]) else 0) + 1)

            async with db.execute(
                """
                SELECT entity_type, uuid, updated_at, is_deleted, payload_json, updated_by_user_id
                FROM sync_records
                WHERE household_id = ?
                """,
                (current_hh_id,),
            ) as cur:
                old_records = await cur.fetchall()

            for rec in old_records:
                payload_str = rec["payload_json"]
                if file_id_map:
                    payload_str = _rewrite_file_ids(payload_str, file_id_map)
                if rec["entity_type"] == "pets":
                    payload_str = _ensure_pet_owner(payload_str, user["id"])
                async with db.execute(
                    """
                    SELECT updated_at FROM sync_records
                    WHERE household_id = ? AND entity_type = ? AND uuid = ?
                    """,
                    (target_hh_id, rec["entity_type"], rec["uuid"]),
                ) as cur:
                    existing_target = await cur.fetchone()
                if existing_target is None or int(rec["updated_at"]) >= int(existing_target["updated_at"]):
                    await db.execute(
                        """
                        INSERT INTO sync_records (
                            household_id, entity_type, uuid, updated_at, is_deleted,
                            payload_json, server_modified_at, updated_by_user_id
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(household_id, entity_type, uuid) DO UPDATE SET
                            updated_at = excluded.updated_at,
                            is_deleted = excluded.is_deleted,
                            payload_json = excluded.payload_json,
                            server_modified_at = excluded.server_modified_at,
                            updated_by_user_id = excluded.updated_by_user_id
                        """,
                        (
                            target_hh_id,
                            rec["entity_type"],
                            rec["uuid"],
                            int(rec["updated_at"]),
                            int(rec["is_deleted"]),
                            payload_str,
                            next_ts,
                            rec["updated_by_user_id"],
                        ),
                    )
                    next_ts += 1

            await db.execute(
                "UPDATE ai_jobs SET household_id = ? WHERE user_id = ? AND household_id = ?",
                (target_hh_id, user["id"], current_hh_id),
            )
            await db.execute(
                "UPDATE ai_usage_logs SET household_id = ? WHERE user_id = ? AND household_id = ?",
                (target_hh_id, user["id"], current_hh_id),
            )
            await db.execute("DELETE FROM sync_records WHERE household_id = ?", (current_hh_id,))
            await db.execute("DELETE FROM household_invites WHERE household_id = ?", (current_hh_id,))
            cleanup_old_hh_dir = current_hh_id

        await db.execute(
            "UPDATE users SET household_id = ?, updated_at = ? WHERE id = ?",
            (target_hh_id, ts, user["id"]),
        )
        await db.execute(
            "UPDATE household_invites SET used_by_user_id = ?, used_at = ? WHERE code = ?",
            (user["id"], ts, code),
        )
        await db.execute(
            "DELETE FROM household_invites WHERE household_id = ? AND used_by_user_id IS NULL AND code != ?",
            (target_hh_id, code),
        )
        if current_member_count <= 1:
            await db.execute("DELETE FROM households WHERE id = ?", (current_hh_id,))

    if fs_moves or fs_deletes or cleanup_old_hh_dir:
        await asyncio.to_thread(
            _apply_fs_ops,
            settings.uploads_path,
            fs_moves,
            [],
            fs_deletes,
            cleanup_old_hh_dir,
        )

    return await build_household_summary(db, target_hh_id, current_ms=ts, settings=settings)


@router.post("/leave", response_model=HouseholdSummary)
async def leave_household(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> HouseholdSummary:
    """Leave the current household and distribute pets strictly by ownerUserId.

    Pets owned by the leaving user (along with their vitals, care, food, visits, custom metrics,
    linked AI chats, and referenced files) move to a newly created personal household.
    Referenced clinics/doctors and files are copied so remaining members never see broken links.
    Tombstones are written in the old household so remaining devices drop moved pets on next sync.
    """
    current_hh_id = user["household_id"]
    leaving_user_id = user["id"]
    ts = now_ms()
    fs_copies: list[tuple[str, str]] = []

    async with db_transaction(db):
        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (current_hh_id,),
        ) as cur:
            cur_hh = await cur.fetchone()

        if cur_hh is None:
            raise AppError(
                status.HTTP_404_NOT_FOUND,
                "HOUSEHOLD_NOT_FOUND",
                "Домохозяйство не найдено",
            )

        hh_owner_id = cur_hh["owner_user_id"]
        async with db.execute(
            "SELECT COUNT(*) AS cnt FROM users WHERE household_id = ?",
            (current_hh_id,),
        ) as cur:
            cnt_row = await cur.fetchone()
        member_count = int(cnt_row["cnt"]) if cnt_row else 1

        if hh_owner_id == leaving_user_id and member_count > 1:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "OWNER_CANNOT_LEAVE",
                "Владелец не может покинуть домохозяйство, пока в нём есть другие участники",
            )
        if member_count <= 1:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "ALREADY_PERSONAL_HOUSEHOLD",
                "Вы уже находитесь в личном домохозяйстве",
            )

        new_hh_id = str(uuid.uuid4())
        new_hh_name = f"Семья {user['display_name']}"
        await db.execute(
            """
            INSERT INTO households (id, name, owner_user_id, created_at)
            VALUES (?, ?, ?, ?)
            """,
            (new_hh_id, new_hh_name, leaving_user_id, ts),
        )

        # Fetch all records in the shared household to classify moves vs copies
        async with db.execute(
            """
            SELECT entity_type, uuid, updated_at, is_deleted, payload_json, updated_by_user_id
            FROM sync_records
            WHERE household_id = ?
            """,
            (current_hh_id,),
        ) as cur:
            all_rows = await cur.fetchall()

        async with db.execute(
            "SELECT MAX(server_modified_at) AS max_ts FROM sync_records WHERE household_id = ?",
            (current_hh_id,),
        ) as cur:
            old_max_row = await cur.fetchone()
        old_next_ts = max(ts, (int(old_max_row["max_ts"]) if (old_max_row and old_max_row["max_ts"]) else 0) + 1)
        new_next_ts = ts

        leaving_pet_uuids: set[str] = set()
        for row in all_rows:
            if row["entity_type"] == "pets":
                owner = _effective_pet_owner(row["payload_json"], hh_owner_id)
                if owner == leaving_user_id:
                    leaving_pet_uuids.add(row["uuid"])

        leaving_thread_uuids: set[str] = set()
        for row in all_rows:
            if row["entity_type"] == "aiChatThreads":
                try:
                    obj = json.loads(row["payload_json"])
                except Exception:
                    obj = {}
                created_by = obj.get("createdByUserId") if isinstance(obj, dict) else None
                if created_by == leaving_user_id:
                    leaving_thread_uuids.add(row["uuid"])

        records_to_move: list[aiosqlite.Row] = []
        referenced_clinic_uuids: set[str] = set()
        referenced_doctor_uuids: set[str] = set()

        for row in all_rows:
            etype = row["entity_type"]
            try:
                obj = json.loads(row["payload_json"])
                if not isinstance(obj, dict):
                    obj = {}
            except Exception:
                obj = {}

            should_move = False
            if etype == "pets" and row["uuid"] in leaving_pet_uuids:
                should_move = True
            elif etype in _PET_SCOPED_ENTITY_TYPES:
                pet_uuid = obj.get("petUuid")
                if isinstance(pet_uuid, str) and pet_uuid in leaving_pet_uuids:
                    should_move = True
            elif etype == "aiChatThreads" and row["uuid"] in leaving_thread_uuids:
                should_move = True
            elif etype == "aiChatMessages":
                t_uuid = obj.get("threadUuid")
                if isinstance(t_uuid, str) and t_uuid in leaving_thread_uuids:
                    should_move = True
            elif etype == "aiChangeLogs":
                t_uuid = obj.get("threadUuid")
                p_uuid = obj.get("petUuid")
                if (isinstance(t_uuid, str) and t_uuid in leaving_thread_uuids) or (
                    isinstance(p_uuid, str) and p_uuid in leaving_pet_uuids
                ):
                    should_move = True

            if should_move:
                records_to_move.append(row)
                if etype == "vetVisits":
                    c_uuid = obj.get("clinicUuid")
                    d_uuid = obj.get("doctorUuid")
                    if isinstance(c_uuid, str) and c_uuid:
                        referenced_clinic_uuids.add(c_uuid)
                    if isinstance(d_uuid, str) and d_uuid:
                        referenced_doctor_uuids.add(d_uuid)

        # Include clinics referenced by referenced doctors
        records_to_copy: list[aiosqlite.Row] = []
        for row in all_rows:
            if row["entity_type"] == "vetDoctors" and row["uuid"] in referenced_doctor_uuids:
                records_to_copy.append(row)
                try:
                    obj = json.loads(row["payload_json"])
                    c_uuid = obj.get("clinicUuid") if isinstance(obj, dict) else None
                    if isinstance(c_uuid, str) and c_uuid:
                        referenced_clinic_uuids.add(c_uuid)
                except Exception:
                    pass
        for row in all_rows:
            if row["entity_type"] == "vetClinics" and row["uuid"] in referenced_clinic_uuids:
                records_to_copy.append(row)

        # Copy any stored_files referenced by moved/copied payloads with fresh file_ids (PK-safe)
        async with db.execute(
            """
            SELECT file_id, sha256, mime_type, size_bytes, original_name, storage_rel_path, uploaded_by_user_id
            FROM stored_files
            WHERE household_id = ?
            """,
            (current_hh_id,),
        ) as cur:
            hh_files = await cur.fetchall()

        combined_payloads_blob = "\n".join(r["payload_json"] for r in (*records_to_move, *records_to_copy))
        file_id_map: dict[str, str] = {}
        for frow in hh_files:
            old_fid = frow["file_id"]
            if old_fid in combined_payloads_blob:
                new_fid = str(uuid.uuid4())
                ext = Path(frow["storage_rel_path"]).suffix
                new_rel = f"{new_hh_id}/{new_fid}{ext}"
                fs_copies.append((frow["storage_rel_path"], new_rel))
                file_id_map[old_fid] = new_fid
                await db.execute(
                    """
                    INSERT INTO stored_files (
                        file_id, household_id, sha256, mime_type, size_bytes,
                        original_name, storage_rel_path, uploaded_by_user_id, created_at
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        new_fid,
                        new_hh_id,
                        frow["sha256"],
                        frow["mime_type"],
                        int(frow["size_bytes"]),
                        frow["original_name"],
                        new_rel,
                        leaving_user_id,
                        ts,
                    ),
                )

        # Insert moved records into new household and write tombstones in old household
        for rec in records_to_move:
            payload_str = rec["payload_json"]
            if file_id_map:
                payload_str = _rewrite_file_ids(payload_str, file_id_map)
            await db.execute(
                """
                INSERT INTO sync_records (
                    household_id, entity_type, uuid, updated_at, is_deleted,
                    payload_json, server_modified_at, updated_by_user_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    new_hh_id,
                    rec["entity_type"],
                    rec["uuid"],
                    int(rec["updated_at"]),
                    int(rec["is_deleted"]),
                    payload_str,
                    new_next_ts,
                    leaving_user_id,
                ),
            )
            new_next_ts += 1

            # Emit tombstone so remaining household members remove moved pets/records on next sync
            if int(rec["is_deleted"]) == 0:
                tombstone_updated_at = max(ts, int(rec["updated_at"]) + 1)
                tombstone_payload = rec["payload_json"]
                try:
                    t_obj = json.loads(tombstone_payload)
                    if isinstance(t_obj, dict):
                        t_obj["isDeleted"] = True
                        t_obj["updatedAt"] = tombstone_updated_at
                        tombstone_payload = json.dumps(t_obj, ensure_ascii=False, separators=(",", ":"))
                except Exception:
                    pass
                await db.execute(
                    """
                    UPDATE sync_records
                    SET updated_at = ?, is_deleted = 1, payload_json = ?,
                        server_modified_at = ?, updated_by_user_id = ?
                    WHERE household_id = ? AND entity_type = ? AND uuid = ?
                    """,
                    (
                        tombstone_updated_at,
                        tombstone_payload,
                        old_next_ts,
                        leaving_user_id,
                        current_hh_id,
                        rec["entity_type"],
                        rec["uuid"],
                    ),
                )
                old_next_ts += 1

        # Copy referenced clinics/doctors into new household without removing from old household
        for rec in records_to_copy:
            payload_str = rec["payload_json"]
            if file_id_map:
                payload_str = _rewrite_file_ids(payload_str, file_id_map)
            await db.execute(
                """
                INSERT INTO sync_records (
                    household_id, entity_type, uuid, updated_at, is_deleted,
                    payload_json, server_modified_at, updated_by_user_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(household_id, entity_type, uuid) DO NOTHING
                """,
                (
                    new_hh_id,
                    rec["entity_type"],
                    rec["uuid"],
                    int(rec["updated_at"]),
                    int(rec["is_deleted"]),
                    payload_str,
                    new_next_ts,
                    leaving_user_id,
                ),
            )
            new_next_ts += 1

        await db.execute(
            "UPDATE users SET household_id = ?, last_household_left_at = ?, updated_at = ? WHERE id = ?",
            (new_hh_id, ts, ts, leaving_user_id),
        )
        await db.execute(
            "UPDATE households SET last_member_removed_at = ? WHERE id = ?",
            (ts, current_hh_id),
        )
        await db.execute(
            "DELETE FROM household_invites WHERE household_id = ? AND used_by_user_id IS NULL",
            (current_hh_id,),
        )
        await db.execute(
            "UPDATE ai_jobs SET household_id = ? WHERE user_id = ? AND household_id = ?",
            (new_hh_id, leaving_user_id, current_hh_id),
        )

    if fs_copies:
        await asyncio.to_thread(_apply_fs_ops, settings.uploads_path, [], fs_copies, [], None)

    return await build_household_summary(db, new_hh_id, current_ms=ts, settings=settings)
