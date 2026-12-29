"""SQLite persistence for PlantBuddy.

All timestamps are stored as UTC ISO 8601 strings (``YYYY-MM-DDTHH:MM:SSZ``).
Naive timestamps passed to this module are interpreted as UTC. Strings with
an explicit offset (for example ``2026-01-02T18:00:00+01:00``) are converted
to UTC before they are stored.
"""

from __future__ import annotations

import sqlite3
from contextlib import contextmanager
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Iterator

DEFAULT_DB_PATH = Path(__file__).resolve().parent / "plants.db"
_TIMESTAMP_FORMAT = "%Y-%m-%dT%H:%M:%SZ"

PLANT_COLUMNS = (
    "id",
    "chat_id",
    "nickname",
    "scientific_name",
    "parent_id",
    "origin_type",
    "acquired_date",
    "is_alive",
    "archive_reason",
    "room",
    "light_level",
    "window_direction",
    "humidity_need",
    "is_near_heater",
    "pot_size_cm",
    "pot_material",
    "has_drainage",
    "substrate_type",
    "last_repotted_at",
    "water_amount_ml",
    "water_interval_days",
    "winter_interval_factor",
    "watering_method",
    "water_type",
    "last_watered_at",
    "fertilizer_type",
    "fertilizer_interval_days",
    "last_fertilized_at",
    "toxicity_pets",
    "toxicity_kids",
    "persona_prompt",
    "persona_key",
    "verbosity",
    "is_muted",
    "latest_photo_path",
    "created_at",
)
PLANT_WRITABLE_COLUMNS = frozenset((*PLANT_COLUMNS, "leaf_count", "leaf_size_cm")) - {
    "id",
    "chat_id",
    "nickname",
    "created_at",
}
PLANT_UPDATE_COLUMNS = PLANT_WRITABLE_COLUMNS | {"nickname"}
PLANT_TIMESTAMP_COLUMNS = frozenset(
    {"last_repotted_at", "last_watered_at", "last_fertilized_at"}
)

REMINDER_STATUSES = frozenset({"pending", "done", "snoozed"})
ACTIVE_REMINDER_STATUSES = ("pending", "snoozed")

HEALTH_STATUSES = frozenset({"active", "resolved"})
HEALTH_WRITABLE_COLUMNS = frozenset(
    {"symptom", "diagnosis", "treatment", "status", "photo_path"}
)

PRODUCT_CATEGORIES = (
    "nematoden",
    "gelbtafeln",
    "raubmilben",
    "substrat",
    "duenger",
    "samen",
    "pflanzen",
)
PRODUCT_SHOPS = (
    "garten-bienen.at",
    "samen-maier.at",
    "gartenwelt.at",
    "bellaflora.at",
    "amazon.at",
)

