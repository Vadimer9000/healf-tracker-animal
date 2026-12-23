from __future__ import annotations

import argparse
import asyncio
import sys
from datetime import datetime, timezone

from app.config import get_settings
from app.db import init_schema, open_db
from app.errors import AppError
from app.premium import grant_premium_for_email, is_flag_active, revoke_premium_for_email
from app.time_utils import month_key_utc, now_ms


def _fmt_until(ts_ms: int | None, is_premium: int) -> str:
    if not is_premium:
        return "-"
    if ts_ms is None:
        return "lifetime"
    return datetime.fromtimestamp(ts_ms / 1000.0, tz=timezone.utc).strftime("%Y-%m-%d %H:%M UTC")


async def _run_command(args: argparse.Namespace) -> int:
    settings = get_settings()
    conn = await open_db(settings.db_path)
    try:
        await init_schema(conn)
        if args.command == "grant-premium":
            if not args.lifetime and args.days is None:
                print("Error: specify either --days N or --lifetime", file=sys.stderr)
                return 2
            user = await grant_premium_for_email(
                conn,
                args.email,
                days=args.days,
                lifetime=args.lifetime,
                ai_quota=args.ai_quota,
            )
            print(
                f"Granted Premium: email={user['email']} "
                f"until={_fmt_until(user['premium_until'], user['is_premium'])} "
                f"ai_quota={user['ai_quota_limit']}"
            )
            return 0

        if args.command == "revoke-premium":
            user = await revoke_premium_for_email(conn, args.email)
            print(f"Revoked Premium: email={user['email']}")
            return 0

        if args.command == "list-users":
            ts = now_ms()
            mkey = month_key_utc(ts)
            async with conn.execute(
                """
                SELECT u.email, u.display_name, u.is_premium, u.premium_until,
                       u.ai_quota_limit, u.household_id,
                       COALESCE((
                           SELECT COUNT(*) FROM ai_usage_logs l
                           WHERE l.user_id = u.id AND l.month_key = ? AND l.status = 'SUCCESS'
                       ), 0) AS used_month
                FROM users u
                ORDER BY u.created_at ASC
                """,
                (mkey,),
            ) as cur:
                rows = await cur.fetchall()
            if not rows:
                print("No users found.")
                return 0
            for r in rows:
                active = "ACTIVE" if is_flag_active(r["is_premium"], r["premium_until"], ts) else "FREE"
                print(
                    f"{r['email']} | {r['display_name']} | {active} | "
                    f"until={_fmt_until(r['premium_until'], r['is_premium'])} | "
                    f"ai={r['used_month']}/{r['ai_quota_limit']} | hh={r['household_id']}"
                )
            return 0

        print(f"Unknown command: {args.command}", file=sys.stderr)
        return 2
    except AppError as exc:
        print(f"Error [{exc.code}]: {exc.message}", file=sys.stderr)
        return 1
    finally:
        await conn.close()


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="python -m app.cli", description="PetPulse admin CLI")
    sub = parser.add_subparsers(dest="command", required=True)

    p_grant = sub.add_parser("grant-premium", help="Grant Premium access to a user")
    p_grant.add_argument("email", help="User email")
    group = p_grant.add_mutually_exclusive_group(required=True)
    group.add_argument("--days", type=int, help="Number of days of Premium")
    group.add_argument("--lifetime", action="store_true", help="Grant lifetime Premium")
    p_grant.add_argument("--ai-quota", type=int, default=None, help="Monthly AI quota limit")

    p_revoke = sub.add_parser("revoke-premium", help="Revoke Premium access from a user")
    p_revoke.add_argument("email", help="User email")

    sub.add_parser("list-users", help="List all registered users")
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    return asyncio.run(_run_command(args))


if __name__ == "__main__":
    raise SystemExit(main())
