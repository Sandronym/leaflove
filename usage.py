"""SQLite-backed usage quotas and burst limits for PlantBuddy.

Limits are per chat_id and stored in the ``users`` and ``usage_logs`` tables.
Everything is checked before a Gemini call; rejected requests return a
friendly German message and never touch the API.
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from pathlib import Path

from db import (
    DEFAULT_DB_PATH,
    USAGE_KINDS,
    connect,
    get_user_tier,
    normalize_timestamp,
)


def _env_int(name: str, default: int) -> int:
    raw = os.getenv(name, "").strip()
    if not raw:
        return default
    try:
        value = int(raw)
    except ValueError:
        return default
    return value if value > 0 else default


FREE_MAX_PLANTS = _env_int("FREE_MAX_PLANTS", 5)
FREE_MAX_PHOTOS_PER_MONTH = _env_int("FREE_MAX_PHOTOS_PER_MONTH", 2)
FREE_MAX_CHAT_PER_MONTH = _env_int("FREE_MAX_CHAT_PER_MONTH", 30)
MAX_AI_MESSAGES_PER_MINUTE = _env_int("MAX_AI_MESSAGES_PER_MINUTE", 5)

CHAT_MONTH_LIMIT_MESSAGE = (
    f"Dein kostenloses KI-Chat-Limit ({FREE_MAX_CHAT_PER_MONTH} Nachrichten pro "
    "Monat) ist erreicht. Im nächsten Monat geht es weiter – deine Pflanzen "
    "kannst du weiterhin pflegen und abhaken."
)
PHOTO_MONTH_LIMIT_MESSAGE = (
    f"Dein kostenloses Foto-Diagnose-Limit ({FREE_MAX_PHOTOS_PER_MONTH} Fotos "
    "pro Monat) ist erreicht. Im nächsten Monat stehen wieder neue Diagnosen "
    "zur Verfügung."
)
BURST_LIMIT_MESSAGE = (
    f"Du hast in der letzten Minute schon {MAX_AI_MESSAGES_PER_MINUTE} "
    "KI-Anfragen geschickt. Bitte warte einen kurzen Moment und versuch es "
    "dann noch einmal."
)
PLANT_LIMIT_MESSAGE = (
    f"Im kostenlosen Tarif kannst du bis zu {FREE_MAX_PLANTS} Pflanzen "
    "speichern. Archiviere eine Pflanze oder schau später wieder vorbei."
)


@dataclass(frozen=True, slots=True)
class UsageDecision:
    allowed: bool
    message: str = ""


def _utc_now(now: datetime | None) -> datetime:
    if now is None:
        return datetime.now(timezone.utc)
    if now.tzinfo is None:
        return now.replace(tzinfo=timezone.utc)
    return now.astimezone(timezone.utc)


def _month_start_iso(now: datetime) -> str:
    start = now.astimezone(timezone.utc).replace(
        day=1, hour=0, minute=0, second=0, microsecond=0
    )
    return start.strftime("%Y-%m-%dT%H:%M:%SZ")


def _minute_ago_iso(now: datetime) -> str:
    since = now.astimezone(timezone.utc) - timedelta(minutes=1)
    return since.strftime("%Y-%m-%dT%H:%M:%SZ")


def _reserve(
    chat_id: int,
    kind: str,
    *,
    db_path: str | Path,
    now: datetime | None,
    owner: bool = False,
) -> UsageDecision:
    """``owner`` lifts the monthly limits, never the burst limit."""
    if kind not in USAGE_KINDS:
        raise ValueError(f"Unknown usage kind: {kind!r}")
    moment = _utc_now(now)
    timestamp = normalize_timestamp(moment, field_name="now")
    month_start = _month_start_iso(moment)
    minute_ago = _minute_ago_iso(moment)

    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT tier FROM users WHERE chat_id = ?", (chat_id,)
        ).fetchone()
        tier = str(row["tier"]) if row is not None else "free"

        if tier == "free":
            burst_count = int(
                conn.execute(
                    """
                    SELECT COUNT(*) FROM usage_logs
                    WHERE chat_id = ? AND created_at >= ?
                    """,
                    (chat_id, minute_ago),
                ).fetchone()[0]
            )
            if burst_count >= MAX_AI_MESSAGES_PER_MINUTE:
                return UsageDecision(False, BURST_LIMIT_MESSAGE)

            if owner:
                pass
            elif kind == "chat":
                month_count = int(
                    conn.execute(
                        """
                        SELECT COUNT(*) FROM usage_logs
                        WHERE chat_id = ? AND kind = 'chat' AND created_at >= ?
                        """,
                        (chat_id, month_start),
                    ).fetchone()[0]
                )
                if month_count >= FREE_MAX_CHAT_PER_MONTH:
                    return UsageDecision(False, CHAT_MONTH_LIMIT_MESSAGE)
            elif kind == "photo":
                month_count = int(
                    conn.execute(
                        """
                        SELECT COUNT(*) FROM usage_logs
                        WHERE chat_id = ? AND kind = 'photo' AND created_at >= ?
                        """,
                        (chat_id, month_start),
                    ).fetchone()[0]
                )
                if month_count >= FREE_MAX_PHOTOS_PER_MONTH:
                    return UsageDecision(False, PHOTO_MONTH_LIMIT_MESSAGE)

        conn.execute(
            "INSERT INTO usage_logs (chat_id, kind, created_at) VALUES (?, ?, ?)",
            (chat_id, kind, timestamp),
        )
        return UsageDecision(True)


def reserve_chat_usage(
    chat_id: int,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    now: datetime | None = None,
    owner: bool = False,
) -> UsageDecision:
    """Check free chat/burst limits and record one chat request."""
    return _reserve(chat_id, "chat", db_path=db_path, now=now, owner=owner)


def reserve_photo_usage(
    chat_id: int,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    now: datetime | None = None,
    owner: bool = False,
) -> UsageDecision:
    """Check free photo/burst limits and record one photo request."""
    return _reserve(chat_id, "photo", db_path=db_path, now=now, owner=owner)


def check_plant_limit(
    chat_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> UsageDecision:
    """Enforce the free plant count limit."""
    if get_user_tier(chat_id, db_path=db_path) != "free":
        return UsageDecision(True)
    with connect(db_path) as conn:
        count = int(
            conn.execute(
                "SELECT COUNT(*) FROM plants WHERE chat_id = ? AND is_alive = 1",
                (chat_id,),
            ).fetchone()[0]
        )
    if count >= FREE_MAX_PLANTS:
        return UsageDecision(False, PLANT_LIMIT_MESSAGE)
    return UsageDecision(True)