SCHEMA = """
-- Plant edits made by the bot that the app has not confirmed yet.
CREATE TABLE IF NOT EXISTS app_changes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    op TEXT NOT NULL CHECK (op IN ('update', 'rename', 'delete')),
    nickname TEXT NOT NULL,
    payload TEXT NOT NULL DEFAULT '{}'
);

-- Latest planner entries of the app as JSON.
CREATE TABLE IF NOT EXISTS app_state (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS plants (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    chat_id INTEGER NOT NULL,
    nickname TEXT NOT NULL CHECK (length(trim(nickname)) > 0),
    scientific_name TEXT,
    parent_id INTEGER REFERENCES plants(id) ON DELETE SET NULL,
    origin_type TEXT,
    acquired_date TEXT,
    is_alive INTEGER NOT NULL DEFAULT 1 CHECK (is_alive IN (0, 1)),
    archive_reason TEXT,
    room TEXT,
    light_level TEXT,
    window_direction TEXT,
    humidity_need TEXT,
    is_near_heater INTEGER CHECK (is_near_heater IN (0, 1)),
    pot_size_cm REAL CHECK (pot_size_cm IS NULL OR pot_size_cm >= 0),
    pot_material TEXT,
    has_drainage INTEGER CHECK (has_drainage IN (0, 1)),
    substrate_type TEXT,
    last_repotted_at TEXT,
    water_amount_ml INTEGER CHECK (water_amount_ml IS NULL OR water_amount_ml >= 0),
    water_interval_days INTEGER CHECK (
        water_interval_days IS NULL OR water_interval_days > 0
    ),
    winter_interval_factor REAL NOT NULL DEFAULT 1.0 CHECK (
        winter_interval_factor > 0
    ),
    watering_method TEXT,
    water_type TEXT,
    last_watered_at TEXT,
    fertilizer_type TEXT,
    fertilizer_interval_days INTEGER CHECK (
        fertilizer_interval_days IS NULL OR fertilizer_interval_days > 0
    ),
    last_fertilized_at TEXT,
    toxicity_pets TEXT NOT NULL DEFAULT 'unbekannt',
    toxicity_kids TEXT NOT NULL DEFAULT 'unbekannt',
    persona_prompt TEXT,
    persona_key TEXT,
    verbosity TEXT NOT NULL DEFAULT 'normal' CHECK (
        verbosity IN ('kurz', 'normal', 'ausführlich')
    ),
    is_muted INTEGER NOT NULL DEFAULT 0 CHECK (is_muted IN (0, 1)),
    latest_photo_path TEXT,
    created_at TEXT NOT NULL DEFAULT (
        strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
    )
);

CREATE TABLE IF NOT EXISTS reminders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    plant_id INTEGER NOT NULL REFERENCES plants(id) ON DELETE CASCADE,
    due_at TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (
        status IN ('pending', 'done', 'snoozed')
    ),
    note TEXT
);

CREATE TABLE IF NOT EXISTS health_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    plant_id INTEGER NOT NULL REFERENCES plants(id) ON DELETE CASCADE,
    symptom TEXT NOT NULL CHECK (length(trim(symptom)) > 0),
    diagnosis TEXT,
    treatment TEXT,
    status TEXT NOT NULL DEFAULT 'active' CHECK (
        status IN ('active', 'resolved')
    ),
    photo_path TEXT,
    created_at TEXT NOT NULL DEFAULT (
        strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
    )
);

CREATE TABLE IF NOT EXISTS plant_photos (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    plant_id INTEGER NOT NULL REFERENCES plants(id) ON DELETE CASCADE,
    photo_path TEXT NOT NULL CHECK (length(trim(photo_path)) > 0),
    note TEXT,
    created_at TEXT NOT NULL DEFAULT (
        strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
    )
);

CREATE TABLE IF NOT EXISTS users (
    chat_id INTEGER PRIMARY KEY,
    tier TEXT NOT NULL DEFAULT 'free' CHECK (tier IN ('free', 'pro')),
    created_at TEXT NOT NULL DEFAULT (
        strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
    )
);

CREATE TABLE IF NOT EXISTS usage_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    chat_id INTEGER NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('chat', 'photo')),
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS products (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    category TEXT NOT NULL CHECK (
        category IN (
            'nematoden', 'gelbtafeln', 'raubmilben',
            'substrat', 'duenger', 'samen', 'pflanzen'
        )
    ),
    title TEXT NOT NULL CHECK (length(trim(title)) > 0),
    shop_name TEXT NOT NULL CHECK (
        shop_name IN (
            'garten-bienen.at', 'samen-maier.at', 'gartenwelt.at',
            'bellaflora.at', 'amazon.at'
        )
    ),
    is_austrian INTEGER NOT NULL DEFAULT 1 CHECK (is_austrian IN (0, 1)),
    price_eur REAL CHECK (price_eur IS NULL OR price_eur >= 0),
    unit_info TEXT,
    product_url TEXT NOT NULL CHECK (length(trim(product_url)) > 0),
    affiliate_url TEXT,
    image_url TEXT,
    in_stock INTEGER NOT NULL DEFAULT 1 CHECK (in_stock IN (0, 1)),
    last_scraped_at TEXT NOT NULL,
    UNIQUE(category, shop_name, product_url)
);

CREATE INDEX IF NOT EXISTS idx_plants_chat_alive
    ON plants(chat_id, is_alive);
CREATE INDEX IF NOT EXISTS idx_plants_parent
    ON plants(parent_id);
CREATE INDEX IF NOT EXISTS idx_reminders_due
    ON reminders(status, due_at);
CREATE INDEX IF NOT EXISTS idx_reminders_plant
    ON reminders(plant_id, status);
CREATE INDEX IF NOT EXISTS idx_health_logs_plant
    ON health_logs(plant_id, status, created_at);
CREATE INDEX IF NOT EXISTS idx_plant_photos_plant
    ON plant_photos(plant_id, created_at, id);
CREATE INDEX IF NOT EXISTS idx_usage_logs_chat_kind_time
    ON usage_logs(chat_id, kind, created_at);
CREATE INDEX IF NOT EXISTS idx_usage_logs_chat_time
    ON usage_logs(chat_id, created_at);
CREATE INDEX IF NOT EXISTS idx_products_category_selection
    ON products(category, is_austrian, in_stock, price_eur);
"""

USER_TIERS = frozenset({"free", "pro"})
USAGE_KINDS = frozenset({"chat", "photo"})


def _casefold(value: Any) -> Any:
    """Unicode-aware replacement for SQLite's ASCII-only lower()."""
    return value.casefold() if isinstance(value, str) else value


@contextmanager
def connect(
    db_path: str | Path = DEFAULT_DB_PATH,
) -> Iterator[sqlite3.Connection]:
    """Open a connection, commit on success, roll back on error, and close."""
    conn = sqlite3.connect(str(db_path), timeout=5.0)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    conn.execute("PRAGMA busy_timeout = 5000")
    conn.create_function("casefold", 1, _casefold, deterministic=True)
    try:
        yield conn
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def _ensure_column(
    conn: sqlite3.Connection,
    table: str,
    column: str,
    definition: str,
) -> None:
    existing = {
        row["name"] for row in conn.execute(f"PRAGMA table_info({table})")
    }
    if column not in existing:
        conn.execute(f"ALTER TABLE {table} ADD COLUMN {column} {definition}")


