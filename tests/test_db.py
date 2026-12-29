"""Tests for db.py (run with: python -m unittest discover -s tests -v)."""

from __future__ import annotations

import re
import tempfile
import unittest
from pathlib import Path

from db import (
    SCHEMA,
    add_plant_photo,
    archive_plant,
    connect,
    count_usage,
    create_health_log,
    create_plant,
    create_reminder,
    delete_chat_data,
    find_plant_by_name,
    find_plants_by_name,
    get_active_reminders,
    get_due_reminders,
    get_health_log,
    get_plant,
    get_plant_photo,
    get_reminder,
    get_user_tier,
    init_db,
    list_health_logs,
    list_plant_photos,
    list_plants,
    list_products,
    list_usage_logs,
    mark_watered,
    normalize_timestamp,
    record_usage,
    reschedule_next_reminder,
    reschedule_reminder,
    resolve_health_log,
    set_reminder_status,
    set_user_tier,
    update_health_log,
    update_plant,
    upsert_products,
)

EXPECTED_PLANT_COLUMNS = [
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
    "app_pending",
    "next_watering_on",
    "leaf_count",
    "leaf_size_cm",
]
EXPECTED_REMINDER_COLUMNS = ["id", "plant_id", "due_at", "status", "note", "chat_id"]
EXPECTED_PLANT_PHOTO_COLUMNS = [
    "id",
    "plant_id",
    "photo_path",
    "note",
    "created_at",
]
EXPECTED_HEALTH_COLUMNS = [
    "id",
    "plant_id",
    "symptom",
    "diagnosis",
    "treatment",
    "status",
    "photo_path",
    "created_at",
]
EXPECTED_PRODUCT_COLUMNS = [
    "id",
    "category",
    "title",
    "shop_name",
    "is_austrian",
    "price_eur",
    "unit_info",
    "product_url",
    "affiliate_url",
    "image_url",
    "in_stock",
    "last_scraped_at",
]
ISO_UTC_PATTERN = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z$")


