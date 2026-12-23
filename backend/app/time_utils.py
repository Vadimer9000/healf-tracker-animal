from __future__ import annotations

from datetime import datetime, timezone


def now_ms() -> int:
    """Current UTC timestamp in epoch milliseconds."""
    return int(datetime.now(timezone.utc).timestamp() * 1000)


def month_key_utc(ts_ms: int | None = None) -> str:
    """UTC month bucket key formatted as YYYY-MM."""
    if ts_ms is None:
        dt = datetime.now(timezone.utc)
    else:
        dt = datetime.fromtimestamp(ts_ms / 1000.0, tz=timezone.utc)
    return dt.strftime("%Y-%m")
