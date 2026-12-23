from __future__ import annotations

import json

import aiosqlite
from fastapi import APIRouter, Depends, status

from app.config import SYNC_ENTITY_TYPES_SET
from app.db import get_db
from app.errors import AppError
from app.premium import AccessContext, require_premium
from app.schemas import SyncChangeItem, SyncRequest, SyncResponse
from app.time_utils import now_ms

router = APIRouter(prefix="/v1", tags=["sync"])


@router.post("/sync", response_model=SyncResponse)
async def delta_sync(
    body: SyncRequest,
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
) -> SyncResponse:
    for item in body.changes:
        if item.entityType not in SYNC_ENTITY_TYPES_SET:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "INVALID_ENTITY_TYPE",
                f"Недопустимый тип сущности: {item.entityType}",
            )

    household_id = ctx.user["household_id"]
    user_id = ctx.user["id"]
    since_ts = body.sinceServerTs

    accepted_uuids: list[str] = []
    accepted_pairs: set[tuple[str, str]] = set()
    conflict_rows: dict[tuple[str, str], SyncChangeItem] = {}

    await db.execute("BEGIN IMMEDIATE")
    try:
        async with db.execute(
            "SELECT MAX(server_modified_at) AS max_ts FROM sync_records WHERE household_id = ?",
            (household_id,),
        ) as cur:
            max_row = await cur.fetchone()
        max_existing = int(max_row["max_ts"]) if (max_row and max_row["max_ts"] is not None) else 0

        write_server_ts = max(now_ms(), since_ts + 1, max_existing + 1)
        did_write = False

        for item in body.changes:
            key = (item.entityType, item.uuid)
            async with db.execute(
                """
                SELECT updated_at, is_deleted, payload_json, server_modified_at
                FROM sync_records
                WHERE household_id = ? AND entity_type = ? AND uuid = ?
                """,
                (household_id, item.entityType, item.uuid),
            ) as cur:
                existing = await cur.fetchone()

            if existing is None or item.updatedAt >= int(existing["updated_at"]):
                payload_str = json.dumps(item.payload, ensure_ascii=False, separators=(",", ":"))
                is_del_int = 1 if item.isDeleted else 0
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
                        household_id,
                        item.entityType,
                        item.uuid,
                        item.updatedAt,
                        is_del_int,
                        payload_str,
                        write_server_ts,
                        user_id,
                    ),
                )
                did_write = True
                accepted_uuids.append(item.uuid)
                accepted_pairs.add(key)
                conflict_rows.pop(key, None)
            else:
                # Server version is strictly newer (LWW by updatedAt) -> return it to client
                conflict_rows[key] = SyncChangeItem(
                    entityType=item.entityType,
                    uuid=item.uuid,
                    updatedAt=int(existing["updated_at"]),
                    isDeleted=bool(existing["is_deleted"]),
                    payload=json.loads(existing["payload_json"]),
                    serverModifiedAt=int(existing["server_modified_at"]),
                )

        async with db.execute(
            """
            SELECT entity_type, uuid, updated_at, is_deleted, payload_json, server_modified_at
            FROM sync_records
            WHERE household_id = ? AND server_modified_at > ?
            ORDER BY server_modified_at ASC, entity_type ASC, uuid ASC
            """,
            (household_id, since_ts),
        ) as cur:
            delta_rows = await cur.fetchall()

        await db.execute("COMMIT")
    except Exception:
        await db.execute("ROLLBACK")
        raise

    changes_by_key: dict[tuple[str, str], SyncChangeItem] = {}
    for row in delta_rows:
        key = (row["entity_type"], row["uuid"])
        if key in accepted_pairs:
            continue
        changes_by_key[key] = SyncChangeItem(
            entityType=row["entity_type"],
            uuid=row["uuid"],
            updatedAt=int(row["updated_at"]),
            isDeleted=bool(row["is_deleted"]),
            payload=json.loads(row["payload_json"]),
            serverModifiedAt=int(row["server_modified_at"]),
        )

    for key, conflict_item in conflict_rows.items():
        if key not in accepted_pairs and key not in changes_by_key:
            changes_by_key[key] = conflict_item

    response_server_time = write_server_ts if did_write else max(max_existing, since_ts)
    return SyncResponse(
        serverTime=response_server_time,
        acceptedUuids=accepted_uuids,
        changes=list(changes_by_key.values()),
    )