def _ensure_products_categories(conn: sqlite3.Connection) -> None:
    """Rebuild ``products`` if its CHECK constraint lacks newer categories."""
    row = conn.execute(
        "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'products'"
    ).fetchone()
    if row is None or "'pflanzen'" in (row["sql"] or ""):
        return
    conn.executescript(
        """
        CREATE TABLE products_new (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            category TEXT NOT NULL CHECK (
                category IN (
                    'nematoden', 'gelbtafeln', 'raubmilben',
                    'substrat', 'duenger', 'samen', 'pflanzen'
                )
            ),
            title TEXT NOT NULL CHECK (length(trim(title)) > 0),
            shop_name TEXT NOT NULL CHECK (
                shop_name IN (
                    'garten-bienen.at', 'samen-maier.at', 'gartenwelt.at',
                    'bellaflora.at', 'amazon.at'
                )
            ),
            is_austrian INTEGER NOT NULL DEFAULT 1 CHECK (is_austrian IN (0, 1)),
            price_eur REAL CHECK (price_eur IS NULL OR price_eur >= 0),
            unit_info TEXT,
            product_url TEXT NOT NULL CHECK (length(trim(product_url)) > 0),
            affiliate_url TEXT,
            in_stock INTEGER NOT NULL DEFAULT 1 CHECK (in_stock IN (0, 1)),
            last_scraped_at TEXT NOT NULL,
            UNIQUE(category, shop_name, product_url)
        );
        INSERT INTO products_new (
            id, category, title, shop_name, is_austrian, price_eur,
            unit_info, product_url, affiliate_url, in_stock, last_scraped_at
        )
        SELECT
            id, category, title, shop_name, is_austrian, price_eur,
            unit_info, product_url, affiliate_url, in_stock, last_scraped_at
        FROM products;
        DROP TABLE products;
        ALTER TABLE products_new RENAME TO products;
        CREATE INDEX IF NOT EXISTS idx_products_category_selection
            ON products(category, is_austrian, in_stock, price_eur);
        """
    )


def init_db(db_path: str | Path = DEFAULT_DB_PATH) -> None:
    """Create the database file and schema if they do not exist yet."""
    if str(db_path) != ":memory:":
        Path(db_path).expanduser().parent.mkdir(parents=True, exist_ok=True)
    with connect(db_path) as conn:
        conn.execute("PRAGMA journal_mode = WAL")
        conn.executescript(SCHEMA)
        # Lightweight migrations for databases created by earlier steps.
        _ensure_column(conn, "plants", "persona_key", "TEXT")
        # 1 = created by PlantDoc in the app chat, not yet copied into the app.
        _ensure_column(
            conn, "plants", "app_pending", "INTEGER NOT NULL DEFAULT 0"
        )
        # Local date (YYYY-MM-DD) of the next watering according to the app.
        _ensure_column(conn, "plants", "next_watering_on", "TEXT")
        _ensure_column(conn, "plants", "leaf_count", "INTEGER")
        _ensure_column(conn, "plants", "leaf_size_cm", "INTEGER")
        # Telegram chat that asked for the reminder; NULL = the plant's own chat.
        _ensure_column(conn, "reminders", "chat_id", "INTEGER")
        _ensure_products_categories(conn)
        _ensure_column(conn, "products", "image_url", "TEXT")


def utc_now_iso() -> str:
    """Return the current UTC time as ``YYYY-MM-DDTHH:MM:SSZ``."""
    return datetime.now(timezone.utc).strftime(_TIMESTAMP_FORMAT)


def normalize_timestamp(
    value: datetime | str, *, field_name: str = "timestamp"
) -> str:
    """Convert an ISO 8601 value or datetime to a UTC ``...Z`` string."""
    if isinstance(value, datetime):
        dt = value
    elif isinstance(value, str):
        text = value.strip()
        if not text:
            raise ValueError(f"{field_name} must not be empty")
        if text.endswith(("Z", "z")):
            text = f"{text[:-1]}+00:00"
        try:
            dt = datetime.fromisoformat(text)
        except ValueError as exc:
            raise ValueError(
                f"{field_name} must be an ISO 8601 timestamp: {value!r}"
            ) from exc
    else:
        raise TypeError(f"{field_name} must be a datetime or ISO 8601 string")

    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc).strftime(_TIMESTAMP_FORMAT)


def _require_non_empty_text(value: Any, *, field_name: str) -> str:
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"{field_name} must be a non-empty string")
    return value.strip()


def _require_plant(conn: sqlite3.Connection, plant_id: int) -> sqlite3.Row:
    row = conn.execute(
        "SELECT id, chat_id FROM plants WHERE id = ?", (plant_id,)
    ).fetchone()
    if row is None:
        raise ValueError(f"Plant {plant_id} does not exist")
    return row


def _validate_parent_id(
    conn: sqlite3.Connection,
    chat_id: int,
    parent_id: int,
    *,
    plant_id: int | None = None,
) -> None:
    if plant_id is not None and parent_id == plant_id:
        raise ValueError("A plant cannot be its own parent")

    parent = conn.execute(
        "SELECT id, chat_id FROM plants WHERE id = ?", (parent_id,)
    ).fetchone()
    if parent is None:
        raise ValueError(f"Parent plant {parent_id} does not exist")
    if parent["chat_id"] != chat_id:
        raise ValueError("Parent plant belongs to a different chat")

    if plant_id is not None:
        seen = {plant_id}
        current: int | None = parent_id
        while current is not None:
            if current in seen:
                raise ValueError("parent_id would create a cycle")
            seen.add(current)
            ancestor = conn.execute(
                "SELECT parent_id FROM plants WHERE id = ?", (current,)
            ).fetchone()
            current = ancestor["parent_id"] if ancestor is not None else None


