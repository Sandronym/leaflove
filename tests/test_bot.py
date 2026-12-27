"""Tests for the Step-2 bot helpers (no Telegram connection needed)."""

from __future__ import annotations

import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path

from bot import (
    TEST_PLANT_NICKNAME,
    TEST_PLANT_SCIENCE_NAME,
    _delete_photo_files,
    ensure_test_plant,
    format_reminder,
)
from db import (
    archive_plant,
    delete_chat_data,
    get_active_reminders,
    get_due_reminders,
    get_plant,
    init_db,
    list_plants,
)


class BotHelperTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.db_path = self.root / "test.db"
        init_db(self.db_path)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def test_ensure_test_plant_creates_brian_and_due_reminder_once(self) -> None:
        now = datetime(2026, 1, 1, 12, 0, 0, tzinfo=timezone.utc)
        plant, due_at = ensure_test_plant(7, now=now, db_path=self.db_path)

        self.assertIsNotNone(plant)
        assert plant is not None
        self.assertEqual(due_at, now + timedelta(seconds=60))
        self.assertEqual(plant["chat_id"], 7)
        self.assertEqual(plant["nickname"], TEST_PLANT_NICKNAME)
        self.assertEqual(plant["scientific_name"], TEST_PLANT_SCIENCE_NAME)
        self.assertEqual(plant["origin_type"], "Testpflanze")
        self.assertEqual(plant["water_interval_days"], 7)
        self.assertIsNone(plant["room"])
        self.assertEqual(plant["is_alive"], 1)
        self.assertTrue(plant["persona_prompt"])

        active = get_active_reminders(plant["id"], db_path=self.db_path)
        self.assertEqual(len(active), 1)
        self.assertEqual(active[0]["status"], "pending")
        self.assertEqual(active[0]["due_at"], "2026-01-01T12:01:00Z")
        self.assertEqual(
            get_due_reminders(
                now + timedelta(seconds=59), db_path=self.db_path
            ),
            [],
        )
        due = get_due_reminders(now + timedelta(seconds=60), db_path=self.db_path)
        self.assertEqual([r["id"] for r in due], [active[0]["id"]])

        # Calling /start again must not create another Brian or reminder.
        second_plant, second_due = ensure_test_plant(
            7, now=now + timedelta(minutes=5), db_path=self.db_path
        )
        self.assertIsNone(second_plant)
        self.assertIsNone(second_due)
        self.assertEqual(len(list_plants(7, db_path=self.db_path)), 1)
        self.assertEqual(
            len(get_active_reminders(plant["id"], db_path=self.db_path)), 1
        )

        # Another chat gets its own Brian.
        other_plant, other_due = ensure_test_plant(
            8, now=now, db_path=self.db_path
        )
        self.assertIsNotNone(other_plant)
        assert other_plant is not None
        self.assertEqual(other_plant["chat_id"], 8)
        self.assertEqual(other_due, now + timedelta(seconds=60))

    def test_ensure_test_plant_reseeds_after_delete_or_archive(self) -> None:
        now = datetime(2026, 1, 1, 12, 0, 0, tzinfo=timezone.utc)
        first, _ = ensure_test_plant(7, now=now, db_path=self.db_path)
        assert first is not None

        self.assertEqual(
            delete_chat_data(7, db_path=self.db_path)["plants"], 1
        )
        second, _ = ensure_test_plant(7, now=now, db_path=self.db_path)
        assert second is not None
        self.assertNotEqual(first["id"], second["id"])

        self.assertTrue(archive_plant(second["id"], db_path=self.db_path))
        third, _ = ensure_test_plant(7, now=now, db_path=self.db_path)
        assert third is not None
        self.assertEqual(len(list_plants(7, db_path=self.db_path)), 1)
        self.assertEqual(
            get_plant(second["id"], db_path=self.db_path)["is_alive"], 0
        )

    def test_format_reminder_is_first_person(self) -> None:
        text = format_reminder({"nickname": "Brian"}, {"note": "egal"})
        self.assertIn("Hallo, ich bin Brian!", text)
        self.assertIn("Wasser", text)

    def test_delete_photo_files_stays_inside_base_directory(self) -> None:
        base = self.root / "project"
        photos = base / "photos"
        photos.mkdir(parents=True)
        inside = photos / "inside.jpg"
        inside.write_bytes(b"x")
        outside = self.root / "outside.jpg"
        outside.write_bytes(b"x")

        removed = _delete_photo_files(
            [
                "photos/inside.jpg",
                "photos/missing.jpg",
                "../outside.jpg",
                str(outside),
            ],
            base_dir=base,
        )

        self.assertEqual(removed, 1)
        self.assertFalse(inside.exists())
        self.assertTrue(outside.exists())


if __name__ == "__main__":
    unittest.main()
