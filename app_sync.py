"""Keeps the app's fleet and ``plants.db`` in step.

The app stays usable without the server, so both sides may change a plant.
Plants are matched by name. Plant details come from the app, the later watering
wins, and plants only disappear when the app says they were deleted.
"""

from __future__ import annotations

from datetime import date, datetime, time, timedelta, timezone, tzinfo
from pathlib import Path
from typing import Any, Iterable

from db import (
    DEFAULT_DB_PATH,
    archive_plant,
    create_plant,
    create_reminder,
    get_active_reminders,
    list_all_plants,
    mark_watered,
    set_app_pending,
    set_next_watering_on,
    set_reminder_status,
    update_plant,
)
from plant_access import is_app_chat_id, visible_plants

MAX_SYNC_PLANTS = 200
# General fleet chat of the app; new plants from the app are stored there.
FLEET_CHAT_ID = -2
WATERING_NOTES = (None, "", "Gießen", "Verschoben")
NEW_PLANT_FIELDS = (
    "id",
    "nickname",
    "scientific_name",
    "room",
    "light_level",
    "substrate_type",
    "pot_material",
    "water_amount_ml",
    "water_interval_days",
    "fertilizer_interval_days",
    "toxicity_pets",
)


def _fleet_by_name(
    owner_ids: Iterable[int], db_path: str | Path
) -> dict[str, dict[str, Any]]:
    plants = visible_plants(
        FLEET_CHAT_ID, see_all=True, owner_ids=owner_ids, db_path=db_path
    )
    return {plant["nickname"].strip().casefold(): plant for plant in plants}


def _clean_sync_str(value: Any, limit: int = 160) -> str | None:
    if not isinstance(value, str):
        return None
    cleaned = value.strip()
    return cleaned[:limit] if cleaned else None


def _clean_sync_pos_int(value: Any) -> int | None:
    if isinstance(value, bool) or not isinstance(value, int):
        return None
    return value if value > 0 else None


