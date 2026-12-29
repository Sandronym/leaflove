"""Keeps the app's fleet and ``plants.db`` in step.

The app stays usable without the server, so both sides may change a plant.
Plants are matched by name. Plant details come from the app, the later watering
wins, and plants only disappear when the app says they were deleted.
"""

from __future__ import annotations

import json
from datetime import date, datetime, time, timedelta, timezone, tzinfo
from pathlib import Path
from typing import Any, Iterable

from db import (
    DEFAULT_DB_PATH,
    archive_plant,
    connect,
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
    "pot_size_cm",
    "leaf_count",
    "leaf_size_cm",
)
# Fields the bot may change and the app takes over.
EDITABLE_FIELDS = tuple(f for f in NEW_PLANT_FIELDS if f not in ("id", "nickname"))
MAX_APP_EVENTS = 60


class NameTakenError(ValueError):
    """Another living plant already has the requested name."""


def _fleet_rows(
    name: str, owner_ids: Iterable[int], db_path: str | Path
) -> list[dict[str, Any]]:
    """All living rows with this name, including hidden copies."""
    owner_ids = frozenset(owner_ids)
    key = name.strip().casefold()
    return [
        plant
        for plant in list_all_plants(db_path=db_path)
        if plant["nickname"].strip().casefold() == key
        and (is_app_chat_id(plant["chat_id"]) or plant["chat_id"] in owner_ids)
    ]


def rename_in_fleet(
    old: str, new: str, *, owner_ids: Iterable[int] = (), db_path: str | Path
) -> bool:
    rows = _fleet_rows(old, owner_ids, db_path)
    if old.strip().casefold() != new.strip().casefold() and _fleet_rows(
        new, owner_ids, db_path
    ):
        raise NameTakenError(f"Eine Pflanze namens '{new}' gibt es schon.")
    for plant in rows:
        update_plant(plant["id"], db_path=db_path, nickname=new.strip())
    return bool(rows)


def delete_in_fleet(
    name: str, reason: str, *, owner_ids: Iterable[int] = (), db_path: str | Path
) -> bool:
    """Archive, not erase: photos and history stay recoverable."""
    rows = _fleet_rows(name, owner_ids, db_path)
    for plant in rows:
        archive_plant(plant["id"], reason, db_path=db_path)
    return bool(rows)


def record_app_change(
    op: str, nickname: str, payload: dict[str, Any] | None = None, *, db_path: str | Path
) -> None:
    """Queue an edit made by the bot until the app has confirmed it."""
    with connect(db_path) as conn:
        conn.execute(
            "INSERT INTO app_changes (op, nickname, payload) VALUES (?, ?, ?)",
            (op, nickname, json.dumps(payload or {}, ensure_ascii=False)),
        )


def pending_app_changes(db_path: str | Path) -> list[dict[str, Any]]:
    with connect(db_path) as conn:
        rows = conn.execute("SELECT * FROM app_changes ORDER BY id").fetchall()
    return [
        {
            "id": row["id"],
            "op": row["op"],
            "nickname": row["nickname"],
            "fields": json.loads(row["payload"]),
        }
        for row in rows
    ]


def _confirm_app_changes(raw_ids: Any, db_path: str | Path) -> None:
    ids = [(i,) for i in raw_ids if type(i) is int] if isinstance(raw_ids, list) else []
    if ids:
        with connect(db_path) as conn:
            conn.executemany("DELETE FROM app_changes WHERE id = ?", ids)


def _store_app_events(raw_events: Any, db_path: str | Path) -> None:
    if not isinstance(raw_events, list):
        return
    events = []
    for raw in raw_events[:MAX_APP_EVENTS]:
        if isinstance(raw, dict):
            event = {
                key: text
                for key in ("type", "plant", "note", "date", "until")
                if (text := _clean_sync_str(raw.get(key), 120)) is not None
            }
            if _clean_day(event.get("date")) is not None:
                events.append(event)
    with connect(db_path) as conn:
        conn.execute(
            "INSERT INTO app_state (key, value) VALUES ('events', ?) "
            "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            (json.dumps(events, ensure_ascii=False),),
        )


def load_app_events(db_path: str | Path) -> list[dict[str, str]]:
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT value FROM app_state WHERE key = 'events'"
        ).fetchone()
    return json.loads(row["value"]) if row is not None else []


def _apply_app_ops(
    raw_ops: Any, owner_ids: Iterable[int], db_path: str | Path
) -> None:
    """Renames and deletions done in the app, in their original order."""
    for op in raw_ops if isinstance(raw_ops, list) else []:
        if not isinstance(op, dict):
            continue
        name = _clean_sync_str(op.get("name"), 120)
        if name is None:
            continue
        if op.get("op") == "delete":
            delete_in_fleet(
                name, "In der App gelöscht", owner_ids=owner_ids, db_path=db_path
            )
        elif op.get("op") == "rename":
            new_name = _clean_sync_str(op.get("to"), 120)
            if new_name:
                try:
                    rename_in_fleet(name, new_name, owner_ids=owner_ids, db_path=db_path)
                except NameTakenError:
                    # A repeated request: the rename already happened.
                    continue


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
            ("pot_material", 80),
            ("toxicity_pets", 40),
            ("toxicity_kids", 40),
        ):
            text = _clean_sync_str(item.get(key), limit)
            if text is not None:
                fields[key] = text
        for key in (
            "water_amount_ml",
            "water_interval_days",
            "fertilizer_interval_days",
            "pot_size_cm",
            "leaf_count",
            "leaf_size_cm",
        ):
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
    ops: Any = None,
    acked_changes: Any = None,
    events: Any = None,
    owner_ids: Iterable[int] = (),
    tz: tzinfo,
    now: datetime | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> dict[str, Any]:
    """Merge the app's full fleet into the database and return what it lacks."""
    owner_ids = frozenset(owner_ids)
    now = (now or datetime.now(timezone.utc)).astimezone(tz)
    _confirm_app_changes(acked_changes, db_path)
    _apply_app_ops(ops, owner_ids, db_path)
    _store_app_events(events, db_path)

    # The app may still use names and values the bot has changed meanwhile.
    changes = pending_app_changes(db_path)
    changed_names: set[str] = set()
    for change in changes:
        key = change["nickname"].casefold()
        if change["op"] == "rename":
            changed_names.discard(key)
            key = change["fields"]["nickname"].casefold()
        changed_names.add(key)

    def current_name(name: str) -> str | None:
        for change in changes:
            if change["nickname"].casefold() == name.casefold():
                if change["op"] == "delete":
                    return None
                if change["op"] == "rename":
                    name = change["fields"]["nickname"]
        return name

    items: dict[str, dict[str, Any]] = {}
    for item in raw_plants[:MAX_SYNC_PLANTS]:
        if isinstance(item, dict):
            name = _clean_sync_str(item.get("nickname"), 120)
            name = current_name(name) if name else None
            if name:
                items.setdefault(name.casefold(), item)

    deleted = set()
    for raw in raw_deleted if isinstance(raw_deleted, list) else []:
        name = _clean_sync_str(raw, 120)
        if name and name.casefold() not in items:
            deleted.add(name.casefold())
    for name in deleted:
        delete_in_fleet(name, "In der App gelöscht", owner_ids=owner_ids, db_path=db_path)

    sync_plants_for_chat(
        FLEET_CHAT_ID,
        [item for key, item in items.items() if key not in changed_names],
        owner_ids=owner_ids,
        db_path=db_path,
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
    return {
        "watered": watered_on_server,
        "new_plants": new_plants,
        "changes": changes,
    }
