"""PlantBuddy Telegram bot (Step 4: Gemini, photos, personas, reminders)."""

from __future__ import annotations

import asyncio
from time import sleep
import logging
import os
import re
from datetime import datetime, time, timedelta, timezone
from pathlib import Path
from typing import Any, Sequence
from zoneinfo import ZoneInfo

from dotenv import load_dotenv
from products import format_product_links, scrape_is_due
from scraper import scrape_all
from telegram import (
    BotCommand,
    InlineKeyboardButton,
    InlineKeyboardMarkup,
    Update,
)
from telegram.constants import ChatAction
from telegram.error import Forbidden, TelegramError
from telegram.ext import (
    Application,
    CallbackQueryHandler,
    CommandHandler,
    ContextTypes,
    MessageHandler,
    filters,
)

from ai_agent import (
    DEFAULT_MODEL,
    PlantBuddyAgent,
    effective_watering_interval_days,
    format_reminder_fallback,
)
from api_server import (
    DEFAULT_API_HOST,
    DEFAULT_API_PORT,
    start_server_thread,
)
from db import (
    DEFAULT_DB_PATH,
    add_plant_photo,
    close_active_reminders,
    create_plant,
    create_reminder,
    delete_chat_data,
    get_due_reminders,
    get_plant,
    get_reminder,
    init_db,
    list_plant_photos,
    list_plants,
    mark_watered,
    reschedule_next_reminder,
    set_reminder_status,
)
from personas import PERSONAS
from plant_access import (
    find_visible_plants,
    is_app_chat_id,
    owner_chat_ids,
    visible_plants,
)
from photo_store import (
    PhotoProcessingError,
    compress_photo,
    resolve_photo_path,
    save_photo_file,
)

logger = logging.getLogger("plantbuddy.bot")

BASE_DIR = Path(__file__).resolve().parent
TEST_PLANT_NICKNAME = "Brian"
TEST_PLANT_SCIENCE_NAME = "Monstera deliciosa"
TEST_REMINDER_DELAY_SECONDS = 60
REMINDER_CHECK_INTERVAL_SECONDS = 10
# Scrapes run at most once per 24 h; this is how often we check if one is due.
PRODUCT_CHECK_INTERVAL_SECONDS = 60 * 60
PENDING_PHOTOS_KEY = "pending_photos"
MAX_TIMELINE_PHOTOS = 30

TEST_PLANT_PERSONA = (
    "Du bist Brian, eine leicht dramatische, aber liebevolle Monstera deliciosa. "
    "Sprich in der Ich-Perspektive, warm und mit einem Augenzwinkern. "
    "Erinnere an Wasser, Licht und gelegentliches Düngen, ohne zu nerven."
)


def _is_owner(chat_id: int) -> bool:
    return chat_id in owner_chat_ids()


def _plants_for_chat(chat_id: int) -> list[dict[str, Any]]:
    return visible_plants(
        chat_id,
        see_all=_is_owner(chat_id),
        owner_ids=owner_chat_ids(),
        db_path=DEFAULT_DB_PATH,
    )