def sync_plants_for_chat(
    chat_id: int,
    raw_plants: Any,
    *,
    fallback_name: Any = None,
    fallback_species: Any = None,
    owner_ids: Iterable[int] = (),
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Idempotently mirror plants sent by the app into ``plants.db``.

    Only updates metadata fields; never overwrites watering timestamps,
    personas, reminders, or health logs.
    """
    candidates: list[dict[str, Any]] = []
    if isinstance(raw_plants, list):
        for item in raw_plants[:MAX_SYNC_PLANTS]:
            if isinstance(item, dict):
                candidates.append(item)
    fallback_clean = _clean_sync_str(fallback_name, 120)
    if fallback_clean and not any(
        (_clean_sync_str(item.get("nickname"), 120) or "").casefold()
        == fallback_clean.casefold()
        for item in candidates
    ):
        candidates.append(
            {
                "nickname": fallback_clean,
                "scientific_name": _clean_sync_str(fallback_species, 160),
            }
        )

    by_name = _fleet_by_name(owner_ids, db_path)
    synced = 0
    for item in candidates:
        nickname = _clean_sync_str(item.get("nickname"), 120)
        if not nickname:
            continue
        fields: dict[str, Any] = {}
        for key, limit in (
            ("scientific_name", 160),
            ("room", 80),
            ("light_level", 120),
            ("substrate_type", 120),
            ("toxicity_pets", 40),
            ("toxicity_kids", 40),
        ):
            text = _clean_sync_str(item.get(key), limit)
            if text is not None:
                fields[key] = text
        for key in ("water_amount_ml", "water_interval_days", "fertilizer_interval_days"):
            num = _clean_sync_pos_int(item.get(key))
            if num is not None:
                fields[key] = num

        plant = by_name.get(nickname.casefold())
        if plant is None:
            create_plant(chat_id, nickname, db_path=db_path, **fields)
        else:
            updates = {
                key: value for key, value in fields.items() if plant.get(key) != value
            }
            if updates:
                update_plant(plant["id"], db_path=db_path, **updates)
        synced += 1
    return synced


def _clean_day(value: Any) -> date | None:
    try:
        return date.fromisoformat(value) if isinstance(value, str) else None
    except ValueError:
        return None


def _watered_day(plant: dict[str, Any], tz: tzinfo) -> date | None:
    raw = plant.get("last_watered_at")
    if not raw:
        return None
    moment = datetime.fromisoformat(raw.replace("Z", "+00:00"))
    if moment.tzinfo is None:
        moment = moment.replace(tzinfo=timezone.utc)
    return moment.astimezone(tz).date()


def _apply_app_watering(
    plant: dict[str, Any],
    watered: date,
    next_day: date | None,
    *,
    now: datetime,
    tz: tzinfo,
    db_path: str | Path,
) -> None:
    """Store a watering done in the app and move open watering reminders."""
    noon = datetime.combine(watered, time(hour=12), tzinfo=tz)
    mark_watered(plant["id"], min(noon, now), db_path=db_path)
    open_reminders = [
        reminder
        for reminder in get_active_reminders(plant["id"], db_path=db_path)
        if reminder["note"] in WATERING_NOTES
    ]
    for reminder in open_reminders:
        set_reminder_status(reminder["id"], "done", db_path=db_path)
    if not open_reminders:
        return
    if next_day is None and plant.get("water_interval_days"):
        next_day = watered + timedelta(days=plant["water_interval_days"])
    if next_day is not None:
        create_reminder(
            plant["id"],
            datetime.combine(next_day, time(hour=9), tzinfo=tz),
            note="Gießen",
            chat_id=open_reminders[0]["chat_id"],
            db_path=db_path,
        )


def sync_fleet(
    raw_plants: list[Any],
    raw_deleted: Any = None,
    *,
    owner_ids: Iterable[int] = (),
    tz: tzinfo,
    now: datetime | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> dict[str, Any]:
    """Merge the app's full fleet into the database and return what it lacks."""
    owner_ids = frozenset(owner_ids)
    now = (now or datetime.now(timezone.utc)).astimezone(tz)
    items: dict[str, dict[str, Any]] = {}
    for item in raw_plants[:MAX_SYNC_PLANTS]:
        if isinstance(item, dict):
            name = _clean_sync_str(item.get("nickname"), 120)
            if name:
                items.setdefault(name.casefold(), item)

    deleted = set()
    for raw in raw_deleted if isinstance(raw_deleted, list) else []:
        name = _clean_sync_str(raw, 120)
        if name and name.casefold() not in items:
            deleted.add(name.casefold())
    if deleted:
        for plant in list_all_plants(db_path=db_path):
            in_fleet = is_app_chat_id(plant["chat_id"]) or plant["chat_id"] in owner_ids
            if in_fleet and plant["nickname"].strip().casefold() in deleted:
                # Archived, not erased: photos and history stay recoverable.
                archive_plant(plant["id"], "In der App gelöscht", db_path=db_path)

    sync_plants_for_chat(
        FLEET_CHAT_ID, list(items.values()), owner_ids=owner_ids, db_path=db_path
    )

    watered_on_server = []
    new_plants = []
    for key, plant in _fleet_by_name(owner_ids, db_path).items():
        item = items.get(key)
        server_day = _watered_day(plant, tz)
        if item is None:
            new_plants.append(
                {
                    **{field: plant[field] for field in NEW_PLANT_FIELDS},
                    "last_watered_on": server_day.isoformat() if server_day else None,
                }
            )
            continue
        if plant["app_pending"]:
            set_app_pending([plant["id"]], False, db_path=db_path)
        app_day = _clean_day(item.get("last_watered_on"))
        if app_day is not None and app_day > now.date():
            app_day = None
        if server_day is not None and (app_day is None or server_day > app_day):
            watered_on_server.append(
                {
                    "nickname": item["nickname"],
                    "last_watered_on": server_day.isoformat(),
                }
            )
            continue
        next_day = _clean_day(item.get("next_watering_on"))
        if app_day is not None and app_day != server_day:
            _apply_app_watering(
                plant, app_day, next_day, now=now, tz=tz, db_path=db_path
            )
        set_next_watering_on(
            plant["id"], next_day.isoformat() if next_day else None, db_path=db_path
        )
    return {"watered": watered_on_server, "new_plants": new_plants}
