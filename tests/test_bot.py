"""Tests for the Step-2 bot helpers (no Telegram connection needed)."""

from __future__ import annotations

import io
import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path
from types import SimpleNamespace
from typing import Any
from unittest.mock import AsyncMock, MagicMock, patch

from PIL import Image
from telegram.constants import ChatAction

from ai_agent import AgentReply, format_reminder_fallback
from bot import (
    MAX_TIMELINE_PHOTOS,
    PENDING_PHOTOS_KEY,
    TEST_PLANT_NICKNAME,
    TEST_PLANT_SCIENCE_NAME,
    _delete_photo_files,
    _plants_for_chat,
    _snooze_due,
    _water_plant_fast,
    delete_my_data_command,
    ensure_test_plant,
    find_plant_from_caption,
    format_reminder,
    personas_command,
    photo_choice_callback,
    photo_message,
    photos_command,
    reminder_action_callback,
    send_due_reminders,
    text_message,
)
from db import (
    add_plant_photo,
    archive_plant,
    create_plant,
    create_reminder,
    delete_chat_data,
    get_active_reminders,
    get_due_reminders,
    get_plant,
    get_reminder,
    init_db,
    list_plant_photos,
    list_plants,
)
from personas import PERSONAS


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

    def test_find_plant_from_caption_matches_nickname_and_scientific_name(self) -> None:
        plants = [
            {"id": 1, "nickname": "Farn", "scientific_name": None},
            {"id": 2, "nickname": "Farn 2", "scientific_name": None},
            {"id": 3, "nickname": "Brian", "scientific_name": "Monstera deliciosa"},
        ]
        self.assertEqual(
            find_plant_from_caption(plants, "Mein Farn 2 bitte")["id"], 2
        )
        self.assertEqual(
            find_plant_from_caption(plants, "Der Farn braucht Wasser")["id"], 1
        )
        self.assertEqual(
            find_plant_from_caption(plants, "monstera deliciosa")["id"], 3
        )
        self.assertIsNone(find_plant_from_caption(plants, "unbekannt"))
        self.assertIsNone(find_plant_from_caption(plants, ""))
        self.assertIsNone(find_plant_from_caption(plants, "Farnheit"))
        duplicate = [
            {"id": 1, "nickname": "A", "scientific_name": "Ficus"},
            {"id": 2, "nickname": "B", "scientific_name": "Ficus"},
        ]
        self.assertIsNone(find_plant_from_caption(duplicate, "Der Ficus"))

    def test_format_reminder_is_first_person(self) -> None:
        text = format_reminder({"nickname": "Brian"}, {"note": "Gießen"})
        self.assertIn("Hallo, ich bin Brian!", text)
        self.assertIn("Wasser", text)
        custom = format_reminder({"nickname": "Brian"}, {"note": "Umtopfen"})
        self.assertIn("Umtopfen", custom)
        self.assertNotIn("Wasser", custom)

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
    def __init__(
        self,
        text: str | None = "Hallo",
        *,
        photo: list[Any] | None = None,
        caption: str | None = None,
        chat_id: int = 42,
    ) -> None:
        self.text = text
        self.caption = caption
        self.photo = list(photo or [])
        self.chat = SimpleNamespace(id=chat_id)
        self.replies: list[str] = []
        self.reply_markups: list[Any] = []
        self.replied_photos: list[tuple[bytes, str | None]] = []

    async def reply_text(self, text: str, reply_markup=None, **kwargs) -> None:
        self.replies.append(text)
        self.reply_markups.append(reply_markup)

    async def reply_photo(self, photo=None, caption=None, **kwargs) -> None:
        data = photo.read() if hasattr(photo, "read") else photo
        self.replied_photos.append((data, caption))


class FakeDownloadedFile:
    def __init__(self, data: bytes) -> None:
        self.data = data

    async def download_as_bytearray(self) -> bytearray:
        return bytearray(self.data)