def _prepare_plant_values(
    conn: sqlite3.Connection,
    chat_id: int,
    fields: dict[str, Any],
    *,
    plant_id: int | None = None,
) -> dict[str, Any]:
    prepared: dict[str, Any] = {}
    for key, value in fields.items():
        if key in PLANT_TIMESTAMP_COLUMNS and value is not None:
            value = normalize_timestamp(value, field_name=key)
        if key == "parent_id" and value is not None:
            _validate_parent_id(conn, chat_id, value, plant_id=plant_id)
        prepared[key] = value
    return prepared


def _reject_unknown_fields(fields: dict[str, Any], allowed: frozenset[str]) -> None:
    unknown = set(fields) - allowed
    if unknown:
        names = ", ".join(sorted(unknown))
        raise ValueError(f"Unknown or read-only field(s): {names}")


# ---------------------------------------------------------------------------
# Plants
# ---------------------------------------------------------------------------


def create_plant(
    chat_id: int,
    nickname: str,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    **fields: Any,
) -> int:
    """Create a plant and return its id. Only nickname and chat_id are required."""
    nickname = _require_non_empty_text(nickname, field_name="nickname")
    _reject_unknown_fields(fields, PLANT_WRITABLE_COLUMNS)

    with connect(db_path) as conn:
        values = _prepare_plant_values(conn, chat_id, fields)
        columns = ["chat_id", "nickname", *values.keys()]
        params = [chat_id, nickname, *values.values()]
        placeholders = ", ".join("?" for _ in columns)
        cur = conn.execute(
            f"INSERT INTO plants ({', '.join(columns)}) VALUES ({placeholders})",
            params,
        )
        return int(cur.lastrowid)


def get_plant(
    plant_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> dict[str, Any] | None:
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT * FROM plants WHERE id = ?", (plant_id,)
        ).fetchone()
        return dict(row) if row is not None else None


