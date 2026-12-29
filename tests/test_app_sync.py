"""Tests for keeping the app fleet and plants.db in step."""

from __future__ import annotations

import tempfile
import unittest
from datetime import datetime, timezone
from pathlib import Path
from zoneinfo import ZoneInfo

from app_sync import sync_fleet
from db import (
    create_plant,
    create_reminder,
    get_active_reminders,
    get_plant,
    init_db,
    list_all_plants,
    mark_watered,
)

OWNER = 42
TZ = ZoneInfo("Europe/Berlin")
NOW = datetime(2026, 12, 29, 10, 0, tzinfo=timezone.utc)


class FleetSyncTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.db_path = Path(self._tmp.name) / "plants.db"
        init_db(self.db_path)

    def sync(self, plants, deleted=None):
        return sync_fleet(
            plants, deleted, owner_ids={OWNER}, tz=TZ, now=NOW, db_path=self.db_path
        )

    def plant(self, plant_id):
        return get_plant(plant_id, db_path=self.db_path)

    def test_app_plants_are_stored_once_and_missing_ones_returned(self) -> None:
        create_plant(OWNER, "Pia", db_path=self.db_path, water_interval_days=7)
        create_plant(777, "Fremd", db_path=self.db_path)
        brian = create_plant(OWNER, "Brian", db_path=self.db_path)
        items = [
            {"nickname": "brian", "room": "Bad", "next_watering_on": "2027-01-02"},
            {"nickname": "Neu"},
            "kaputt",
        ]
        for _ in range(2):
            result = self.sync(items)
            self.assertEqual([p["nickname"] for p in result["new_plants"]], ["Pia"])
            self.assertEqual(result["watered"], [])
        self.assertEqual(self.plant(brian)["room"], "Bad")
        self.assertEqual(self.plant(brian)["next_watering_on"], "2027-01-02")
        names = [p["nickname"] for p in list_all_plants(db_path=self.db_path)]
        self.assertEqual(sorted(names), ["Brian", "Fremd", "Neu", "Pia"])

    def test_later_watering_wins_in_both_directions(self) -> None:
        brian = create_plant(OWNER, "Brian", db_path=self.db_path, water_interval_days=7)
        watering = create_reminder(
            brian, NOW, note="Gießen", chat_id=OWNER, db_path=self.db_path
        )
        create_reminder(
            brian, "2027-03-01T11:00:00Z", note="Ableger", db_path=self.db_path
        )
        item = {
            "nickname": "Brian",
            "last_watered_on": "2026-12-28",
            "next_watering_on": "2027-01-04",
        }
        self.assertEqual(self.sync([item])["watered"], [])
        self.assertEqual(self.plant(brian)["last_watered_at"], "2026-12-28T11:00:00Z")
        reminders = get_active_reminders(brian, db_path=self.db_path)
        self.assertEqual(
            [(r["note"], r["due_at"]) for r in reminders],
            [("Gießen", "2027-01-04T08:00:00Z"), ("Ableger", "2027-03-01T11:00:00Z")],
        )
        self.assertEqual(reminders[0]["chat_id"], OWNER)
        self.assertNotEqual(reminders[0]["id"], watering)

        # 23:30 UTC is already the 29th in Berlin.
        mark_watered(brian, "2026-12-28T23:30:00Z", db_path=self.db_path)
        result = self.sync([item])
        self.assertEqual(
            result["watered"], [{"nickname": "Brian", "last_watered_on": "2026-12-29"}]
        )
        self.assertEqual(self.plant(brian)["last_watered_at"], "2026-12-28T23:30:00Z")
        self.assertIsNone(self.plant(brian)["next_watering_on"])

        # Same day on both sides, or a date in the future, changes nothing.
        item["last_watered_on"] = "2026-12-29"
        self.assertEqual(self.sync([item])["watered"], [])
        item["last_watered_on"] = "2030-01-01"
        self.sync([item])
        self.assertEqual(self.plant(brian)["last_watered_at"], "2026-12-28T23:30:00Z")

    def test_only_explicitly_deleted_plants_are_archived(self) -> None:
        pia = create_plant(OWNER, "Pia", db_path=self.db_path)
        copies = [
            create_plant(chat, "Luna", db_path=self.db_path)
            for chat in (OWNER, -1001, -1004)
        ]
        stranger = create_plant(777, "Luna", db_path=self.db_path)
        # A fresh install knows nothing and must not delete anything.
        result = self.sync([])
        self.assertEqual([p["nickname"] for p in result["new_plants"]], ["Luna", "Pia"])
        result = self.sync([{"nickname": "Pia"}], ["Luna", "Pia"])
        self.assertEqual(result["new_plants"], [])
        self.assertTrue(self.plant(pia)["is_alive"])
        self.assertTrue(self.plant(stranger)["is_alive"])
        self.assertEqual([self.plant(i)["is_alive"] for i in copies], [0, 0, 0])


if __name__ == "__main__":
    unittest.main()