class FakeBot:
    def __init__(self, file_bytes: bytes = b"") -> None:
        self.actions: list[tuple[int, str]] = []
        self.messages: list[tuple[int, str]] = []
        self.markups: list[Any] = []
        self.file_bytes = file_bytes
        self.file_ids: list[str] = []

    async def send_chat_action(self, *, chat_id, action) -> None:
        self.actions.append((chat_id, action))

    async def send_message(self, *, chat_id, text, reply_markup=None) -> None:
        self.messages.append((chat_id, text))
        self.markups.append(reply_markup)

    async def get_file(self, file_id: str) -> FakeDownloadedFile:
        self.file_ids.append(file_id)
        return FakeDownloadedFile(self.file_bytes)


class FakeCallbackQuery:
    def __init__(self, data: str, message: FakeMessage) -> None:
        self.data = data
        self.message = message
        self.answered = 0
        self.edits: list[str] = []

    async def answer(self) -> None:
        self.answered += 1

    async def edit_message_text(self, text: str, **kwargs) -> None:
        self.edits.append(text)


def make_jpeg_bytes(size: tuple[int, int] = (120, 80)) -> bytes:
    buffer = io.BytesIO()
    Image.new("RGB", size, (30, 160, 70)).save(buffer, format="JPEG")
    return buffer.getvalue()


def make_update(message: FakeMessage, chat_id: int = 42):
    return SimpleNamespace(
        effective_message=message,
        effective_chat=SimpleNamespace(id=chat_id),
    )


def make_context(agent, bot: FakeBot | None = None, *, bot_data=None):
    data = {} if bot_data is None else bot_data
    data["agent"] = agent
    return SimpleNamespace(
        application=SimpleNamespace(bot_data=data),
        bot=bot or FakeBot(),
    )


class BotHandlerTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.db_path = self.root / "test.db"
        init_db(self.db_path)
        self.photo_base = self.root / "project"
        self.photo_base.mkdir()
        self._patches = [
            patch("bot.DEFAULT_DB_PATH", self.db_path),
            patch("bot.BASE_DIR", self.photo_base),
        ]
        for patcher in self._patches:
            patcher.start()

    def tearDown(self) -> None:
        for patcher in reversed(self._patches):
            patcher.stop()
        self._tmp.cleanup()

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

    async def test_photo_message_without_plants_prompts_start(self) -> None:
        message = FakeMessage(None, photo=[SimpleNamespace(file_id="p")])
        await photo_message(make_update(message), make_context(None))
        self.assertEqual(len(message.replies), 1)
        self.assertIn("/start", message.replies[0])

    async def test_photo_message_single_plant_saves_compressed_photo_and_analyzes(
        self,
    ) -> None:
        plant_id = create_plant(42, "Brian", db_path=self.db_path)
        raw = make_jpeg_bytes((1600, 1200))
        bot = FakeBot(file_bytes=raw)
        agent = SimpleNamespace(
            handle_photo=AsyncMock(return_value=AgentReply("Analysiert!"))
        )
        context = make_context(agent, bot)
        message = FakeMessage(
            None,
            photo=[
                SimpleNamespace(file_id="small"),
                SimpleNamespace(file_id="big"),
            ],
            caption="  Check von oben  ",
        )

        await photo_message(make_update(message), context)

        self.assertEqual(bot.file_ids, ["big"])
        self.assertEqual(message.replies, ["Analysiert!"])
        self.assertEqual(message.reply_markups, [None])
        photos = list_plant_photos(plant_id, db_path=self.db_path)
        self.assertEqual(len(photos), 1)
        self.assertEqual(photos[0]["note"], "Check von oben")
        rel_path = photos[0]["photo_path"]
        saved = self.photo_base / rel_path
        self.assertTrue(saved.is_file())
        data = saved.read_bytes()
        self.assertTrue(data.startswith(b"\xff\xd8"))
        with Image.open(io.BytesIO(data)) as image:
            self.assertEqual(image.format, "JPEG")
            self.assertLessEqual(image.height, 1080)
        plant = get_plant(plant_id, db_path=self.db_path)
        assert plant is not None
        self.assertEqual(plant["latest_photo_path"], rel_path)

        call = agent.handle_photo.await_args
        self.assertEqual(call.args[0], 42)
        self.assertEqual(call.args[1]["id"], plant_id)
        self.assertTrue(call.args[2].startswith(b"\xff\xd8"))
        self.assertEqual(call.args[3], "Check von oben")
        self.assertEqual(call.kwargs["photo_path"], rel_path)

    async def test_photo_message_multiple_plants_uses_buttons_and_callback(
        self,
    ) -> None:
        brian_id = create_plant(42, "Brian", db_path=self.db_path)
        farn_id = create_plant(42, "Farn", db_path=self.db_path)
        bot = FakeBot(file_bytes=make_jpeg_bytes())
        agent = SimpleNamespace(
            handle_photo=AsyncMock(return_value=AgentReply("Farn-Foto okay"))
        )
        context = make_context(agent, bot)
        message = FakeMessage(
            None,
            photo=[SimpleNamespace(file_id="foto-1")],
            caption="ohne Namen",
        )

        await photo_message(make_update(message), context)

        self.assertEqual(message.replies, ["Für welche Pflanze ist das Foto?"])
        markup = message.reply_markups[0]
        buttons = [row[0] for row in markup.inline_keyboard]
        self.assertEqual([b.text for b in buttons], ["Brian", "Farn"])
        self.assertEqual(
            [b.callback_data for b in buttons],
            [f"photo:{brian_id}", f"photo:{farn_id}"],
        )
        self.assertEqual(
            list_plant_photos(brian_id, db_path=self.db_path), []
        )
        self.assertEqual(
            list_plant_photos(farn_id, db_path=self.db_path), []
        )
        agent.handle_photo.assert_not_awaited()
        pending = context.application.bot_data[PENDING_PHOTOS_KEY]
        self.assertEqual(pending[42]["file_id"], "foto-1")

        callback_message = FakeMessage(None, chat_id=42)
        query = FakeCallbackQuery(f"photo:{farn_id}", callback_message)
        await photo_choice_callback(
            SimpleNamespace(
                callback_query=query,
                effective_chat=SimpleNamespace(id=42),
            ),
            context,
        )

        self.assertEqual(query.answered, 1)
        self.assertEqual(
            query.edits, ["📷 Foto wird Farn zugeordnet und analysiert …"]
        )
        self.assertEqual(callback_message.replies, ["Farn-Foto okay"])
        photos = list_plant_photos(farn_id, db_path=self.db_path)
        self.assertEqual(len(photos), 1)
        self.assertEqual(photos[0]["note"], "ohne Namen")
        self.assertEqual(
            list_plant_photos(brian_id, db_path=self.db_path), []
        )
        self.assertNotIn(42, context.application.bot_data[PENDING_PHOTOS_KEY])
        self.assertEqual(agent.handle_photo.await_args.args[1]["id"], farn_id)

        stale = FakeCallbackQuery(f"photo:{farn_id}", callback_message)
        await photo_choice_callback(
            SimpleNamespace(
                callback_query=stale,
                effective_chat=SimpleNamespace(id=42),
            ),
            context,
        )
        self.assertIn("nicht mehr verfügbar", callback_message.replies[-1])
        self.assertEqual(
            len(list_plant_photos(farn_id, db_path=self.db_path)), 1
        )

    async def test_photo_message_caption_selects_named_plant(self) -> None:
        farn_id = create_plant(42, "Farn", db_path=self.db_path)
        farn2_id = create_plant(42, "Farn 2", db_path=self.db_path)
        bot = FakeBot(file_bytes=make_jpeg_bytes())
        agent = SimpleNamespace(
            handle_photo=AsyncMock(return_value=AgentReply("Farn 2!"))
        )
        context = make_context(agent, bot)
        message = FakeMessage(
            None,
            photo=[SimpleNamespace(file_id="p")],
            caption="Das ist Farn 2 heute",
        )

        await photo_message(make_update(message), context)

        self.assertEqual(message.reply_markups, [None])
        self.assertEqual(message.replies, ["Farn 2!"])
        self.assertEqual(
            list_plant_photos(farn_id, db_path=self.db_path), []
        )
        photos = list_plant_photos(farn2_id, db_path=self.db_path)
        self.assertEqual(len(photos), 1)
        self.assertEqual(photos[0]["note"], "Das ist Farn 2 heute")
        self.assertEqual(agent.handle_photo.await_args.args[1]["nickname"], "Farn 2")

    async def test_photo_analysis_failure_keeps_saved_photo(self) -> None:
        plant_id = create_plant(42, "Brian", db_path=self.db_path)
        agent = SimpleNamespace(
            handle_photo=AsyncMock(side_effect=RuntimeError("Gemini down"))
        )
        context = make_context(agent, FakeBot(file_bytes=make_jpeg_bytes()))
        message = FakeMessage(
            None, photo=[SimpleNamespace(file_id="p")]
        )
        with self.assertLogs("plantbuddy.bot", level="ERROR"):
            await photo_message(make_update(message), context)
        self.assertEqual(len(message.replies), 1)
        self.assertIn("gespeichert", message.replies[0])
        self.assertIn("Analyse", message.replies[0])
        self.assertEqual(
            len(list_plant_photos(plant_id, db_path=self.db_path)), 1
        )

    async def test_photo_message_rejects_invalid_image(self) -> None:
        create_plant(42, "Brian", db_path=self.db_path)
        context = make_context(
            SimpleNamespace(handle_photo=AsyncMock()),
            FakeBot(file_bytes=b"kein bild"),
        )
        message = FakeMessage(
            None, photo=[SimpleNamespace(file_id="p")]
        )
        await photo_message(make_update(message), context)
        self.assertEqual(len(message.replies), 1)
        self.assertIn("gültiges Bild", message.replies[0])
        context.application.bot_data["agent"].handle_photo.assert_not_awaited()

    async def test_photos_command_sends_timeline_chronologically(self) -> None:
        plant_id = create_plant(42, "Brian", db_path=self.db_path)
        folder = self.photo_base / "photos" / "42" / str(plant_id)
        folder.mkdir(parents=True)
        first = folder / "first.jpg"
        second = folder / "second.jpg"
        first.write_bytes(b"first")
        second.write_bytes(b"second")
        add_plant_photo(
            plant_id,
            first.relative_to(self.photo_base).as_posix(),
            note="erster Check",
            db_path=self.db_path,
        )
        add_plant_photo(
            plant_id,
            second.relative_to(self.photo_base).as_posix(),
            db_path=self.db_path,
        )
        context = make_context(SimpleNamespace(timezone_name="Europe/Berlin"))
        context.args = ["Brian"]
        message = FakeMessage(None)

        await photos_command(make_update(message), context)

        self.assertEqual(
            [data for data, _ in message.replied_photos], [b"first", b"second"]
        )
        first_caption = message.replied_photos[0][1] or ""
        second_caption = message.replied_photos[1][1] or ""
        self.assertIn("Brian – ", first_caption)
        self.assertIn("erster Check", first_caption)
        self.assertNotIn("erster Check", second_caption)
        self.assertEqual(message.replies, [])

    async def test_photos_command_limits_to_last_thirty(self) -> None:
        plant_id = create_plant(42, "Brian", db_path=self.db_path)
        folder = self.photo_base / "photos" / "42" / str(plant_id)
        folder.mkdir(parents=True)
        total = MAX_TIMELINE_PHOTOS + 2
        for index in range(total):
            path = folder / f"{index:03d}.jpg"
            path.write_bytes(f"p{index}".encode())
            add_plant_photo(
                plant_id,
                path.relative_to(self.photo_base).as_posix(),
                db_path=self.db_path,
            )
        context = make_context(SimpleNamespace(timezone_name="Europe/Berlin"))
        context.args = ["Brian"]
        message = FakeMessage(None)

        await photos_command(make_update(message), context)

        self.assertEqual(len(message.replied_photos), MAX_TIMELINE_PHOTOS)
        self.assertEqual(message.replied_photos[0][0], b"p2")
        self.assertEqual(
            message.replied_photos[-1][0], f"p{total - 1}".encode()
        )
        self.assertEqual(len(message.replies), 1)
        self.assertIn(
            f"letzten {MAX_TIMELINE_PHOTOS} von {total}", message.replies[0]
        )

    async def test_photos_command_name_handling_and_empty_timeline(self) -> None:
        create_plant(42, "Brian", db_path=self.db_path)
        create_plant(42, "Farn", db_path=self.db_path)
        context = make_context(SimpleNamespace(timezone_name="Europe/Berlin"))

        context.args = []
        message = FakeMessage(None)
        await photos_command(make_update(message), context)
        self.assertIn("Für welche Pflanze?", message.replies[0])

        context.args = ["Nichtda"]
        message = FakeMessage(None)
        await photos_command(make_update(message), context)
        self.assertIn("Keine lebende Pflanze", message.replies[0])

        context.args = ["Brian"]
        message = FakeMessage(None)
        await photos_command(make_update(message), context)
        self.assertIn("noch keine Fotos gespeichert", message.replies[0])
        self.assertEqual(message.replied_photos, [])

    async def test_personas_command_lists_all_presets(self) -> None:
        message = FakeMessage()
        await personas_command(make_update(message), make_context(None))
        self.assertEqual(len(message.replies), 1)
        text = message.replies[0]
        for persona in PERSONAS:
            self.assertIn(persona.key, text)
            self.assertIn(persona.label, text)
        self.assertIn("zufällige Persönlichkeit", text)

    async def test_delete_my_data_clears_agent_history_and_pending_photos(
        self,
    ) -> None:
        agent = SimpleNamespace(clear_history=MagicMock())
        message = FakeMessage()
        bot_data = {
            PENDING_PHOTOS_KEY: {
                42: {"file_id": "x", "caption": ""},
                99: {"file_id": "y", "caption": ""},
            }
        }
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
                make_update(message),
                make_context(agent, bot_data=bot_data),
            )
        agent.clear_history.assert_called_once_with(42)
        self.assertNotIn(42, bot_data[PENDING_PHOTOS_KEY])
        self.assertIn(99, bot_data[PENDING_PHOTOS_KEY])
        self.assertIn("gelöscht", message.replies[0])

    async def test_send_due_reminders_uses_fallback_buttons_without_llm(self) -> None:
        reminder = {"id": 5, "plant_id": 9}
        plant = {"id": 9, "chat_id": 42, "nickname": "Brian"}
        agent = SimpleNamespace(
            generate_reminder=AsyncMock(),
            record_reminder=MagicMock(),
        )
        bot = FakeBot()
        context = make_context(agent, bot)
        fallback = format_reminder_fallback(plant, reminder)
        with (
            patch("bot.get_due_reminders", return_value=[reminder]),
            patch("bot.get_plant", return_value=plant),
            patch("bot.set_reminder_status") as set_status,
        ):
            await send_due_reminders(context)
        self.assertEqual(bot.messages, [(42, fallback)])
        set_status.assert_called_once_with(5, "done")
        agent.generate_reminder.assert_not_awaited()
        agent.record_reminder.assert_called_once_with(42, fallback)
        markup = bot.markups[0]
        buttons = [button for row in markup.inline_keyboard for button in row]
        self.assertEqual(
            [button.text for button in buttons],
            ["Gegossen", "18:00", "+1 Std", "Später"],
        )
        self.assertEqual(
            [button.callback_data for button in buttons],
            [
                "rem:water:5",
                "rem:snooze:5:18:00",
                "rem:snooze:5:1h",
                "rem:snooze:5:later",
            ],
        )

    async def test_send_due_reminders_skips_app_only_plants(self) -> None:
        reminder = {"id": 7, "plant_id": 1, "note": "Gießen"}
        plant = {"id": 1, "chat_id": -1001, "nickname": "Luna"}
        context = SimpleNamespace(
            bot=SimpleNamespace(send_message=AsyncMock()),
            application=SimpleNamespace(bot_data={}),
        )
        with (
            patch("bot.get_due_reminders", return_value=[reminder]),
            patch("bot.get_plant", return_value=plant),
            patch("bot.set_reminder_status") as set_status,
        ):
            await send_due_reminders(context)
        context.bot.send_message.assert_not_awaited()
        set_status.assert_called_once_with(7, "done")

    async def test_send_due_reminders_works_without_agent(self) -> None:
        reminder = {"id": 5, "plant_id": 9}
        plant = {"id": 9, "chat_id": 42, "nickname": "Brian"}
        bot = FakeBot()
        context = make_context(None, bot)
        fallback = format_reminder_fallback(plant, reminder)
        with (
            patch("bot.get_due_reminders", return_value=[reminder]),
            patch("bot.get_plant", return_value=plant),
            patch("bot.set_reminder_status") as set_status,
        ):
            await send_due_reminders(context)
        self.assertEqual(bot.messages, [(42, fallback)])
        set_status.assert_called_once_with(5, "done")

    def test_snooze_due_is_deterministic(self) -> None:
        from zoneinfo import ZoneInfo

        tz = ZoneInfo("Europe/Berlin")
        before = datetime(2026, 7, 15, 15, 0, tzinfo=timezone.utc)  # 17:00 local
        self.assertEqual(
            _snooze_due("18:00", now=before, tz=tz),
            datetime(2026, 7, 15, 16, 0, tzinfo=timezone.utc),
        )
        after = datetime(2026, 7, 15, 16, 30, tzinfo=timezone.utc)  # 18:30 local
        self.assertEqual(
            _snooze_due("18:00", now=after, tz=tz),
            datetime(2026, 7, 16, 16, 0, tzinfo=timezone.utc),
        )
        self.assertEqual(
            _snooze_due("1h", now=before, tz=tz),
            datetime(2026, 7, 15, 16, 0, tzinfo=timezone.utc),
        )
        self.assertEqual(
            _snooze_due("later", now=before, tz=tz),
            datetime(2026, 7, 16, 7, 0, tzinfo=timezone.utc),
        )

    async def test_water_fast_path_and_button_callback_stay_in_db(self) -> None:
        plant_id = create_plant(
            42, "Brian", water_interval_days=7, db_path=self.db_path
        )
        old_reminder = create_reminder(
            plant_id,
            datetime.now(timezone.utc) - timedelta(minutes=1),
            db_path=self.db_path,
        )
        updated, next_due = _water_plant_fast(
            plant_id, now=datetime(2026, 7, 15, 10, 0, tzinfo=timezone.utc)
        )
        self.assertIsNotNone(updated)
        self.assertIsNotNone(next_due)
        planted = get_plant(plant_id, db_path=self.db_path)
        assert planted is not None
        self.assertEqual(planted["last_watered_at"], "2026-07-15T10:00:00Z")
        active = get_active_reminders(plant_id, db_path=self.db_path)
        self.assertEqual(len(active), 1)
        self.assertEqual(active[0]["status"], "pending")
        self.assertEqual(active[0]["due_at"], "2026-07-22T07:00:00Z")

        # A fresh reminder for the callback test.
        reminder_id = create_reminder(
            plant_id,
            datetime.now(timezone.utc) - timedelta(minutes=1),
            db_path=self.db_path,
        )
        message = FakeMessage(None, chat_id=42)
        query = FakeCallbackQuery(f"rem:water:{reminder_id}", message)
        agent = SimpleNamespace(
            handle_text=AsyncMock(side_effect=AssertionError("LLM called")),
            handle_photo=AsyncMock(side_effect=AssertionError("LLM called")),
        )
        await reminder_action_callback(
            SimpleNamespace(
                callback_query=query,
                effective_chat=SimpleNamespace(id=42),
            ),
            make_context(agent),
        )
        self.assertEqual(query.answered, 1)
        self.assertIn("als gegossen markiert", query.edits[-1])
        active_after = get_active_reminders(plant_id, db_path=self.db_path)
        self.assertEqual(len(active_after), 1)
        self.assertNotEqual(active_after[0]["id"], reminder_id)
        self.assertEqual(
            get_reminder(old_reminder, db_path=self.db_path)["status"], "done"
        )

    async def test_snooze_button_callback_reschedules_without_llm(self) -> None:
        plant_id = create_plant(
            42, "Brian", water_interval_days=7, db_path=self.db_path
        )
        reminder_id = create_reminder(
            plant_id,
            datetime.now(timezone.utc) - timedelta(minutes=1),
            db_path=self.db_path,
        )
        message = FakeMessage(None, chat_id=42)
        query = FakeCallbackQuery(f"rem:snooze:{reminder_id}:1h", message)
        await reminder_action_callback(
            SimpleNamespace(
                callback_query=query,
                effective_chat=SimpleNamespace(id=42),
            ),
            make_context(SimpleNamespace()),
        )
        self.assertEqual(query.answered, 1)
        self.assertIn("verschoben", query.edits[-1])
        active = get_active_reminders(plant_id, db_path=self.db_path)
        self.assertEqual(len(active), 1)
        self.assertEqual(active[0]["status"], "snoozed")
        due = datetime.fromisoformat(active[0]["due_at"].replace("Z", "+00:00"))
        self.assertGreater(due, datetime.now(timezone.utc))

    async def test_owner_reminder_for_app_plant_is_delivered_and_watered(self) -> None:
        luna = create_plant(-1001, "Luna", water_interval_days=7, db_path=self.db_path)
        rem = create_reminder(
            luna,
            datetime.now(timezone.utc) - timedelta(minutes=1),
            chat_id=42,
            db_path=self.db_path,
        )
        bot = FakeBot()
        with (
            patch(
                "bot.get_due_reminders",
                return_value=[get_reminder(rem, db_path=self.db_path)],
            ),
            patch("bot.get_plant", side_effect=lambda i, **_: get_plant(i, db_path=self.db_path)),
            patch("bot.set_reminder_status"),
        ):
            await send_due_reminders(make_context(None, bot))
        self.assertEqual([m[0] for m in bot.messages], [42])

        for chat_id, watered in ((99, False), (42, True)):
            query = FakeCallbackQuery(
                f"rem:water:{rem}", FakeMessage(None, chat_id=chat_id)
            )
            await reminder_action_callback(
                SimpleNamespace(
                    callback_query=query, effective_chat=SimpleNamespace(id=chat_id)
                ),
                make_context(SimpleNamespace()),
            )
            self.assertEqual("als gegossen" in query.edits[-1], watered)
        active = get_active_reminders(luna, db_path=self.db_path)
        self.assertEqual([r["chat_id"] for r in active], [42])

        delete_chat_data(42, db_path=self.db_path)
        self.assertEqual(get_active_reminders(luna, db_path=self.db_path), [])
        self.assertIsNotNone(get_plant(luna, db_path=self.db_path))

    async def test_only_owner_chat_gets_app_plants_for_photos(self) -> None:
        create_plant(42, "Brian", db_path=self.db_path)
        create_plant(-1001, "Brian", db_path=self.db_path)
        luna = create_plant(-1001, "Luna", db_path=self.db_path)
        with patch.dict("os.environ", {"TELEGRAM_OWNER_CHAT_ID": "42, x"}):
            self.assertEqual(
                [p["nickname"] for p in _plants_for_chat(42)], ["Brian", "Luna"]
            )
            self.assertEqual(_plants_for_chat(43), [])
            for chat_id, allowed in ((43, False), (42, True)):
                context = make_context(
                    None,
                    bot_data={PENDING_PHOTOS_KEY: {chat_id: {"file_id": "p"}}},
                )
                message = FakeMessage(None, chat_id=chat_id)
                query = FakeCallbackQuery(f"photo:{luna}", message)
                with patch("bot._process_plant_photo", AsyncMock()) as process:
                    await photo_choice_callback(
                        SimpleNamespace(
                            callback_query=query,
                            effective_chat=SimpleNamespace(id=chat_id),
                        ),
                        context,
                    )
                self.assertEqual(process.await_count, int(allowed))
        with patch.dict("os.environ", {"TELEGRAM_OWNER_CHAT_ID": ""}):
            self.assertEqual(len(_plants_for_chat(42)), 1)

    async def test_photo_preflight_refusal_does_not_save_photo(self) -> None:
        plant_id = create_plant(42, "Brian", db_path=self.db_path)
        validate = AsyncMock(return_value=AgentReply("Kein Pflanzenfoto"))
        agent = SimpleNamespace(
            validate_plant_photo=validate,
            handle_photo=AsyncMock(),
        )
        bot = FakeBot(file_bytes=make_jpeg_bytes())
        context = make_context(agent, bot)
        message = FakeMessage(None, photo=[SimpleNamespace(file_id="p")])
        await photo_message(make_update(message), context)
        self.assertEqual(message.replies, ["Kein Pflanzenfoto"])
        agent.handle_photo.assert_not_awaited()
        self.assertEqual(
            list_plant_photos(plant_id, db_path=self.db_path), []
        )


if __name__ == "__main__":
    unittest.main()
