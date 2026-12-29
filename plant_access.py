"""Which plants a chat may see.

The Telegram bot is public, so a chat normally sees only its own plants. The
owner's chats (``TELEGRAM_OWNER_CHAT_ID``) and the local app see all of them.
"""

from __future__ import annotations

import logging
import os
from pathlib import Path
from typing import Any, Iterable

from db import (
    DEFAULT_DB_PATH,
    find_plants_by_name,
    list_all_plants,
    list_plants,
)

logger = logging.getLogger("plantbuddy.plant_access")

# Synthetic app ids are small negatives; real Telegram group ids are far lower.
APP_CHAT_ID_MIN = -1_000_000


def is_app_chat_id(chat_id: int) -> bool:
    """True for synthetic app chats, which Telegram cannot deliver to."""
    return APP_CHAT_ID_MIN < chat_id < 0


def owner_chat_ids() -> frozenset[int]:
    """Telegram chats of the owner, comma separated in the environment."""
    ids = set()
    for part in os.getenv("TELEGRAM_OWNER_CHAT_ID", "").split(","):
        if not part.strip():
            continue
        try:
            ids.add(int(part))
        except ValueError:
            logger.warning("TELEGRAM_OWNER_CHAT_ID enthält eine ungültige Chat-ID.")
    return frozenset(ids)


def merge_same_plants(rows: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Collapse rows with the same nickname; the first row wins.

    Gaps in the winning row are filled from the later ones, so details that
    only the app knows (e.g. the room) are not lost.
    """
    merged: dict[str, dict[str, Any]] = {}
    for row in rows:
        key = (row.get("nickname") or "").strip().casefold()
        if not key:
            continue
        primary = merged.setdefault(key, dict(row))
        for field_name, value in row.items():
            if primary.get(field_name) is None and value is not None:
                primary[field_name] = value
    return list(merged.values())


def visible_plants(
    chat_id: int,
    *,
    see_all: bool,
    owner_ids: Iterable[int] = (),
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Living plants of the chat; with ``see_all`` also the owner's others.

    That means the app's and the owner's Telegram chats, never plants of other
    Telegram users. Rows with the same name are merged, Telegram rows win.
    """
    if not see_all:
        return list_plants(chat_id, db_path=db_path)
    allowed = {chat_id, *owner_ids}
    rows = [
        plant
        for plant in list_all_plants(db_path=db_path)
        if plant["chat_id"] in allowed or is_app_chat_id(plant["chat_id"])
    ]
    return sorted(merge_same_plants(rows), key=lambda p: p["nickname"].casefold())


def find_visible_plants(
    chat_id: int,
    name: str,
    *,
    see_all: bool,
    owner_ids: Iterable[int] = (),
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Match by nickname first, then by scientific name."""
    if not see_all:
        return find_plants_by_name(chat_id, name, db_path=db_path)
    key = (name or "").strip().casefold()
    plants = visible_plants(
        chat_id, see_all=True, owner_ids=owner_ids, db_path=db_path
    )
    for field_name in ("nickname", "scientific_name"):
        matches = [
            plant
            for plant in plants
            if key and (plant.get(field_name) or "").strip().casefold() == key
        ]
        if matches:
            return matches
    return []
