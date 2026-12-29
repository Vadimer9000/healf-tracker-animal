from __future__ import annotations

import asyncio
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager
from pathlib import Path
from weakref import WeakKeyDictionary

import aiosqlite
from fastapi import Request

_DB_LOCKS: WeakKeyDictionary[aiosqlite.Connection, asyncio.Lock] = WeakKeyDictionary()


def get_db_lock(conn: aiosqlite.Connection) -> asyncio.Lock:
    lock = _DB_LOCKS.get(conn)
    if lock is None:
        lock = asyncio.Lock()
        _DB_LOCKS[conn] = lock
    return lock


@asynccontextmanager
async def db_transaction(conn: aiosqlite.Connection) -> AsyncIterator[aiosqlite.Connection]:
    """Serialize all writes/transactions across HTTP handlers and background AI tasks
    sharing a single aiosqlite.Connection in autocommit (isolation_level=None) mode.
    """
    lock = get_db_lock(conn)
    async with lock:
        await conn.execute("BEGIN IMMEDIATE")
        try:
            yield conn
            await conn.execute("COMMIT")
        except BaseException:
            try:
                await conn.execute("ROLLBACK")
            except Exception:
                pass
            raise

SCHEMA_SQL = """
CREATE TABLE IF NOT EXISTS households (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    owner_user_id TEXT NOT NULL,
    last_member_removed_at INTEGER,
    created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    email TEXT NOT NULL UNIQUE,
    display_name TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    household_id TEXT NOT NULL,
    avatar_file_id TEXT,
    birth_date TEXT,
    is_premium INTEGER NOT NULL DEFAULT 0 CHECK (is_premium IN (0, 1)),
    premium_until INTEGER,
    ai_quota_limit INTEGER NOT NULL DEFAULT 50,
    is_admin INTEGER NOT NULL DEFAULT 0 CHECK (is_admin IN (0, 1)),
    is_blocked INTEGER NOT NULL DEFAULT 0 CHECK (is_blocked IN (0, 1)),
    blocked_reason TEXT,
    token_version INTEGER NOT NULL DEFAULT 1,
    last_household_left_at INTEGER,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (household_id) REFERENCES households(id)
);

CREATE INDEX IF NOT EXISTS idx_users_household_id ON users(household_id);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    token_hash TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    expires_at INTEGER NOT NULL,
    revoked INTEGER NOT NULL DEFAULT 0 CHECK (revoked IN (0, 1)),
    rotation_key_hash TEXT,
    replaced_by_hash TEXT,
    rotated_at INTEGER,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_id ON refresh_tokens(user_id);

CREATE TABLE IF NOT EXISTS household_invites (
    code TEXT PRIMARY KEY,
    household_id TEXT NOT NULL,
    created_by_user_id TEXT NOT NULL,
    expires_at INTEGER NOT NULL,
    used_by_user_id TEXT,
    used_at INTEGER,
    FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE CASCADE,
    FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (used_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_household_invites_household_id
    ON household_invites(household_id, expires_at);

CREATE TABLE IF NOT EXISTS sync_records (
    household_id TEXT NOT NULL,
    entity_type TEXT NOT NULL,
    uuid TEXT NOT NULL,
    updated_at INTEGER NOT NULL,
    is_deleted INTEGER NOT NULL DEFAULT 0 CHECK (is_deleted IN (0, 1)),
    payload_json TEXT NOT NULL,
    server_modified_at INTEGER NOT NULL,
    updated_by_user_id TEXT NOT NULL,
    PRIMARY KEY (household_id, entity_type, uuid),
    FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE CASCADE,
    FOREIGN KEY (updated_by_user_id) REFERENCES users(id)
);

CREATE INDEX IF NOT EXISTS idx_sync_records_household_cursor
    ON sync_records(household_id, server_modified_at);

CREATE TABLE IF NOT EXISTS stored_files (
    file_id TEXT PRIMARY KEY,
    household_id TEXT NOT NULL,
    sha256 TEXT NOT NULL,
    mime_type TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    original_name TEXT NOT NULL,
    storage_rel_path TEXT NOT NULL,
    uploaded_by_user_id TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE CASCADE,
    FOREIGN KEY (uploaded_by_user_id) REFERENCES users(id)
);

CREATE INDEX IF NOT EXISTS idx_stored_files_household_sha256
    ON stored_files(household_id, sha256);

CREATE TABLE IF NOT EXISTS ai_usage_logs (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    household_id TEXT NOT NULL,
    endpoint TEXT NOT NULL,
    month_key TEXT NOT NULL,
    pet_species TEXT,
    status TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_ai_usage_user_month_status
    ON ai_usage_logs(user_id, month_key, status);

CREATE INDEX IF NOT EXISTS idx_ai_usage_household_month_status
    ON ai_usage_logs(household_id, month_key, status);

CREATE TABLE IF NOT EXISTS password_reset_codes (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    email TEXT NOT NULL,
    code_hash TEXT NOT NULL,
    expires_at INTEGER NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    used_at INTEGER,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_password_reset_email_created
    ON password_reset_codes(email, created_at);

CREATE TABLE IF NOT EXISTS ai_jobs (
    id TEXT PRIMARY KEY,
    household_id TEXT NOT NULL,
    user_id TEXT NOT NULL,
    thread_uuid TEXT,
    client_message_id TEXT,
    kind TEXT NOT NULL DEFAULT 'chat',
    status TEXT NOT NULL DEFAULT 'QUEUED',
    result_json TEXT,
    error_code TEXT,
    error_message TEXT,
    quota_remaining INTEGER,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (household_id) REFERENCES households(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_ai_jobs_user_client_msg
    ON ai_jobs(user_id, client_message_id)
    WHERE client_message_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ai_jobs_household_updated
    ON ai_jobs(household_id, updated_at);

CREATE TABLE IF NOT EXISTS ai_trial_ledger (
    email_hash TEXT PRIMARY KEY,
    used_count INTEGER NOT NULL DEFAULT 0,
    last_used_at INTEGER NOT NULL,
    last_ip_hash TEXT
);

CREATE TABLE IF NOT EXISTS ai_trial_ip_usage (
    id TEXT PRIMARY KEY,
    ip_hash TEXT NOT NULL,
    created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_trial_ip_created
    ON ai_trial_ip_usage(ip_hash, created_at);

CREATE TABLE IF NOT EXISTS premium_adjustments (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    actor_user_id TEXT,
    days_added INTEGER NOT NULL,
    reason TEXT,
    previous_until INTEGER,
    new_until INTEGER,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_premium_adjustments_user_created
    ON premium_adjustments(user_id, created_at);

CREATE TABLE IF NOT EXISTS support_tickets (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    household_id TEXT,
    category TEXT NOT NULL DEFAULT 'QUESTION',
    subject TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'OPEN',
    source TEXT NOT NULL DEFAULT 'MANUAL',
    ai_summary TEXT,
    ai_resolution_attempt TEXT,
    last_message_preview TEXT,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    resolved_at INTEGER,
    resolved_by_user_id TEXT,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (resolved_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_support_tickets_user_updated
    ON support_tickets(user_id, updated_at);

CREATE INDEX IF NOT EXISTS idx_support_tickets_status_updated
    ON support_tickets(status, updated_at);

CREATE TABLE IF NOT EXISTS support_messages (
    id TEXT PRIMARY KEY,
    ticket_id TEXT NOT NULL,
    sender_role TEXT NOT NULL,
    sender_user_id TEXT,
    body TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (ticket_id) REFERENCES support_tickets(id) ON DELETE CASCADE,
    FOREIGN KEY (sender_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_support_messages_ticket_created
    ON support_messages(ticket_id, created_at);
"""


