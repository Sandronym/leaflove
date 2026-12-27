"""Tests for the Step-2 bot helpers (no Telegram connection needed)."""

from __future__ import annotations

import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock, patch

from telegram.constants import ChatAction

from ai_agent import AgentReply, format_reminder_fallback
from bot import (
    TEST_PLANT_NICKNAME,
    TEST_PLANT_SCIENCE_NAME,
    _delete_photo_files,
    delete_my_data_command,
    ensure_test_plant,
    format_reminder,
    photo_message,
    send_due_reminders,
    text_message,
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


class FakeMessage:
    def __init__(self, text: str | None = "Hallo") -> None:
        self.text = text
        self.replies: list[str] = []

    async def reply_text(self, text: str) -> None:
        self.replies.append(text)


class FakeBot:
    def __init__(self) -> None:
        self.actions: list[tuple[int, str]] = []
        self.messages: list[tuple[int, str]] = []

    async def send_chat_action(self, *, chat_id, action) -> None:
        self.actions.append((chat_id, action))

    async def send_message(self, *, chat_id, text) -> None:
        self.messages.append((chat_id, text))


def make_update(message: FakeMessage, chat_id: int = 42):
    return SimpleNamespace(
        effective_message=message,
        effective_chat=SimpleNamespace(id=chat_id),
    )


def make_context(agent, bot: FakeBot | None = None):
    return SimpleNamespace(
        application=SimpleNamespace(bot_data={"agent": agent}),
        bot=bot or FakeBot(),
    )


class BotHandlerTests(unittest.IsolatedAsyncioTestCase):
    async def test_text_message_replies_via_agent_with_typing_action(self) -> None:
        agent = SimpleNamespace(
            handle_text=AsyncMock(return_value=AgentReply("Hallo zurück!"))
        )
        bot = FakeBot()
        message = FakeMessage("Wie geht es Brian?")
        context = make_context(agent, bot)

        await text_message(make_update(message), context)

        self.assertEqual(message.replies, ["Hallo zurück!"])
        self.assertEqual(bot.actions, [(42, ChatAction.TYPING)])
        agent.handle_text.assert_awaited_once_with(42, "Wie geht es Brian?")

    async def test_text_message_handles_agent_errors(self) -> None:
        agent = SimpleNamespace(
            handle_text=AsyncMock(side_effect=RuntimeError("Gemini down"))
        )
        message = FakeMessage("Hallo")
        with self.assertLogs("plantbuddy.bot", level="ERROR"):
            await text_message(make_update(message), make_context(agent))
        self.assertEqual(len(message.replies), 1)
        self.assertIn("KI-Anbindung", message.replies[0])

    async def test_photo_message_points_to_step_four(self) -> None:
        message = FakeMessage(None)
        await photo_message(make_update(message), make_context(None))
        self.assertEqual(len(message.replies), 1)
        self.assertIn("Schritt 4", message.replies[0])

    async def test_delete_my_data_clears_agent_history(self) -> None:
        agent = SimpleNamespace(clear_history=MagicMock())
        message = FakeMessage()
        result = {
            "plants": 1,
            "reminders": 1,
            "health_logs": 0,
            "photo_paths": [],
        }
        with (
            patch("bot.delete_chat_data", return_value=result),
            patch("bot._delete_photo_files", return_value=0),
        ):
            await delete_my_data_command(
                make_update(message), make_context(agent)
            )
        agent.clear_history.assert_called_once_with(42)
        self.assertIn("gelöscht", message.replies[0])

    async def test_send_due_reminders_uses_agent_and_records_reminder(self) -> None:
        reminder = {"id": 5, "plant_id": 9}
        plant = {"id": 9, "chat_id": 42, "nickname": "Brian"}
        agent = SimpleNamespace(
            generate_reminder=AsyncMock(return_value="Ich bin durstig!"),
            record_reminder=MagicMock(),
        )
        bot = FakeBot()
        context = make_context(agent, bot)
        with (
            patch("bot.get_due_reminders", return_value=[reminder]),
            patch("bot.get_plant", return_value=plant),
            patch("bot.set_reminder_status") as set_status,
        ):
            await send_due_reminders(context)
        self.assertEqual(bot.messages, [(42, "Ich bin durstig!")])
        set_status.assert_called_once_with(5, "done")
        agent.generate_reminder.assert_awaited_once_with(plant, reminder)
        agent.record_reminder.assert_called_once_with(42, "Ich bin durstig!")

    async def test_send_due_reminders_falls_back_when_agent_fails(self) -> None:
        reminder = {"id": 5, "plant_id": 9}
        plant = {"id": 9, "chat_id": 42, "nickname": "Brian"}
        agent = SimpleNamespace(
            generate_reminder=AsyncMock(side_effect=RuntimeError("Gemini down")),
            record_reminder=MagicMock(),
        )
        bot = FakeBot()
        context = make_context(agent, bot)
        fallback = format_reminder_fallback(plant, reminder)
        with (
            patch("bot.get_due_reminders", return_value=[reminder]),
            patch("bot.get_plant", return_value=plant),
            patch("bot.set_reminder_status") as set_status,
            self.assertLogs("plantbuddy.bot", level="ERROR"),
        ):
            await send_due_reminders(context)
        self.assertEqual(bot.messages, [(42, fallback)])
        set_status.assert_called_once_with(5, "done")
        agent.record_reminder.assert_called_once_with(42, fallback)


if __name__ == "__main__":
    unittest.main()