def list_plants(
    chat_id: int,
    *,
    include_archived: bool = False,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    query = "SELECT * FROM plants WHERE chat_id = ?"
    if not include_archived:
        query += " AND is_alive = 1"
    query += " ORDER BY is_alive DESC, nickname COLLATE NOCASE ASC, id ASC"
    with connect(db_path) as conn:
        return [dict(row) for row in conn.execute(query, (chat_id,)).fetchall()]


def list_all_plants(
    *,
    include_archived: bool = False,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Return plants across all chat_ids, preferring positive (Telegram) rows first."""
    where = "" if include_archived else "WHERE is_alive = 1"
    query = f"""
        SELECT * FROM plants
        {where}
        ORDER BY
            CASE WHEN chat_id > 0 THEN 0 WHEN chat_id = -1 THEN 1 ELSE 2 END ASC,
            is_alive DESC,
            nickname COLLATE NOCASE ASC,
            id ASC
    """
    with connect(db_path) as conn:
        return [dict(row) for row in conn.execute(query).fetchall()]


def set_app_pending(
    plant_ids: list[int], pending: bool, *, db_path: str | Path = DEFAULT_DB_PATH
) -> None:
    with connect(db_path) as conn:
        conn.executemany(
            "UPDATE plants SET app_pending = ? WHERE id = ?",
            [(int(pending), plant_id) for plant_id in plant_ids],
        )


def set_next_watering_on(
    plant_id: int, day: str | None, *, db_path: str | Path = DEFAULT_DB_PATH
) -> None:
    with connect(db_path) as conn:
        conn.execute(
            "UPDATE plants SET next_watering_on = ? WHERE id = ?", (day, plant_id)
        )


def find_plants_by_name(
    chat_id: int,
    name: str,
    *,
    include_archived: bool = False,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Find plants by nickname (case-insensitive), falling back to scientific name."""
    if not isinstance(name, str) or not name.strip():
        return []
    name_key = name.strip().casefold()
    alive_filter = "" if include_archived else " AND is_alive = 1"

    with connect(db_path) as conn:
        rows = conn.execute(
            f"""
            SELECT * FROM plants
            WHERE chat_id = ?{alive_filter}
              AND casefold(trim(nickname)) = ?
            ORDER BY is_alive DESC, id ASC
            """,
            (chat_id, name_key),
        ).fetchall()
        if not rows:
            rows = conn.execute(
                f"""
                SELECT * FROM plants
                WHERE chat_id = ?{alive_filter}
                  AND scientific_name IS NOT NULL
                  AND casefold(trim(scientific_name)) = ?
                ORDER BY is_alive DESC, id ASC
                """,
                (chat_id, name_key),
            ).fetchall()
        return [dict(row) for row in rows]


def find_plant_by_name(
    chat_id: int,
    name: str,
    *,
    include_archived: bool = False,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> dict[str, Any] | None:
    """Return exactly one matching plant, or None. Raises if the name is ambiguous."""
    matches = find_plants_by_name(
        chat_id, name, include_archived=include_archived, db_path=db_path
    )
    if not matches:
        return None
    if len(matches) > 1:
        raise ValueError(f"Multiple plants match the name {name!r}")
    return matches[0]


def update_plant(
    plant_id: int,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    **fields: Any,
) -> bool:
    """Update allowed plant fields. Returns False only if the plant does not exist."""
    _reject_unknown_fields(fields, PLANT_UPDATE_COLUMNS)

    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT id, chat_id FROM plants WHERE id = ?", (plant_id,)
        ).fetchone()
        if row is None:
            return False
        if not fields:
            return True

        if "nickname" in fields:
            fields["nickname"] = _require_non_empty_text(
                fields["nickname"], field_name="nickname"
            )
        values = _prepare_plant_values(
            conn, row["chat_id"], fields, plant_id=plant_id
        )
        assignments = ", ".join(f"{column} = ?" for column in values)
        conn.execute(
            f"UPDATE plants SET {assignments} WHERE id = ?",
            [*values.values(), plant_id],
        )
        return True


def mark_watered(
    plant_id: int,
    watered_at: datetime | str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> dict[str, Any] | None:
    """Set last_watered_at and return the updated plant, or None if missing."""
    timestamp = (
        utc_now_iso()
        if watered_at is None
        else normalize_timestamp(watered_at, field_name="watered_at")
    )
    with connect(db_path) as conn:
        cur = conn.execute(
            "UPDATE plants SET last_watered_at = ?, next_watering_on = NULL "
            "WHERE id = ?",
            (timestamp, plant_id),
        )
        if cur.rowcount == 0:
            return None
        row = conn.execute(
            "SELECT * FROM plants WHERE id = ?", (plant_id,)
        ).fetchone()
        return dict(row) if row is not None else None


def archive_plant(
    plant_id: int,
    reason: str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> bool:
    """Archive a plant and close its active reminders."""
    with connect(db_path) as conn:
        cur = conn.execute(
            """
            UPDATE plants
            SET is_alive = 0, archive_reason = ?
            WHERE id = ?
            """,
            (reason, plant_id),
        )
        if cur.rowcount == 0:
            return False
        conn.execute(
            """
            UPDATE reminders
            SET status = 'done'
            WHERE plant_id = ? AND status IN ('pending', 'snoozed')
            """,
            (plant_id,),
        )
        return True


# ---------------------------------------------------------------------------
# Reminders
# ---------------------------------------------------------------------------


def create_reminder(
    plant_id: int,
    due_at: datetime | str,
    note: str | None = None,
    *,
    status: str = "pending",
    chat_id: int | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Create an active reminder and return its id."""
    if status not in ACTIVE_REMINDER_STATUSES:
        raise ValueError(
            f"New reminders must be pending or snoozed, not {status!r}"
        )
    due_iso = normalize_timestamp(due_at, field_name="due_at")
    with connect(db_path) as conn:
        _require_plant(conn, plant_id)
        cur = conn.execute(
            """
            INSERT INTO reminders (plant_id, due_at, status, note, chat_id)
            VALUES (?, ?, ?, ?, ?)
            """,
            (plant_id, due_iso, status, note, chat_id),
        )
        return int(cur.lastrowid)


def get_reminder(
    reminder_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> dict[str, Any] | None:
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT * FROM reminders WHERE id = ?", (reminder_id,)
        ).fetchone()
        return dict(row) if row is not None else None


def get_active_reminders(
    plant_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> list[dict[str, Any]]:
    with connect(db_path) as conn:
        rows = conn.execute(
            """
            SELECT * FROM reminders
            WHERE plant_id = ? AND status IN ('pending', 'snoozed')
            ORDER BY due_at ASC, id ASC
            """,
            (plant_id,),
        ).fetchall()
        return [dict(row) for row in rows]


def get_due_reminders(
    now: datetime | str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Return due active reminders for living, unmuted plants."""
    now_iso = (
        utc_now_iso()
        if now is None
        else normalize_timestamp(now, field_name="now")
    )
    with connect(db_path) as conn:
        rows = conn.execute(
            """
            SELECT r.*
            FROM reminders AS r
            JOIN plants AS p ON p.id = r.plant_id
            WHERE r.status IN ('pending', 'snoozed')
              AND r.due_at <= ?
              AND p.is_alive = 1
              AND p.is_muted = 0
            ORDER BY r.due_at ASC, r.id ASC
            """,
            (now_iso,),
        ).fetchall()
        return [dict(row) for row in rows]


def reschedule_reminder(
    reminder_id: int,
    new_due_at: datetime | str,
    note: str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> bool:
    """Snooze an active reminder to a new time.

    If ``note`` is not None, it replaces the existing note; otherwise the
    existing note is kept. Returns False if the reminder does not exist.
    """
    due_iso = normalize_timestamp(new_due_at, field_name="new_due_at")
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT status FROM reminders WHERE id = ?", (reminder_id,)
        ).fetchone()
        if row is None:
            return False
        if row["status"] not in ACTIVE_REMINDER_STATUSES:
            raise ValueError(
                f"Only active reminders can be rescheduled; status is {row['status']!r}"
            )
        if note is None:
            conn.execute(
                "UPDATE reminders SET due_at = ?, status = 'snoozed' WHERE id = ?",
                (due_iso, reminder_id),
            )
        else:
            conn.execute(
                """
                UPDATE reminders
                SET due_at = ?, status = 'snoozed', note = ?
                WHERE id = ?
                """,
                (due_iso, note, reminder_id),
            )
        return True


def reschedule_next_reminder(
    plant_id: int,
    new_due_at: datetime | str,
    note: str | None = None,
    *,
    chat_id: int | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Move the earliest active reminder of a plant, or create a snoozed one."""
    due_iso = normalize_timestamp(new_due_at, field_name="new_due_at")
    with connect(db_path) as conn:
        _require_plant(conn, plant_id)
        row = conn.execute(
            """
            SELECT id FROM reminders
            WHERE plant_id = ? AND status IN ('pending', 'snoozed')
            ORDER BY due_at ASC, id ASC
            LIMIT 1
            """,
            (plant_id,),
        ).fetchone()
        if row is not None:
            reminder_id = int(row["id"])
            if note is None:
                conn.execute(
                    "UPDATE reminders SET due_at = ?, status = 'snoozed' WHERE id = ?",
                    (due_iso, reminder_id),
                )
            else:
                conn.execute(
                    """
                    UPDATE reminders
                    SET due_at = ?, status = 'snoozed', note = ?
                    WHERE id = ?
                    """,
                    (due_iso, note, reminder_id),
                )
            if chat_id is not None:
                conn.execute(
                    "UPDATE reminders SET chat_id = ? WHERE id = ?",
                    (chat_id, reminder_id),
                )
            return reminder_id

        cur = conn.execute(
            """
            INSERT INTO reminders (plant_id, due_at, status, note, chat_id)
            VALUES (?, ?, 'snoozed', ?, ?)
            """,
            (plant_id, due_iso, note, chat_id),
        )
        return int(cur.lastrowid)


def close_active_reminders(
    plant_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> int:
    """Mark all pending/snoozed reminders of a plant as done; return the count."""
    with connect(db_path) as conn:
        cur = conn.execute(
            """
            UPDATE reminders
            SET status = 'done'
            WHERE plant_id = ? AND status IN ('pending', 'snoozed')
            """,
            (plant_id,),
        )
        return cur.rowcount


def set_reminder_status(
    reminder_id: int,
    status: str,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> bool:
    if status not in REMINDER_STATUSES:
        allowed = ", ".join(sorted(REMINDER_STATUSES))
        raise ValueError(f"status must be one of: {allowed}")
    with connect(db_path) as conn:
        cur = conn.execute(
            "UPDATE reminders SET status = ? WHERE id = ?",
            (status, reminder_id),
        )
        return cur.rowcount > 0


# ---------------------------------------------------------------------------
# Users and AI usage tracking
# ---------------------------------------------------------------------------


def get_user_tier(
    chat_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> str:
    """Return the user's tier ('free' if no row exists yet)."""
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT tier FROM users WHERE chat_id = ?", (chat_id,)
        ).fetchone()
        return str(row["tier"]) if row is not None else "free"


def set_user_tier(
    chat_id: int,
    tier: str,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> None:
    """Create or update a user's tier."""
    if tier not in USER_TIERS:
        allowed = ", ".join(sorted(USER_TIERS))
        raise ValueError(f"tier must be one of: {allowed}")
    with connect(db_path) as conn:
        conn.execute(
            """
            INSERT INTO users (chat_id, tier, created_at)
            VALUES (?, ?, ?)
            ON CONFLICT(chat_id) DO UPDATE SET tier = excluded.tier
            """,
            (chat_id, tier, utc_now_iso()),
        )


def record_usage(
    chat_id: int,
    kind: str,
    at: datetime | str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Record one AI usage event and return its id."""
    if kind not in USAGE_KINDS:
        allowed = ", ".join(sorted(USAGE_KINDS))
        raise ValueError(f"kind must be one of: {allowed}")
    timestamp = (
        utc_now_iso()
        if at is None
        else normalize_timestamp(at, field_name="at")
    )
    with connect(db_path) as conn:
        cur = conn.execute(
            "INSERT INTO usage_logs (chat_id, kind, created_at) VALUES (?, ?, ?)",
            (chat_id, kind, timestamp),
        )
        return int(cur.lastrowid)


def count_usage(
    chat_id: int,
    *,
    kind: str | None = None,
    since: datetime | str | None = None,
    until: datetime | str | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Count usage events for a chat, optionally filtered by kind/time."""
    if kind is not None and kind not in USAGE_KINDS:
        allowed = ", ".join(sorted(USAGE_KINDS))
        raise ValueError(f"kind must be one of: {allowed}")
    query = "SELECT COUNT(*) FROM usage_logs WHERE chat_id = ?"
    params: list[Any] = [chat_id]
    if kind is not None:
        query += " AND kind = ?"
        params.append(kind)
    if since is not None:
        query += " AND created_at >= ?"
        params.append(normalize_timestamp(since, field_name="since"))
    if until is not None:
        query += " AND created_at < ?"
        params.append(normalize_timestamp(until, field_name="until"))
    with connect(db_path) as conn:
        return int(conn.execute(query, params).fetchone()[0])


def list_usage_logs(
    chat_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> list[dict[str, Any]]:
    with connect(db_path) as conn:
        rows = conn.execute(
            "SELECT * FROM usage_logs WHERE chat_id = ? ORDER BY id ASC",
            (chat_id,),
        ).fetchall()
        return [dict(row) for row in rows]


# ---------------------------------------------------------------------------
# Plant photos
# ---------------------------------------------------------------------------


def add_plant_photo(
    plant_id: int,
    photo_path: str,
    note: str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Store a photo in the plant timeline and update ``latest_photo_path``."""
    photo_path = _require_non_empty_text(photo_path, field_name="photo_path")
    if note is not None:
        note = note.strip() or None
    with connect(db_path) as conn:
        _require_plant(conn, plant_id)
        cur = conn.execute(
            """
            INSERT INTO plant_photos (plant_id, photo_path, note)
            VALUES (?, ?, ?)
            """,
            (plant_id, photo_path, note),
        )
        conn.execute(
            "UPDATE plants SET latest_photo_path = ? WHERE id = ?",
            (photo_path, plant_id),
        )
        return int(cur.lastrowid)


def get_plant_photo(
    photo_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> dict[str, Any] | None:
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT * FROM plant_photos WHERE id = ?", (photo_id,)
        ).fetchone()
        return dict(row) if row is not None else None


def list_plant_photos(
    plant_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> list[dict[str, Any]]:
    """Return all photos of a plant in chronological order."""
    with connect(db_path) as conn:
        rows = conn.execute(
            """
            SELECT * FROM plant_photos
            WHERE plant_id = ?
            ORDER BY created_at ASC, id ASC
            """,
            (plant_id,),
        ).fetchall()
        return [dict(row) for row in rows]


# ---------------------------------------------------------------------------
# Health logs
# ---------------------------------------------------------------------------


def create_health_log(
    plant_id: int,
    symptom: str,
    diagnosis: str | None = None,
    treatment: str | None = None,
    photo_path: str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    symptom = _require_non_empty_text(symptom, field_name="symptom")
    with connect(db_path) as conn:
        _require_plant(conn, plant_id)
        cur = conn.execute(
            """
            INSERT INTO health_logs
                (plant_id, symptom, diagnosis, treatment, photo_path)
            VALUES (?, ?, ?, ?, ?)
            """,
            (plant_id, symptom, diagnosis, treatment, photo_path),
        )
        return int(cur.lastrowid)


def get_health_log(
    log_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> dict[str, Any] | None:
    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT * FROM health_logs WHERE id = ?", (log_id,)
        ).fetchone()
        return dict(row) if row is not None else None


def list_health_logs(
    plant_id: int,
    *,
    status: str | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    if status is not None and status not in HEALTH_STATUSES:
        allowed = ", ".join(sorted(HEALTH_STATUSES))
        raise ValueError(f"status must be one of: {allowed}")
    query = "SELECT * FROM health_logs WHERE plant_id = ?"
    params: list[Any] = [plant_id]
    if status is not None:
        query += " AND status = ?"
        params.append(status)
    query += " ORDER BY created_at DESC, id DESC"
    with connect(db_path) as conn:
        return [dict(row) for row in conn.execute(query, params).fetchall()]


def update_health_log(
    log_id: int,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    **fields: Any,
) -> bool:
    _reject_unknown_fields(fields, HEALTH_WRITABLE_COLUMNS)

    with connect(db_path) as conn:
        row = conn.execute(
            "SELECT id FROM health_logs WHERE id = ?", (log_id,)
        ).fetchone()
        if row is None:
            return False
        if not fields:
            return True

        if "symptom" in fields:
            fields["symptom"] = _require_non_empty_text(
                fields["symptom"], field_name="symptom"
            )
        if "status" in fields and fields["status"] not in HEALTH_STATUSES:
            allowed = ", ".join(sorted(HEALTH_STATUSES))
            raise ValueError(f"status must be one of: {allowed}")

        assignments = ", ".join(f"{column} = ?" for column in fields)
        conn.execute(
            f"UPDATE health_logs SET {assignments} WHERE id = ?",
            [*fields.values(), log_id],
        )
        return True


def resolve_health_log(
    log_id: int,
    treatment: str | None = None,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> bool:
    with connect(db_path) as conn:
        if treatment is None:
            cur = conn.execute(
                "UPDATE health_logs SET status = 'resolved' WHERE id = ?",
                (log_id,),
            )
        else:
            cur = conn.execute(
                """
                UPDATE health_logs
                SET status = 'resolved', treatment = ?
                WHERE id = ?
                """,
                (treatment, log_id),
            )
        return cur.rowcount > 0


# ---------------------------------------------------------------------------
# Products (scraper / affiliate shop recommendations)
# ---------------------------------------------------------------------------


def _prepare_product(
    item: dict[str, Any], *, now: str
) -> tuple[Any, ...]:
    if not isinstance(item, dict):
        raise ValueError("Product entries must be dictionaries")
    category = item.get("category")
    if category not in PRODUCT_CATEGORIES:
        allowed = ", ".join(PRODUCT_CATEGORIES)
        raise ValueError(f"category must be one of: {allowed}")
    shop_name = item.get("shop_name")
    if shop_name not in PRODUCT_SHOPS:
        allowed = ", ".join(PRODUCT_SHOPS)
        raise ValueError(f"shop_name must be one of: {allowed}")
    title = _require_non_empty_text(item.get("title"), field_name="title")
    product_url = _require_non_empty_text(
        item.get("product_url"), field_name="product_url"
    )
    price = item.get("price_eur")
    if price is not None:
        if isinstance(price, bool):
            raise ValueError("price_eur must be a number or None")
        try:
            price = float(price)
        except (TypeError, ValueError) as exc:
            raise ValueError("price_eur must be a number or None") from exc
        if price < 0 or price != price:
            raise ValueError("price_eur must be a non-negative number")
    unit_info = item.get("unit_info")
    if unit_info is not None:
        unit_info = str(unit_info).strip() or None
    affiliate_url = item.get("affiliate_url")
    if affiliate_url is not None:
        affiliate_url = str(affiliate_url).strip() or None
    image_url = item.get("image_url")
    if image_url is not None:
        image_url = str(image_url).strip() or None
    last_scraped_at = item.get("last_scraped_at")
    if last_scraped_at is None:
        last_scraped_at = now
    else:
        last_scraped_at = normalize_timestamp(
            last_scraped_at, field_name="last_scraped_at"
        )
    is_austrian = item.get("is_austrian", shop_name != "amazon.at")
    in_stock = item.get("in_stock", True)
    return (
        category,
        title,
        shop_name,
        1 if is_austrian else 0,
        price,
        unit_info,
        product_url,
        affiliate_url,
        image_url,
        1 if in_stock else 0,
        last_scraped_at,
    )


def upsert_products(
    products: list[dict[str, Any]],
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Insert or update scraped/fallback products; return rows written."""
    now = utc_now_iso()
    rows = [_prepare_product(item, now=now) for item in products]
    if not rows:
        return 0
    with connect(db_path) as conn:
        conn.executemany(
            """
            INSERT INTO products (
                category, title, shop_name, is_austrian, price_eur,
                unit_info, product_url, affiliate_url, image_url, in_stock,
                last_scraped_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(category, shop_name, product_url) DO UPDATE SET
                title = excluded.title,
                is_austrian = excluded.is_austrian,
                price_eur = excluded.price_eur,
                unit_info = excluded.unit_info,
                affiliate_url = excluded.affiliate_url,
                image_url = COALESCE(excluded.image_url, products.image_url),
                in_stock = excluded.in_stock,
                last_scraped_at = excluded.last_scraped_at
            """,
            rows,
        )
    return len(rows)


def list_products(
    *,
    category: str | None = None,
    shop_name: str | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    if category is not None and category not in PRODUCT_CATEGORIES:
        allowed = ", ".join(PRODUCT_CATEGORIES)
        raise ValueError(f"category must be one of: {allowed}")
    if shop_name is not None and shop_name not in PRODUCT_SHOPS:
        allowed = ", ".join(PRODUCT_SHOPS)
        raise ValueError(f"shop_name must be one of: {allowed}")
    query = "SELECT * FROM products WHERE 1 = 1"
    params: list[Any] = []
    if category is not None:
        query += " AND category = ?"
        params.append(category)
    if shop_name is not None:
        query += " AND shop_name = ?"
        params.append(shop_name)
    query += (
        " ORDER BY category ASC, is_austrian DESC,"
        " (price_eur IS NULL) ASC, price_eur ASC, id ASC"
    )
    with connect(db_path) as conn:
        return [dict(row) for row in conn.execute(query, params).fetchall()]


# ---------------------------------------------------------------------------
# GDPR / chat deletion
# ---------------------------------------------------------------------------


def delete_chat_data(
    chat_id: int, *, db_path: str | Path = DEFAULT_DB_PATH
) -> dict[str, Any]:
    """Delete all rows for a chat and return counts plus photo paths to remove.

    Photo files are not touched here. Callers should unlink the returned
    ``photo_paths`` after this function succeeds.
    """
    with connect(db_path) as conn:
        plant_rows = conn.execute(
            "SELECT id, latest_photo_path FROM plants WHERE chat_id = ?",
            (chat_id,),
        ).fetchall()
        # Usage/quota data belongs to the chat too and is removed even if no
        # plants exist (e.g. after the last plant was archived).
        conn.execute("DELETE FROM usage_logs WHERE chat_id = ?", (chat_id,))
        conn.execute("DELETE FROM users WHERE chat_id = ?", (chat_id,))
        # Reminders this chat set for plants that live in another chat.
        conn.execute(
            """
            DELETE FROM reminders
            WHERE chat_id = ?
              AND plant_id NOT IN (SELECT id FROM plants WHERE chat_id = ?)
            """,
            (chat_id, chat_id),
        )
        if not plant_rows:
            return {
                "plants": 0,
                "reminders": 0,
                "health_logs": 0,
                "photo_paths": [],
            }

        plant_ids = [int(row["id"]) for row in plant_rows]
        placeholders = ", ".join("?" for _ in plant_ids)
        reminder_count = conn.execute(
            f"SELECT COUNT(*) FROM reminders WHERE plant_id IN ({placeholders})",
            plant_ids,
        ).fetchone()[0]
        health_rows = conn.execute(
            f"SELECT photo_path FROM health_logs WHERE plant_id IN ({placeholders})",
            plant_ids,
        ).fetchall()
        plant_photo_rows = conn.execute(
            f"SELECT photo_path FROM plant_photos WHERE plant_id IN ({placeholders})",
            plant_ids,
        ).fetchall()

        photo_paths = {
            row["latest_photo_path"]
            for row in plant_rows
            if row["latest_photo_path"]
        }
        photo_paths.update(
            row["photo_path"] for row in health_rows if row["photo_path"]
        )
        photo_paths.update(
            row["photo_path"]
            for row in plant_photo_rows
            if row["photo_path"]
        )

        cur = conn.execute("DELETE FROM plants WHERE chat_id = ?", (chat_id,))
        return {
            "plants": cur.rowcount,
            "reminders": int(reminder_count),
            "health_logs": len(health_rows),
            "photo_paths": sorted(photo_paths),
        }


if __name__ == "__main__":
    init_db()
    print(f"Datenbank initialisiert: {DEFAULT_DB_PATH}")