def ensure_test_plant(
    chat_id: int,
    *,
    now: datetime | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> tuple[dict[str, Any] | None, datetime | None]:
    """Create Brian plus a reminder due soon if the chat has no living plants.

    Returns ``(plant, due_at)`` when the test plant was created, otherwise
    ``(None, None)``. Existing chats are never seeded twice.
    """
    if list_plants(chat_id, db_path=db_path):
        return None, None

    if now is None:
        now_utc = datetime.now(timezone.utc)
    elif now.tzinfo is None:
        now_utc = now.replace(tzinfo=timezone.utc)
    else:
        now_utc = now.astimezone(timezone.utc)
    due_at = now_utc + timedelta(seconds=TEST_REMINDER_DELAY_SECONDS)

    plant_id = create_plant(
        chat_id,
        TEST_PLANT_NICKNAME,
        db_path=db_path,
        scientific_name=TEST_PLANT_SCIENCE_NAME,
        origin_type="Testpflanze",
        water_interval_days=7,
        water_amount_ml=250,
        watering_method="Durchdringend gießen, überschüssiges Wasser abgießen",
        light_level="hell, indirekt",
        humidity_need="mittel",
        fertilizer_interval_days=30,
        toxicity_pets="giftig",
        toxicity_kids="giftig",
        persona_key="dramatisch",
        persona_prompt=TEST_PLANT_PERSONA,
        verbosity="normal",
    )
    create_reminder(
        plant_id,
        due_at,
        note="Erste Test-Erinnerung",
        db_path=db_path,
    )
    return get_plant(plant_id, db_path=db_path), due_at


def format_reminder(plant: dict[str, Any], reminder: dict[str, Any]) -> str:
    """Deterministic first-person reminder text (no LLM call)."""
    return format_reminder_fallback(plant, reminder)


def _bot_timezone() -> ZoneInfo:
    name = os.getenv("BOT_TIMEZONE", "Europe/Berlin").strip() or "Europe/Berlin"
    try:
        return ZoneInfo(name)
    except Exception:
        return ZoneInfo("Europe/Berlin")


def _as_utc(now: datetime | None) -> datetime:
    if now is None:
        return datetime.now(timezone.utc)
    if now.tzinfo is None:
        return now.replace(tzinfo=timezone.utc)
    return now.astimezone(timezone.utc)


def _snooze_due(
    mode: str,
    *,
    now: datetime | None = None,
    tz: ZoneInfo | None = None,
) -> datetime:
    """Compute a snooze target in UTC without any LLM involvement."""
    timezone_local = tz or _bot_timezone()
    now_utc = _as_utc(now)
    now_local = now_utc.astimezone(timezone_local)
    if mode == "1h":
        return now_utc + timedelta(hours=1)
    if mode == "18:00":
        target = now_local.replace(hour=18, minute=0, second=0, microsecond=0)
        if target <= now_local:
            target += timedelta(days=1)
        return target.astimezone(timezone.utc)
    if mode == "later":
        target_date = now_local.date() + timedelta(days=1)
        return datetime.combine(
            target_date, time(hour=9, minute=0), tzinfo=timezone_local
        ).astimezone(timezone.utc)
    raise ValueError(f"Unbekannter Snooze-Modus: {mode!r}")


def _water_plant_fast(
    plant_id: int,
    *,
    now: datetime | None = None,
    tz: ZoneInfo | None = None,
    chat_id: int | None = None,
) -> tuple[dict[str, Any] | None, datetime | None]:
    """Mark watered and schedule the next reminder directly in SQLite."""
    now_utc = _as_utc(now)
    updated = mark_watered(plant_id, now_utc, db_path=DEFAULT_DB_PATH)
    if updated is None:
        return None, None
    close_active_reminders(plant_id, db_path=DEFAULT_DB_PATH)
    next_due_local: datetime | None = None
    if updated.get("water_interval_days") is not None:
        timezone_local = tz or _bot_timezone()
        now_local = now_utc.astimezone(timezone_local)
        interval = effective_watering_interval_days(
            updated, now_local.date()
        )
        due_date = now_local.date() + timedelta(days=interval)
        next_due_local = datetime.combine(
            due_date, time(hour=9, minute=0), tzinfo=timezone_local
        )
        create_reminder(
            plant_id,
            next_due_local,
            note="Gießen",
            chat_id=chat_id,
            db_path=DEFAULT_DB_PATH,
        )
    return updated, next_due_local


def _reminder_keyboard(reminder_id: int) -> InlineKeyboardMarkup:
    return InlineKeyboardMarkup(
        [
            [
                InlineKeyboardButton(
                    "Gegossen", callback_data=f"rem:water:{reminder_id}"
                ),
                InlineKeyboardButton(
                    "18:00", callback_data=f"rem:snooze:{reminder_id}:18:00"
                ),
            ],
            [
                InlineKeyboardButton(
                    "+1 Std", callback_data=f"rem:snooze:{reminder_id}:1h"
                ),
                InlineKeyboardButton(
                    "Später", callback_data=f"rem:snooze:{reminder_id}:later"
                ),
            ],
        ]
    )


def _get_bot_data(
    context: ContextTypes.DEFAULT_TYPE,
) -> dict[str, Any] | None:
    application = getattr(context, "application", None)
    return getattr(application, "bot_data", None)


def _get_agent(context: ContextTypes.DEFAULT_TYPE) -> PlantBuddyAgent | None:
    bot_data = _get_bot_data(context)
    if not bot_data:
        return None
    return bot_data.get("agent")


def _pending_photos(
    context: ContextTypes.DEFAULT_TYPE,
) -> dict[int, dict[str, Any]]:
    bot_data = _get_bot_data(context)
    if bot_data is None:
        return {}
    return bot_data.setdefault(PENDING_PHOTOS_KEY, {})


def find_plant_from_caption(
    plants: Sequence[dict[str, Any]], caption: str
) -> dict[str, Any] | None:
    """Return the single plant explicitly named in the caption, else None."""
    if not caption or not plants:
        return None
    caption_cf = caption.casefold()
    matches: list[tuple[dict[str, Any], str]] = []
    for plant in plants:
        best = ""
        for name in (plant.get("nickname"), plant.get("scientific_name")):
            if not isinstance(name, str):
                continue
            needle = name.strip().casefold()
            if not needle:
                continue
            pattern = r"(?<!\w)" + re.escape(needle) + r"(?!\w)"
            if re.search(pattern, caption_cf) and len(needle) > len(best):
                best = needle
        if best:
            matches.append((plant, best))
    if not matches:
        return None
    # "Farn 2" should win over "Farn" when both match the same caption.
    filtered = [
        plant
        for plant, name in matches
        if not any(
            name != other_name and name in other_name
            for _, other_name in matches
        )
    ]
    unique = {plant["id"]: plant for plant in filtered}
    if len(unique) == 1:
        return next(iter(unique.values()))
    return None


def _format_photo_date(created_at: str, timezone_name: str) -> str:
    try:
        moment = datetime.fromisoformat(created_at.replace("Z", "+00:00"))
        if moment.tzinfo is None:
            moment = moment.replace(tzinfo=timezone.utc)
        return moment.astimezone(ZoneInfo(timezone_name)).strftime("%d.%m.%Y")
    except (ValueError, Exception):
        return created_at[:10]


def _delete_photo_files(
    photo_paths: Sequence[str], *, base_dir: Path | None = None
) -> int:
    """Delete photo files inside the project directory; never touch outside paths."""
    base = (base_dir or BASE_DIR).resolve()
    removed = 0
    for raw_path in photo_paths:
        try:
            path = Path(raw_path)
            if not path.is_absolute():
                path = base / path
            path = path.resolve()
            if path.is_relative_to(base) and path.is_file():
                path.unlink()
                removed += 1
        except OSError:
            logger.warning("Could not delete photo file %s", raw_path, exc_info=True)
    return removed


async def start_command(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    del context
    message = update.effective_message
    chat = update.effective_chat
    if message is None or chat is None:
        return

    try:
        known_plants = _plants_for_chat(chat.id)
        plant = None
        if not known_plants:
            plant, _due_at = ensure_test_plant(chat.id)
    except Exception:
        logger.exception("Could not prepare test plant for chat %s", chat.id)
        await message.reply_text(
            "Beim Anlegen der Testpflanze ist etwas schiefgelaufen. "
            "Bitte versuche es gleich noch einmal."
        )
        return

    if plant is None:
        names = ", ".join(p["nickname"] for p in known_plants[:5])
        await message.reply_text(
            "Hallo! 🌱 Schön, dass du wieder da bist.\n\n"
            f"Deine Pflanzen warten schon: {names}.\n\n"
            "Mit /delete_my_data kannst du alle Daten dieses Chats löschen "
            "und den Test neu starten."
        )
        return

    await message.reply_text(
        "Hallo! 🌱 Ich bin dein Pflanzen-Assistent.\n\n"
        f"Ich habe dir die Testpflanze {plant['nickname']} "
        f"({plant['scientific_name']}) angelegt. In etwa "
        f"{TEST_REMINDER_DELAY_SECONDS} Sekunden meldet sich "
        f"{plant['nickname']} mit einer Gieß-Erinnerung – direkt hier im Chat.\n\n"
        "Bleib also kurz da. Mit /delete_my_data kannst du alles zurücksetzen."
    )


async def delete_my_data_command(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    message = update.effective_message
    chat = update.effective_chat
    if message is None or chat is None:
        return

    try:
        result = delete_chat_data(chat.id)
        removed_photos = _delete_photo_files(result["photo_paths"])
    except Exception:
        logger.exception("Could not delete chat data for chat %s", chat.id)
        await message.reply_text(
            "Das Löschen hat nicht geklappt. Bitte versuche es gleich noch einmal."
        )
        return

    agent = _get_agent(context)
    if agent is not None:
        agent.clear_history(chat.id)
    bot_data = _get_bot_data(context)
    if bot_data is not None:
        pending = bot_data.get(PENDING_PHOTOS_KEY)
        if isinstance(pending, dict):
            pending.pop(chat.id, None)

    if result["plants"] == 0:
        await message.reply_text(
            "Für diesen Chat sind keine Daten gespeichert. "
            "Mit /start kannst du neu beginnen."
        )
        return

    photo_note = (
        f" und {removed_photos} Foto(s)" if removed_photos else ""
    )
    await message.reply_text(
        "Erledigt – alle Daten zu diesem Chat wurden gelöscht "
        f"({result['plants']} Pflanze(n), {result['reminders']} Erinnerung(en), "
        f"{result['health_logs']} Gesundheitslog(s){photo_note}).\n\n"
        + (
            "Pflanzen aus der LeafLover-App bleiben erhalten."
            if _is_owner(chat.id)
            else "Mit /start legst du Brian neu an."
        )
    )


def _with_product_links(reply: Any) -> str:
    products = getattr(reply, "products", None)
    if not products:
        return reply.text
    return f"{reply.text}\n\n{format_product_links(products)}"


async def text_message(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    message = update.effective_message
    chat = update.effective_chat
    if message is None or chat is None or message.text is None:
        return

    agent = _get_agent(context)
    if agent is None:
        await message.reply_text(
            "Die KI-Anbindung ist gerade nicht verfügbar. "
            "Bitte versuche es gleich noch einmal."
        )
        return

    try:
        await context.bot.send_chat_action(
            chat_id=chat.id, action=ChatAction.TYPING
        )
    except TelegramError:
        logger.debug("Could not send typing action", exc_info=True)

    try:
        reply = await agent.handle_text(chat.id, message.text)
    except Exception:
        logger.exception("Agent failed while handling text in chat %s", chat.id)
        await message.reply_text(
            "Entschuldige, meine KI-Anbindung hat gerade ein Problem. "
            "Bitte versuche es gleich noch einmal."
        )
        return

    await message.reply_text(_with_product_links(reply))


async def _process_plant_photo(
    context: ContextTypes.DEFAULT_TYPE,
    reply_target: Any,
    chat_id: int,
    plant: dict[str, Any],
    file_id: str,
    caption: str = "",
    *,
    base_dir: Path | None = None,
) -> None:
    """Download, compress, store and analyze one plant photo."""
    try:
        telegram_file = await context.bot.get_file(file_id)
        raw = bytes(await telegram_file.download_as_bytearray())
    except Exception:
        logger.exception("Could not download photo for chat %s", chat_id)
        await reply_target.reply_text(
            "Das Foto konnte ich nicht herunterladen. Bitte versuch es noch einmal."
        )
        return

    try:
        jpeg = compress_photo(raw)
    except PhotoProcessingError as exc:
        await reply_target.reply_text(str(exc))
        return

    agent = _get_agent(context)
    preflight_done = False
    validate_photo = getattr(agent, "validate_plant_photo", None)
    if callable(validate_photo):
        try:
            blocked = await validate_photo(chat_id, jpeg, caption)
        except Exception:
            logger.exception(
                "Photo preflight failed for chat %s", chat_id
            )
            await reply_target.reply_text(
                "Das Foto konnte gerade nicht geprüft werden. Bitte versuch "
                "es gleich noch einmal."
            )
            return
        if blocked is not None:
            await reply_target.reply_text(blocked.text)
            return
        preflight_done = True

    base = base_dir or BASE_DIR
    try:
        rel_path = save_photo_file(
            jpeg, chat_id=chat_id, plant_id=plant["id"], base_dir=base
        )
    except OSError:
        logger.exception("Could not save photo for plant %s", plant["id"])
        await reply_target.reply_text(
            "Das Foto konnte nicht gespeichert werden. Bitte versuch es gleich noch einmal."
        )
        return

    try:
        add_plant_photo(
            plant["id"],
            rel_path,
            note=caption or None,
            db_path=DEFAULT_DB_PATH,
        )
    except Exception:
        logger.exception("Could not store photo metadata for plant %s", plant["id"])
        _delete_photo_files([rel_path], base_dir=base)
        await reply_target.reply_text(
            "Das Foto konnte nicht gespeichert werden. Bitte versuch es gleich noch einmal."
        )
        return

    if agent is None:
        await reply_target.reply_text(
            f"Das Foto für {plant['nickname']} ist gespeichert. Die KI-Analyse "
            "ist gerade nicht verfügbar."
        )
        return

    try:
        reply = await agent.handle_photo(
            chat_id,
            plant,
            jpeg,
            caption,
            photo_path=rel_path,
            preflight_done=preflight_done,
        )
    except Exception:
        logger.exception(
            "Photo analysis failed for plant %s in chat %s",
            plant["id"],
            chat_id,
        )
        await reply_target.reply_text(
            f"Das Foto für {plant['nickname']} ist gespeichert, aber die "
            "Analyse hat gerade nicht geklappt. Bitte versuch es gleich noch einmal."
        )
        return

    await reply_target.reply_text(_with_product_links(reply))


async def photo_message(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    message = update.effective_message
    chat = update.effective_chat
    if message is None or chat is None:
        return
    photos = getattr(message, "photo", None) or ()
    if not photos:
        return

    try:
        plants = _plants_for_chat(chat.id)
    except Exception:
        logger.exception("Could not load plants for photo in chat %s", chat.id)
        await message.reply_text(
            "Ich konnte deine Pflanzen gerade nicht laden. Bitte versuch es gleich noch einmal."
        )
        return

    if not plants:
        await message.reply_text(
            "Ich kenne in diesem Chat noch keine Pflanze. Mit /start lege ich "
            "Brian an – oder sag mir einfach, wie deine Pflanze heißt."
        )
        return

    caption = (getattr(message, "caption", None) or "").strip()
    file_id = photos[-1].file_id
    target = find_plant_from_caption(plants, caption)
    if len(plants) == 1:
        target = plants[0]

    if target is not None:
        await _process_plant_photo(
            context, message, chat.id, target, file_id, caption
        )
        return

    pending = _pending_photos(context)
    pending[chat.id] = {"file_id": file_id, "caption": caption}
    buttons = [
        [
            InlineKeyboardButton(
                plant["nickname"], callback_data=f"photo:{plant['id']}"
            )
        ]
        for plant in plants[:20]
    ]
    await message.reply_text(
        "Für welche Pflanze ist das Foto?",
        reply_markup=InlineKeyboardMarkup(buttons),
    )


async def photo_choice_callback(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    query = update.callback_query
    if query is None:
        return
    await query.answer()
    message = query.message
    chat = getattr(message, "chat", None) or update.effective_chat
    if message is None or chat is None:
        return
    chat_id = chat.id
    data = query.data or ""
    pending_map = _pending_photos(context)
    pending = pending_map.get(chat_id)
    if pending is None or not data.startswith("photo:"):
        await message.reply_text(
            "Das Foto ist nicht mehr verfügbar. Bitte schick es einfach noch einmal."
        )
        return
    try:
        plant_id = int(data.split(":", 1)[1])
    except (ValueError, IndexError):
        pending_map.pop(chat_id, None)
        await message.reply_text(
            "Das Foto ist nicht mehr verfügbar. Bitte schick es einfach noch einmal."
        )
        return

    try:
        plant = get_plant(plant_id, db_path=DEFAULT_DB_PATH)
    except Exception:
        logger.exception("Could not load plant %s for photo", plant_id)
        await message.reply_text(
            "Die Pflanze konnte gerade nicht geladen werden. Bitte versuch es noch einmal."
        )
        return
    if (
        plant is None
        or plant_id not in {p["id"] for p in _plants_for_chat(chat_id)}
        or not plant["is_alive"]
    ):
        pending_map.pop(chat_id, None)
        await message.reply_text(
            "Diese Pflanze gibt es nicht mehr. Bitte schick das Foto erneut."
        )
        return

    pending_map.pop(chat_id, None)
    try:
        await query.edit_message_text(
            f"📷 Foto wird {plant['nickname']} zugeordnet und analysiert …"
        )
    except TelegramError:
        logger.debug("Could not edit photo choice message", exc_info=True)

    await _process_plant_photo(
        context,
        message,
        chat_id,
        plant,
        pending["file_id"],
        pending.get("caption") or "",
    )


async def photos_command(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    message = update.effective_message
    chat = update.effective_chat
    if message is None or chat is None:
        return
    name = " ".join(getattr(context, "args", None) or []).strip()
    try:
        if name:
            matches = find_visible_plants(
                chat.id,
                name,
                see_all=_is_owner(chat.id),
                owner_ids=owner_chat_ids(),
                db_path=DEFAULT_DB_PATH,
            )
            if not matches:
                await message.reply_text(
                    f"Keine lebende Pflanze namens '{name}' gefunden."
                )
                return
            if len(matches) > 1:
                names = ", ".join(p["nickname"] for p in matches)
                await message.reply_text(
                    f"Mehrere Pflanzen passen zu '{name}': {names}. "
                    "Bitte schreib den genauen Namen, z. B. /fotos Brian."
                )
                return
            plant = matches[0]
        else:
            plants = _plants_for_chat(chat.id)
            if not plants:
                await message.reply_text(
                    "Für diesen Chat sind noch keine Pflanzen gespeichert."
                )
                return
            if len(plants) > 1:
                await message.reply_text(
                    "Für welche Pflanze? Schreib z. B. /fotos Brian."
                )
                return
            plant = plants[0]
        photos = list_plant_photos(plant["id"], db_path=DEFAULT_DB_PATH)
    except Exception:
        logger.exception("Could not load photo timeline in chat %s", chat.id)
        await message.reply_text(
            "Die Fotos konnten gerade nicht geladen werden. Bitte versuch es noch einmal."
        )
        return

    if not photos:
        await message.reply_text(
            f"Für {plant['nickname']} sind noch keine Fotos gespeichert. "
            f"Schick mir einfach ein Foto von {plant['nickname']}."
        )
        return

    selected = photos[-MAX_TIMELINE_PHOTOS:]
    agent = _get_agent(context)
    tz_name = (
        getattr(agent, "timezone_name", None)
        or os.getenv("BOT_TIMEZONE", "Europe/Berlin").strip()
        or "Europe/Berlin"
    )
    sent = 0
    for photo in selected:
        path = resolve_photo_path(photo["photo_path"], base_dir=BASE_DIR)
        if path is None:
            logger.warning(
                "Stored photo missing or unsafe: %s", photo["photo_path"]
            )
            continue
        caption = (
            f"{plant['nickname']} – "
            f"{_format_photo_date(photo['created_at'], tz_name)}"
        )
        if photo.get("note"):
            caption += f"\n{photo['note']}"
        try:
            with path.open("rb") as handle:
                await message.reply_photo(photo=handle, caption=caption[:1024])
            sent += 1
        except TelegramError:
            logger.exception("Could not send stored photo %s", photo["id"])
        except OSError:
            logger.exception(
                "Could not read stored photo %s", photo["photo_path"]
            )

    if sent == 0:
        await message.reply_text(
            f"Die gespeicherten Fotos von {plant['nickname']} konnte ich nicht laden."
        )
    elif len(photos) > len(selected):
        await message.reply_text(
            f"… das waren die letzten {len(selected)} von {len(photos)} Fotos."
        )


async def personas_command(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    del context
    message = update.effective_message
    if message is None:
        return
    lines = ["Persönlichkeiten für deine Pflanzen:", ""]
    lines.extend(
        f"• {persona.key} – {persona.label}: {persona.description}"
        for persona in PERSONAS
    )
    lines.extend(
        [
            "",
            "Neue Pflanzen bekommen automatisch eine zufällige Persönlichkeit.",
            "Ändern geht per Nachricht, z. B. „Gib Brian die Persönlichkeit coach“ "
            "oder „Brians Sprachstil: immer sehr förmlich und knapp“.",
        ]
    )
    await message.reply_text("\n".join(lines))


async def reminder_action_callback(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    """Handle [Gegossen]/[18:00]/[+1 Std]/[Später] directly in SQLite."""
    del context
    query = update.callback_query
    if query is None:
        return
    await query.answer()
    data = query.data or ""
    parts = data.split(":")
    message = getattr(query, "message", None)
    chat = getattr(message, "chat", None) or getattr(
        update, "effective_chat", None
    )
    chat_id = getattr(chat, "id", None)
    if len(parts) < 3 or parts[0] != "rem" or chat_id is None:
        return
    action = parts[1]
    try:
        reminder_id = int(parts[2])
    except (ValueError, TypeError):
        return
    try:
        reminder = get_reminder(reminder_id, db_path=DEFAULT_DB_PATH)
        plant = (
            get_plant(reminder["plant_id"], db_path=DEFAULT_DB_PATH)
            if reminder is not None
            else None
        )
    except Exception:
        logger.exception("Could not load reminder %s", reminder_id)
        await message.reply_text(
            "Die Erinnerung konnte gerade nicht geladen werden. Bitte versuch es noch einmal."
        )
        return
    if (
        plant is None
        or chat_id not in (plant.get("chat_id"), reminder.get("chat_id"))
        or not plant.get("is_alive")
    ):
        text = "Diese Erinnerung ist nicht mehr verfügbar."
        try:
            await query.edit_message_text(text, reply_markup=None)
        except TelegramError:
            logger.debug("Could not edit reminder message", exc_info=True)
        return

    now = datetime.now(timezone.utc)
    try:
        if action == "water":
            updated, next_due = _water_plant_fast(
                plant["id"], now=now, chat_id=chat_id
            )
            if updated is None:
                raise ValueError("Pflanze nicht gefunden")
            text = f"💧 {plant['nickname']} wurde als gegossen markiert."
            if next_due is not None:
                local_due = next_due.astimezone(_bot_timezone())
                text += (
                    " Nächste Erinnerung: "
                    f"{local_due.strftime('%d.%m.%Y %H:%M')}."
                )
        elif action == "snooze":
            mode = parts[3] if len(parts) > 3 else "later"
            due = _snooze_due(mode, now=now)
            reschedule_next_reminder(
                plant["id"],
                due,
                note="Verschoben",
                chat_id=chat_id,
                db_path=DEFAULT_DB_PATH,
            )
            local_due = due.astimezone(_bot_timezone())
            text = (
                f"⏰ Erinnerung für {plant['nickname']} verschoben auf "
                f"{local_due.strftime('%d.%m.%Y %H:%M')}."
            )
        else:
            return
    except Exception:
        logger.exception(
            "Fast-path reminder action %s failed for reminder %s",
            action,
            reminder_id,
        )
        text = "Das hat gerade nicht geklappt. Bitte versuch es noch einmal."
    try:
        await query.edit_message_text(text, reply_markup=None)
    except TelegramError:
        logger.debug("Could not edit reminder message", exc_info=True)


async def refresh_products(context: ContextTypes.DEFAULT_TYPE) -> None:
    """JobQueue job: scrape the shops once a day, off the event loop."""
    del context
    try:
        if not await asyncio.to_thread(scrape_is_due):
            return
        outcomes = await asyncio.to_thread(scrape_all)
    except Exception:
        logger.exception("Product scrape failed")
        return
    logger.info(
        "Product scrape finished: %s products, problems: %s",
        sum(len(outcome.products) for outcome in outcomes),
        [
            f"{outcome.shop_name}/{outcome.category}: {outcome.status}"
            for outcome in outcomes
            if outcome.status not in ("ok", "empty")
        ]
        or "none",
    )


async def send_due_reminders(context: ContextTypes.DEFAULT_TYPE) -> None:
    """JobQueue job: deliver due reminders with zero-LLM action buttons."""
    try:
        reminders = get_due_reminders()
    except Exception:
        logger.exception("Could not load due reminders")
        return

    agent = _get_agent(context)
    for reminder in reminders:
        reminder_id = reminder["id"]
        try:
            plant = get_plant(reminder["plant_id"])
        except Exception:
            logger.exception("Could not load plant for reminder %s", reminder_id)
            continue
        if plant is None:
            set_reminder_status(reminder_id, "done")
            continue
        target_chat = reminder.get("chat_id") or plant["chat_id"]
        if is_app_chat_id(target_chat):
            # The app notifies about its own plants; Telegram has no such chat.
            set_reminder_status(reminder_id, "done")
            continue

        text = format_reminder(plant, reminder)
        try:
            await context.bot.send_message(
                chat_id=target_chat,
                text=text,
                reply_markup=_reminder_keyboard(reminder_id),
            )
        except Forbidden:
            logger.warning(
                "Bot was blocked in chat %s; marking reminder %s done",
                target_chat,
                reminder_id,
            )
            set_reminder_status(reminder_id, "done")
            continue
        except TelegramError:
            logger.exception("Could not send reminder %s", reminder_id)
            continue
        except Exception:
            logger.exception("Unexpected error sending reminder %s", reminder_id)
            continue

        try:
            set_reminder_status(reminder_id, "done")
        except Exception:
            logger.exception("Could not mark reminder %s as done", reminder_id)
        else:
            if agent is not None:
                agent.record_reminder(target_chat, text)
            logger.info(
                "Sent reminder %s for plant %s to chat %s",
                reminder_id,
                plant["id"],
                target_chat,
            )


async def error_handler(
    update: object, context: ContextTypes.DEFAULT_TYPE
) -> None:
    logger.error(
        "Unhandled error while processing update %r",
        update,
        exc_info=context.error,
    )


async def post_init(application: Application) -> None:
    try:
        await application.bot.set_my_commands(
            [
                BotCommand(
                    "start",
                    "Bot starten und Brian als Testpflanze anlegen",
                ),
                BotCommand(
                    "fotos",
                    "Foto-Zeitverlauf einer Pflanze anzeigen (/fotos Name)",
                ),
                BotCommand(
                    "personas",
                    "Persönlichkeiten für Pflanzen anzeigen",
                ),
                BotCommand(
                    "delete_my_data",
                    "Alle Daten dieses Chats löschen",
                ),
            ]
        )
    except TelegramError:
        logger.warning("Could not register bot commands", exc_info=True)


def build_application(
    token: str, agent: PlantBuddyAgent | None = None
) -> Application:
    application = (
        Application.builder()
        .token(token)
        .connect_timeout(20.0)
        .read_timeout(20.0)
        .write_timeout(20.0)
        .pool_timeout(10.0)
        .get_updates_connect_timeout(20.0)
        .get_updates_read_timeout(40.0)
        .get_updates_write_timeout(20.0)
        .get_updates_pool_timeout(10.0)
        .post_init(post_init)
        .build()
    )
    application.add_handler(CommandHandler("start", start_command))
    application.add_handler(CommandHandler("fotos", photos_command))
    application.add_handler(CommandHandler("personas", personas_command))
    application.add_handler(
        CommandHandler("delete_my_data", delete_my_data_command)
    )
    if agent is not None:
        application.bot_data["agent"] = agent
    application.add_handler(
        CallbackQueryHandler(
            photo_choice_callback, pattern=r"^photo:\d+$"
        )
    )
    application.add_handler(
        CallbackQueryHandler(reminder_action_callback, pattern=r"^rem:")
    )
    application.add_handler(
        MessageHandler(filters.PHOTO & ~filters.COMMAND, photo_message)
    )
    application.add_handler(
        MessageHandler(filters.TEXT & ~filters.COMMAND, text_message)
    )
    application.add_error_handler(error_handler)

    if application.job_queue is None:
        raise RuntimeError(
            "JobQueue ist nicht verfügbar. Bitte "
            "'python-telegram-bot[job-queue]' installieren."
        )
    application.job_queue.run_repeating(
        send_due_reminders,
        interval=REMINDER_CHECK_INTERVAL_SECONDS,
        first=5,
        name="due-reminders",
    )
    application.job_queue.run_repeating(
        refresh_products,
        interval=PRODUCT_CHECK_INTERVAL_SECONDS,
        first=60,
        name="refresh-products",
    )
    return application


def _start_api_with_retry(agent: Any, *, attempts: int = 20, **kwargs: Any) -> Any:
    """Start the API; after a restart the old process may still hold the port."""
    for attempt in range(1, attempts + 1):
        try:
            return start_server_thread(agent, **kwargs)
        except OSError:
            if attempt == attempts:
                raise
            sleep(1)


def main() -> None:
    logging.basicConfig(
        format="%(asctime)s %(levelname)s %(name)s: %(message)s",
        level=logging.INFO,
    )
    # httpx logs full request URLs at INFO level; Telegram URLs contain the token.
    for noisy_logger in ("httpx", "httpcore"):
        logging.getLogger(noisy_logger).setLevel(logging.WARNING)
    load_dotenv(BASE_DIR / ".env")

    token = os.getenv("TELEGRAM_BOT_TOKEN", "").strip()
    if not token:
        raise SystemExit(
            "TELEGRAM_BOT_TOKEN fehlt in .env – bitte eintragen und erneut starten."
        )
    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    if not api_key:
        raise SystemExit(
            "GEMINI_API_KEY fehlt in .env – bitte eintragen und erneut starten."
        )

    timezone_name = os.getenv("BOT_TIMEZONE", "Europe/Berlin").strip()
    timezone_name = timezone_name or "Europe/Berlin"
    try:
        ZoneInfo(timezone_name)
    except Exception as exc:
        raise SystemExit(
            f"BOT_TIMEZONE ist ungültig: {timezone_name!r}"
        ) from exc

    model = os.getenv("GEMINI_MODEL", "").strip() or DEFAULT_MODEL
    vision_model = os.getenv("GEMINI_VISION_MODEL", "").strip() or model
    init_db()
    agent = PlantBuddyAgent(
        api_key,
        timezone_name=timezone_name,
        model=model,
        vision_model=vision_model,
        shared_chat_ids=owner_chat_ids(),
    )
    application = build_application(token, agent=agent)

    api_enabled = os.getenv("API_ENABLED", "1").strip().lower() not in (
        "0",
        "false",
        "no",
        "off",
    )
    api_server = None
    if api_enabled:
        api_host = os.getenv("API_HOST", DEFAULT_API_HOST).strip() or DEFAULT_API_HOST
        try:
            api_port = int(
                os.getenv("API_PORT", str(DEFAULT_API_PORT)).strip()
            )
        except ValueError:
            logger.warning(
                "API_PORT ist keine gültige Portnummer; API wird nicht gestartet."
            )
            api_enabled = False
        if api_enabled:
            bot_username = os.getenv("TELEGRAM_BOT_USERNAME", "").strip() or None
            # Separate agent: the local app may see every plant, Telegram chats
            # only their own unless listed in TELEGRAM_OWNER_CHAT_ID.
            api_agent = PlantBuddyAgent(
                api_key,
                timezone_name=timezone_name,
                model=model,
                vision_model=vision_model,
                shared_plant_db=True,
                shared_chat_ids=owner_chat_ids(),
            )
            try:
                api_server = _start_api_with_retry(
                    api_agent,
                    host=api_host,
                    port=api_port,
                    bot_username=bot_username,
                )
            except OSError:
                logger.exception(
                    "Lokale API konnte nicht auf %s:%s gestartet werden",
                    api_host,
                    api_port,
                )
            else:
                logger.info(
                    "Lokale API lauscht auf http://%s:%s",
                    api_host,
                    api_server.server_address[1],
                )

    logger.info(
        "PlantBuddy startet (Gemini %s, Zeitzone %s, DB %s)",
        model,
        timezone_name,
        DEFAULT_DB_PATH,
    )
    try:
        application.run_polling(allowed_updates=Update.ALL_TYPES)
    finally:
        if api_server is not None:
            api_server.shutdown()
            api_server.server_close()


if __name__ == "__main__":
    main()