async def open_db(db_path: Path) -> aiosqlite.Connection:
    db_path.parent.mkdir(parents=True, exist_ok=True)
    conn = await aiosqlite.connect(str(db_path), isolation_level=None)
    conn.row_factory = aiosqlite.Row
    await conn.execute("PRAGMA journal_mode=WAL;")
    await conn.execute("PRAGMA foreign_keys=ON;")
    await conn.execute("PRAGMA busy_timeout=5000;")
    await conn.execute("PRAGMA synchronous=NORMAL;")
    return conn


async def init_schema(
    conn: aiosqlite.Connection,
    *,
    admin_emails: set[str] | None = None,
) -> None:
    await conn.executescript(SCHEMA_SQL)
    # Idempotent column migrations for existing databases
    async with conn.execute("PRAGMA table_info(users)") as cur:
        user_cols = {row["name"] for row in await cur.fetchall()}
    if "avatar_file_id" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN avatar_file_id TEXT")
    if "birth_date" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN birth_date TEXT")
    if "token_version" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN token_version INTEGER NOT NULL DEFAULT 1")
    if "is_admin" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN is_admin INTEGER NOT NULL DEFAULT 0")
    if "is_blocked" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN is_blocked INTEGER NOT NULL DEFAULT 0")
    if "blocked_reason" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN blocked_reason TEXT")
    if "last_household_left_at" not in user_cols:
        await conn.execute("ALTER TABLE users ADD COLUMN last_household_left_at INTEGER")

    async with conn.execute("PRAGMA table_info(households)") as cur:
        hh_cols = {row["name"] for row in await cur.fetchall()}
    if "last_member_removed_at" not in hh_cols:
        await conn.execute("ALTER TABLE households ADD COLUMN last_member_removed_at INTEGER")

    async with conn.execute("PRAGMA table_info(refresh_tokens)") as cur:
        rt_cols = {row["name"] for row in await cur.fetchall()}
    if "rotation_key_hash" not in rt_cols:
        await conn.execute("ALTER TABLE refresh_tokens ADD COLUMN rotation_key_hash TEXT")
    if "replaced_by_hash" not in rt_cols:
        await conn.execute("ALTER TABLE refresh_tokens ADD COLUMN replaced_by_hash TEXT")
    if "rotated_at" not in rt_cols:
        await conn.execute("ALTER TABLE refresh_tokens ADD COLUMN rotated_at INTEGER")
    if admin_emails:
        normalized = sorted({e.strip().lower() for e in admin_emails if e.strip()})
        if normalized:
            placeholders = ",".join("?" for _ in normalized)
            await conn.execute(
                f"UPDATE users SET is_admin = 1 WHERE LOWER(email) IN ({placeholders})",
                tuple(normalized),
            )
    await conn.commit()


async def get_db(request: Request) -> aiosqlite.Connection:
    return request.app.state.db