class DatabaseTestCase(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.db_path = Path(self._tmp.name) / "test.db"
        init_db(self.db_path)

    def tearDown(self) -> None:
        self._tmp.cleanup()


class SchemaAndPlantTests(DatabaseTestCase):
    def test_init_is_idempotent_and_schema_is_complete(self) -> None:
        init_db(self.db_path)

        with connect(self.db_path) as conn:
            tables = {
                row["name"]
                for row in conn.execute(
                    "SELECT name FROM sqlite_master WHERE type = 'table'"
                )
            }
            plant_columns = [
                row["name"] for row in conn.execute("PRAGMA table_info(plants)")
            ]
            reminder_columns = [
                row["name"]
                for row in conn.execute("PRAGMA table_info(reminders)")
            ]
            health_columns = [
                row["name"]
                for row in conn.execute("PRAGMA table_info(health_logs)")
            ]
            plant_photo_columns = [
                row["name"]
                for row in conn.execute("PRAGMA table_info(plant_photos)")
            ]
            product_columns = [
                row["name"] for row in conn.execute("PRAGMA table_info(products)")
            ]

        self.assertTrue(
            {
                "plants",
                "reminders",
                "health_logs",
                "plant_photos",
                "users",
                "usage_logs",
                "products",
            }
            <= tables
        )
        self.assertEqual(plant_columns, EXPECTED_PLANT_COLUMNS)
        self.assertEqual(reminder_columns, EXPECTED_REMINDER_COLUMNS)
        self.assertEqual(health_columns, EXPECTED_HEALTH_COLUMNS)
        self.assertEqual(plant_photo_columns, EXPECTED_PLANT_PHOTO_COLUMNS)
        self.assertEqual(product_columns, EXPECTED_PRODUCT_COLUMNS)

    def test_init_db_migrates_existing_plants_table_and_keeps_data(self) -> None:
        legacy_db = Path(self._tmp.name) / "legacy.db"
        legacy_schema = SCHEMA.replace("    persona_key TEXT,\n", "")
        self.assertNotIn("persona_key", legacy_schema)
        with connect(legacy_db) as conn:
            conn.executescript(legacy_schema)
            conn.execute(
                "INSERT INTO plants (chat_id, nickname, persona_prompt) "
                "VALUES (7, 'Brian', 'alte Persönlichkeit')"
            )

        init_db(legacy_db)
        init_db(legacy_db)

        plant = list_plants(7, db_path=legacy_db)[0]
        self.assertEqual(plant["nickname"], "Brian")
        self.assertEqual(plant["persona_prompt"], "alte Persönlichkeit")
        self.assertIsNone(plant["persona_key"])

    def test_minimal_plant_uses_sensible_defaults(self) -> None:
        plant_id = create_plant(42, "  Brian  ", db_path=self.db_path)
        plant = get_plant(plant_id, db_path=self.db_path)

        self.assertIsNotNone(plant)
        assert plant is not None
        self.assertEqual(plant["nickname"], "Brian")
        self.assertEqual(plant["chat_id"], 42)
        self.assertEqual(plant["is_alive"], 1)
        self.assertEqual(plant["is_muted"], 0)
        self.assertEqual(plant["winter_interval_factor"], 1.0)
        self.assertEqual(plant["toxicity_pets"], "unbekannt")
        self.assertEqual(plant["toxicity_kids"], "unbekannt")
        self.assertEqual(plant["verbosity"], "normal")
        self.assertRegex(plant["created_at"], ISO_UTC_PATTERN)
        for field in (
            "scientific_name",
            "parent_id",
            "room",
            "is_near_heater",
            "has_drainage",
            "water_interval_days",
            "water_amount_ml",
            "last_watered_at",
            "persona_prompt",
            "persona_key",
            "latest_photo_path",
        ):
            self.assertIsNone(plant[field], field)

    def test_create_update_lookup_and_timestamp_normalization(self) -> None:
        parent_id = create_plant(
            -1001,
            "Mutti",
            db_path=self.db_path,
            room="Wohnzimmer",
            scientific_name="Monstera deliciosa",
        )
        child_id = create_plant(
            -1001,
            "Grün",
            db_path=self.db_path,
            parent_id=parent_id,
            scientific_name="Monstera deliciosa 'Thai Constellation'",
            last_watered_at="2026-01-02T10:00:00+01:00",
            last_repotted_at="2026-01-03T08:30:00",
            water_interval_days=7,
        )

        child = get_plant(child_id, db_path=self.db_path)
        assert child is not None
        self.assertEqual(child["last_watered_at"], "2026-01-02T09:00:00Z")
        self.assertEqual(child["last_repotted_at"], "2026-01-03T08:30:00Z")

        # Nickname lookup is Unicode case-insensitive.
        self.assertEqual(
            find_plant_by_name(-1001, "grün", db_path=self.db_path)["id"],
            child_id,
        )
        # Scientific name is a fallback when no nickname matches.
        self.assertEqual(
            find_plant_by_name(
                -1001, "MONSTERA DELICIOSA", db_path=self.db_path
            )["id"],
            parent_id,
        )
        # Nickname matches take precedence over scientific-name matches.
        self.assertEqual(
            find_plant_by_name(
                -1001, "monstera deliciosa 'thai constellation'", db_path=self.db_path
            )["id"],
            child_id,
        )
        self.assertIsNone(
            find_plant_by_name(-1001, "unbekannt", db_path=self.db_path)
        )
        self.assertEqual(
            find_plants_by_name(-1001, "  ", db_path=self.db_path), []
        )

        self.assertTrue(
            update_plant(
                child_id,
                db_path=self.db_path,
                nickname="Grüni",
                room="Bad",
                water_interval_days=10,
                is_near_heater=0,
                toxicity_pets="giftig",
                last_watered_at="2026-01-04T00:00:00Z",
            )
        )
        updated = get_plant(child_id, db_path=self.db_path)
        assert updated is not None
        self.assertEqual(updated["nickname"], "Grüni")
        self.assertEqual(updated["room"], "Bad")
        self.assertEqual(updated["water_interval_days"], 10)
        self.assertEqual(updated["is_near_heater"], 0)
        self.assertEqual(updated["toxicity_pets"], "giftig")
        self.assertEqual(updated["last_watered_at"], "2026-01-04T00:00:00Z")
        self.assertEqual(updated["parent_id"], parent_id)

        # A separate chat can use the same nickname.
        other_chat_id = create_plant(77, "Grüni", db_path=self.db_path)
        self.assertNotEqual(other_chat_id, child_id)
        self.assertEqual(
            find_plant_by_name(77, "GRÜNI", db_path=self.db_path)["id"],
            other_chat_id,
        )

    def test_validation_and_errors(self) -> None:
        plant_id = create_plant(1, "Brian", db_path=self.db_path)

        with self.assertRaises(ValueError):
            create_plant(1, "   ", db_path=self.db_path)
        with self.assertRaises(ValueError):
            create_plant(1, "X", db_path=self.db_path, unknown_field=1)
        with self.assertRaises(ValueError):
            create_plant(1, "X", db_path=self.db_path, created_at="2026-01-01")
        with self.assertRaises(ValueError):
            create_plant(
                1,
                "X",
                db_path=self.db_path,
                last_watered_at="gestern",
            )
        with self.assertRaises(ValueError):
            update_plant(plant_id, db_path=self.db_path, chat_id=2)
        with self.assertRaises(ValueError):
            update_plant(plant_id, db_path=self.db_path, id=2)
        with self.assertRaises(ValueError):
            update_plant(plant_id, db_path=self.db_path, nickname="")
        self.assertFalse(update_plant(9999, db_path=self.db_path, room="Bad"))
        self.assertTrue(update_plant(plant_id, db_path=self.db_path))
        self.assertIsNone(mark_watered(9999, db_path=self.db_path))

    def test_archive_and_mark_watered(self) -> None:
        early_id = create_plant(1, "Ficus", db_path=self.db_path)
        late_id = create_plant(1, "ficus", db_path=self.db_path)
        other_id = create_plant(2, "Ficus", db_path=self.db_path)

        self.assertEqual(
            [p["id"] for p in find_plants_by_name(1, "FICUS", db_path=self.db_path)],
            [early_id, late_id],
        )
        with self.assertRaises(ValueError):
            find_plant_by_name(1, "Ficus", db_path=self.db_path)

        self.assertTrue(archive_plant(early_id, "eingegangen", db_path=self.db_path))
        self.assertFalse(archive_plant(9999, db_path=self.db_path))
        archived = get_plant(early_id, db_path=self.db_path)
        assert archived is not None
        self.assertEqual(archived["is_alive"], 0)
        self.assertEqual(archived["archive_reason"], "eingegangen")

        self.assertEqual(
            find_plant_by_name(1, "Ficus", db_path=self.db_path)["id"], late_id
        )
        self.assertEqual(len(list_plants(1, db_path=self.db_path)), 1)
        self.assertEqual(
            len(list_plants(1, include_archived=True, db_path=self.db_path)), 2
        )
        self.assertEqual(
            len(
                find_plants_by_name(
                    1, "Ficus", include_archived=True, db_path=self.db_path
                )
            ),
            2,
        )
        self.assertEqual(
            find_plant_by_name(2, "Ficus", db_path=self.db_path)["id"], other_id
        )

        watered = mark_watered(
            late_id, "2026-02-01T06:00:00+01:00", db_path=self.db_path
        )
        assert watered is not None
        self.assertEqual(watered["last_watered_at"], "2026-02-01T05:00:00Z")
        self.assertRegex(
            mark_watered(late_id, db_path=self.db_path)["last_watered_at"],
            ISO_UTC_PATTERN,
        )

    def test_parent_must_exist_belong_to_chat_and_not_cycle(self) -> None:
        first_id = create_plant(1, "A", db_path=self.db_path)
        other_chat_id = create_plant(2, "B", db_path=self.db_path)
        second_id = create_plant(
            1, "C", db_path=self.db_path, parent_id=first_id
        )

        with self.assertRaises(ValueError):
            create_plant(1, "D", db_path=self.db_path, parent_id=other_chat_id)
        with self.assertRaises(ValueError):
            create_plant(1, "D", db_path=self.db_path, parent_id=9999)
        with self.assertRaises(ValueError):
            update_plant(first_id, db_path=self.db_path, parent_id=first_id)
        with self.assertRaises(ValueError):
            update_plant(first_id, db_path=self.db_path, parent_id=second_id)
        with self.assertRaises(ValueError):
            update_plant(
                first_id, db_path=self.db_path, parent_id=other_chat_id
            )

        # Clearing the parent is allowed.
        self.assertTrue(
            update_plant(second_id, db_path=self.db_path, parent_id=None)
        )
        second = get_plant(second_id, db_path=self.db_path)
        assert second is not None
        self.assertIsNone(second["parent_id"])


class ReminderTests(DatabaseTestCase):
    def test_due_reschedule_and_status_flow(self) -> None:
        plant_id = create_plant(1, "Brian", db_path=self.db_path)
        late_id = create_reminder(
            plant_id, "2026-01-01T10:00:00Z", "Gießen", db_path=self.db_path
        )
        early_id = create_reminder(
            plant_id, "2026-01-01T09:00:00Z", "Kontrolle", db_path=self.db_path
        )

        self.assertEqual(
            get_due_reminders("2026-01-01T08:59:59Z", db_path=self.db_path), []
        )
        self.assertEqual(
            [r["id"] for r in get_due_reminders("2026-01-01T09:00:00Z", db_path=self.db_path)],
            [early_id],
        )
        self.assertEqual(
            [
                r["id"]
                for r in get_due_reminders("2026-01-01T10:00:00Z", db_path=self.db_path)
            ],
            [early_id, late_id],
        )

        # Reschedule picks the earliest active reminder.
        moved_id = reschedule_next_reminder(
            plant_id,
            "2026-01-01T18:00:00+01:00",
            "Abends",
            db_path=self.db_path,
        )
        self.assertEqual(moved_id, early_id)
        moved = get_reminder(moved_id, db_path=self.db_path)
        assert moved is not None
        self.assertEqual(moved["status"], "snoozed")
        self.assertEqual(moved["due_at"], "2026-01-01T17:00:00Z")
        self.assertEqual(moved["note"], "Abends")
        self.assertEqual(
            [r["id"] for r in get_active_reminders(plant_id, db_path=self.db_path)],
            [late_id, early_id],
        )

        # Rescheduling without a note keeps the old note.
        self.assertTrue(
            reschedule_reminder(
                late_id, "2026-01-01T12:00:00Z", db_path=self.db_path
            )
        )
        rescheduled = get_reminder(late_id, db_path=self.db_path)
        assert rescheduled is not None
        self.assertEqual(rescheduled["status"], "snoozed")
        self.assertEqual(rescheduled["due_at"], "2026-01-01T12:00:00Z")
        self.assertEqual(rescheduled["note"], "Gießen")
        self.assertFalse(
            reschedule_reminder(9999, "2026-01-01T12:00:00Z", db_path=self.db_path)
        )

        # Done reminders are not due and cannot be rescheduled.
        self.assertTrue(
            set_reminder_status(late_id, "done", db_path=self.db_path)
        )
        self.assertFalse(
            set_reminder_status(9999, "done", db_path=self.db_path)
        )
        self.assertEqual(
            [
                r["id"]
                for r in get_due_reminders("2026-01-01T23:00:00Z", db_path=self.db_path)
            ],
            [early_id],
        )
        with self.assertRaises(ValueError):
            reschedule_reminder(late_id, "2026-01-01T23:00:00Z", db_path=self.db_path)
        with self.assertRaises(ValueError):
            set_reminder_status(late_id, "cancelled", db_path=self.db_path)
        with self.assertRaises(ValueError):
            create_reminder(plant_id, "2026-01-01T10:00:00Z", status="done", db_path=self.db_path)
        with self.assertRaises(ValueError):
            create_reminder(plant_id, "morgen", db_path=self.db_path)
        with self.assertRaises(ValueError):
            create_reminder(9999, "2026-01-01T10:00:00Z", db_path=self.db_path)

    def test_reschedule_next_creates_when_no_active_reminder(self) -> None:
        plant_id = create_plant(1, "Brian", db_path=self.db_path)
        reminder_id = reschedule_next_reminder(
            plant_id, "2026-01-02T09:00:00Z", "Neu", db_path=self.db_path
        )
        reminder = get_reminder(reminder_id, db_path=self.db_path)
        assert reminder is not None
        self.assertEqual(reminder["due_at"], "2026-01-02T09:00:00Z")
        self.assertEqual(reminder["status"], "snoozed")
        self.assertEqual(reminder["note"], "Neu")
        self.assertEqual(reminder["plant_id"], plant_id)
        with self.assertRaises(ValueError):
            reschedule_next_reminder(9999, "2026-01-02T09:00:00Z", db_path=self.db_path)

    def test_due_reminders_skip_muted_and_archived_plants(self) -> None:
        muted_id = create_plant(1, "Muted", db_path=self.db_path)
        muted_reminder = create_reminder(
            muted_id, "2026-01-01T09:00:00Z", db_path=self.db_path
        )
        update_plant(muted_id, db_path=self.db_path, is_muted=1)
        self.assertEqual(
            get_due_reminders("2026-01-01T12:00:00Z", db_path=self.db_path), []
        )

        update_plant(muted_id, db_path=self.db_path, is_muted=0)
        self.assertEqual(
            [
                r["id"]
                for r in get_due_reminders(
                    "2026-01-01T12:00:00Z", db_path=self.db_path
                )
            ],
            [muted_reminder],
        )

        archived_reminder = create_reminder(
            muted_id, "2026-01-01T09:30:00Z", db_path=self.db_path
        )
        archive_plant(muted_id, "kaputt", db_path=self.db_path)
        archived = get_reminder(archived_reminder, db_path=self.db_path)
        assert archived is not None
        self.assertEqual(archived["status"], "done")
        self.assertEqual(
            get_due_reminders("2026-01-01T12:00:00Z", db_path=self.db_path), []
        )


class PlantPhotoTests(DatabaseTestCase):
    def test_add_and_list_plant_photos_updates_latest(self) -> None:
        plant_id = create_plant(7, "Brian", db_path=self.db_path)
        first = add_plant_photo(
            plant_id, "photos/7/1/a.jpg", note="  erster Check  ", db_path=self.db_path
        )
        second = add_plant_photo(
            plant_id, "photos/7/1/b.jpg", db_path=self.db_path
        )

        photos = list_plant_photos(plant_id, db_path=self.db_path)
        self.assertEqual([p["id"] for p in photos], [first, second])
        self.assertEqual([p["photo_path"] for p in photos], [
            "photos/7/1/a.jpg",
            "photos/7/1/b.jpg",
        ])
        self.assertEqual(photos[0]["note"], "erster Check")
        self.assertIsNone(photos[1]["note"])
        self.assertRegex(photos[0]["created_at"], ISO_UTC_PATTERN)
        self.assertEqual(get_plant_photo(first, db_path=self.db_path)["photo_path"], "photos/7/1/a.jpg")
        self.assertIsNone(get_plant_photo(9999, db_path=self.db_path))

        plant = get_plant(plant_id, db_path=self.db_path)
        assert plant is not None
        self.assertEqual(plant["latest_photo_path"], "photos/7/1/b.jpg")

        with self.assertRaises(ValueError):
            add_plant_photo(plant_id, "   ", db_path=self.db_path)
        with self.assertRaises(ValueError):
            add_plant_photo(9999, "photos/x.jpg", db_path=self.db_path)

    def test_delete_chat_data_includes_timeline_photos(self) -> None:
        plant_id = create_plant(10, "Brian", db_path=self.db_path)
        add_plant_photo(plant_id, "photos/10/1/a.jpg", db_path=self.db_path)
        add_plant_photo(plant_id, "photos/10/1/b.jpg", db_path=self.db_path)
        create_health_log(
            plant_id,
            "Flecken",
            photo_path="photos/10/1/b.jpg",
            db_path=self.db_path,
        )
        result = delete_chat_data(10, db_path=self.db_path)
        self.assertEqual(
            result["photo_paths"],
            ["photos/10/1/a.jpg", "photos/10/1/b.jpg"],
        )
        self.assertEqual(list_plant_photos(plant_id, db_path=self.db_path), [])


class HealthLogTests(DatabaseTestCase):
    def test_health_log_crud(self) -> None:
        plant_id = create_plant(1, "Brian", db_path=self.db_path)
        first_id = create_health_log(
            plant_id,
            "Gelbe Blätter",
            "Überwässerung",
            "Weniger gießen",
            "photos/1.jpg",
            db_path=self.db_path,
        )
        second_id = create_health_log(
            plant_id, "Braune Flecken", db_path=self.db_path
        )

        self.assertEqual(
            [log["id"] for log in list_health_logs(plant_id, db_path=self.db_path)],
            [second_id, first_id],
        )
        self.assertEqual(
            [log["id"] for log in list_health_logs(plant_id, status="active", db_path=self.db_path)],
            [second_id, first_id],
        )
        self.assertEqual(
            list_health_logs(plant_id, status="resolved", db_path=self.db_path), []
        )
        first = get_health_log(first_id, db_path=self.db_path)
        assert first is not None
        self.assertEqual(first["symptom"], "Gelbe Blätter")
        self.assertEqual(first["diagnosis"], "Überwässerung")
        self.assertEqual(first["treatment"], "Weniger gießen")
        self.assertEqual(first["status"], "active")
        self.assertEqual(first["photo_path"], "photos/1.jpg")
        self.assertRegex(first["created_at"], ISO_UTC_PATTERN)

        self.assertTrue(
            update_health_log(
                second_id,
                db_path=self.db_path,
                diagnosis="Schädlinge",
                treatment="Kontrollieren",
            )
        )
        self.assertTrue(update_health_log(second_id, db_path=self.db_path))
        self.assertFalse(update_health_log(9999, db_path=self.db_path, diagnosis="x"))

        self.assertTrue(
            resolve_health_log(first_id, "Umtopfen", db_path=self.db_path)
        )
        resolved = get_health_log(first_id, db_path=self.db_path)
        assert resolved is not None
        self.assertEqual(resolved["status"], "resolved")
        self.assertEqual(resolved["treatment"], "Umtopfen")
        self.assertTrue(resolve_health_log(second_id, db_path=self.db_path))
        self.assertFalse(resolve_health_log(9999, db_path=self.db_path))
        self.assertEqual(
            list_health_logs(plant_id, status="active", db_path=self.db_path), []
        )
        self.assertEqual(
            len(list_health_logs(plant_id, status="resolved", db_path=self.db_path)),
            2,
        )

        with self.assertRaises(ValueError):
            create_health_log(plant_id, "   ", db_path=self.db_path)
        with self.assertRaises(ValueError):
            create_health_log(9999, "Welk", db_path=self.db_path)
        with self.assertRaises(ValueError):
            list_health_logs(plant_id, status="offen", db_path=self.db_path)
        with self.assertRaises(ValueError):
            update_health_log(first_id, db_path=self.db_path, plant_id=2)
        with self.assertRaises(ValueError):
            update_health_log(first_id, db_path=self.db_path, status="offen")
        with self.assertRaises(ValueError):
            update_health_log(first_id, db_path=self.db_path, symptom=" ")


class DeleteChatDataTests(DatabaseTestCase):
    def test_delete_chat_data_cascades_and_returns_photo_paths(self) -> None:
        parent_id = create_plant(
            100,
            "Mutti",
            latest_photo_path="photos/parent.jpg",
            db_path=self.db_path,
        )
        child_id = create_plant(
            100, "Kind", parent_id=parent_id, db_path=self.db_path
        )
        create_reminder(parent_id, "2026-01-01T09:00:00Z", db_path=self.db_path)
        create_reminder(
            child_id, "2026-01-01T10:00:00Z", "snooze", db_path=self.db_path
        )
        create_health_log(
            parent_id, "Flecken", photo_path="photos/health-1.jpg", db_path=self.db_path
        )
        create_health_log(child_id, "Welk", photo_path="photos/health-1.jpg", db_path=self.db_path)
        create_health_log(parent_id, "Unklar", db_path=self.db_path)
        add_plant_photo(parent_id, "photos/timeline-parent.jpg", db_path=self.db_path)
        add_plant_photo(child_id, "photos/parent.jpg", db_path=self.db_path)

        other_plant = create_plant(
            200,
            "Bleibt",
            latest_photo_path="photos/other.jpg",
            db_path=self.db_path,
        )
        create_reminder(other_plant, "2026-01-01T09:00:00Z", db_path=self.db_path)
        create_health_log(
            other_plant, "Durst", photo_path="photos/other-health.jpg", db_path=self.db_path
        )

        result = delete_chat_data(100, db_path=self.db_path)
        self.assertEqual(
            result,
            {
                "plants": 2,
                "reminders": 2,
                "health_logs": 3,
                "photo_paths": sorted(
                    [
                        "photos/parent.jpg",
                        "photos/health-1.jpg",
                        "photos/timeline-parent.jpg",
                    ]
                ),
            },
        )

        self.assertEqual(list_plants(100, include_archived=True, db_path=self.db_path), [])
        self.assertEqual(get_plant(parent_id, db_path=self.db_path), None)
        self.assertEqual(get_plant(child_id, db_path=self.db_path), None)
        with connect(self.db_path) as conn:
            self.assertEqual(
                conn.execute("SELECT COUNT(*) FROM reminders").fetchone()[0], 1
            )
            self.assertEqual(
                conn.execute("SELECT COUNT(*) FROM health_logs").fetchone()[0], 1
            )
            self.assertEqual(
                conn.execute("SELECT COUNT(*) FROM plant_photos").fetchone()[0], 0
            )

        survivor = get_plant(other_plant, db_path=self.db_path)
        assert survivor is not None
        self.assertEqual(survivor["nickname"], "Bleibt")
        self.assertEqual(
            delete_chat_data(100, db_path=self.db_path),
            {"plants": 0, "reminders": 0, "health_logs": 0, "photo_paths": []},
        )
        self.assertEqual(
            delete_chat_data(999, db_path=self.db_path),
            {"plants": 0, "reminders": 0, "health_logs": 0, "photo_paths": []},
        )


class UsageAndUserTests(DatabaseTestCase):
    def test_tier_and_usage_tracking(self) -> None:
        self.assertEqual(get_user_tier(42, db_path=self.db_path), "free")
        set_user_tier(42, "pro", db_path=self.db_path)
        self.assertEqual(get_user_tier(42, db_path=self.db_path), "pro")
        set_user_tier(42, "free", db_path=self.db_path)
        self.assertEqual(get_user_tier(42, db_path=self.db_path), "free")
        with self.assertRaises(ValueError):
            set_user_tier(42, "gold", db_path=self.db_path)

        first = record_usage(
            42,
            "chat",
            at="2026-07-01T10:00:00Z",
            db_path=self.db_path,
        )
        second = record_usage(
            42,
            "photo",
            at="2026-07-01T10:01:00Z",
            db_path=self.db_path,
        )
        record_usage(43, "chat", at="2026-07-01T10:00:00Z", db_path=self.db_path)

        self.assertEqual(
            count_usage(42, db_path=self.db_path), 2
        )
        self.assertEqual(
            count_usage(42, kind="chat", db_path=self.db_path), 1
        )
        self.assertEqual(
            count_usage(
                42,
                since="2026-07-01T10:00:30Z",
                db_path=self.db_path,
            ),
            1,
        )
        logs = list_usage_logs(42, db_path=self.db_path)
        self.assertEqual([row["id"] for row in logs], [first, second])
        with self.assertRaises(ValueError):
            record_usage(42, "bad", db_path=self.db_path)
        with self.assertRaises(ValueError):
            count_usage(42, kind="bad", db_path=self.db_path)

    def test_delete_chat_data_removes_usage_and_user(self) -> None:
        record_usage(55, "chat", at="2026-07-01T10:00:00Z", db_path=self.db_path)
        set_user_tier(55, "pro", db_path=self.db_path)
        record_usage(56, "chat", at="2026-07-01T10:00:00Z", db_path=self.db_path)
        result = delete_chat_data(55, db_path=self.db_path)
        self.assertEqual(
            result,
            {"plants": 0, "reminders": 0, "health_logs": 0, "photo_paths": []},
        )
        self.assertEqual(count_usage(55, db_path=self.db_path), 0)
        self.assertEqual(get_user_tier(55, db_path=self.db_path), "free")
        self.assertEqual(count_usage(56, db_path=self.db_path), 1)


class ProductsTests(DatabaseTestCase):
    def test_upsert_products_updates_on_conflict_and_lists_sorted(self) -> None:
        base = {
            "category": "nematoden",
            "title": "Nematoden 10 m²",
            "shop_name": "gartenwelt.at",
            "is_austrian": True,
            "price_eur": 19.99,
            "unit_info": "10 m²",
            "product_url": "https://www.gartenwelt.at/set-10",
            "affiliate_url": "https://www.gartenwelt.at/set-10?ref=x",
            "in_stock": True,
            "last_scraped_at": "2026-07-15T10:00:00Z",
        }
        self.assertEqual(upsert_products([base], db_path=self.db_path), 1)
        updated = dict(base, price_eur=17.5, in_stock=False)
        self.assertEqual(upsert_products([updated], db_path=self.db_path), 1)
        rows = list_products(category="nematoden", db_path=self.db_path)
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["price_eur"], 17.5)
        self.assertEqual(rows[0]["in_stock"], 0)
        self.assertEqual(rows[0]["last_scraped_at"], "2026-07-15T10:00:00Z")

        upsert_products(
            [
                {
                    "category": "nematoden",
                    "title": "Günstig",
                    "shop_name": "bellaflora.at",
                    "price_eur": 9.5,
                    "product_url": "https://www.bellaflora.at/a",
                },
                {
                    "category": "nematoden",
                    "title": "Amazon",
                    "shop_name": "amazon.at",
                    "price_eur": 8.0,
                    "product_url": "https://www.amazon.at/dp/x",
                },
            ],
            db_path=self.db_path,
        )
        all_rows = list_products(category="nematoden", db_path=self.db_path)
        self.assertEqual(len(all_rows), 3)
        self.assertEqual(all_rows[0]["shop_name"], "bellaflora.at")
        self.assertEqual(all_rows[0]["is_austrian"], 1)
        self.assertEqual(all_rows[1]["title"], "Nematoden 10 m²")
        self.assertEqual(all_rows[2]["is_austrian"], 0)
        self.assertEqual(
            len(list_products(shop_name="amazon.at", db_path=self.db_path)), 1
        )

    def test_invalid_products_are_rejected(self) -> None:
        valid = {
            "category": "samen",
            "title": "Tagetes",
            "shop_name": "samen-maier.at",
            "product_url": "https://www.samen-maier.at/produkt/tagetes",
        }
        for field, value in (
            ("category", "unkraut"),
            ("shop_name", "ebay.at"),
            ("title", " "),
            ("product_url", ""),
            ("price_eur", -1),
            ("price_eur", "billig"),
        ):
            with self.subTest(field=field, value=value):
                bad = dict(valid)
                bad[field] = value
                with self.assertRaises(ValueError):
                    upsert_products([bad], db_path=self.db_path)
        with self.assertRaises(ValueError):
            list_products(category="nope", db_path=self.db_path)


class TimestampTests(unittest.TestCase):
    def test_normalize_timestamp(self) -> None:
        self.assertEqual(
            normalize_timestamp("2026-03-29T02:30:00+01:00"), "2026-03-29T01:30:00Z"
        )
        self.assertEqual(
            normalize_timestamp("2026-03-29T02:30:00"), "2026-03-29T02:30:00Z"
        )
        with self.assertRaises(ValueError):
            normalize_timestamp("")
        with self.assertRaises(ValueError):
            normalize_timestamp("nicht ein datum")
        with self.assertRaises(TypeError):
            normalize_timestamp(123)  # type: ignore[arg-type]


if __name__ == "__main__":
    unittest.main()
