"""PlantBuddy Telegram bot (Step 3: Gemini agent, tools, reminders)."""

from __future__ import annotations

import logging
import os
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Sequence
from zoneinfo import ZoneInfo

from dotenv import load_dotenv
from telegram import BotCommand, Update
from telegram.constants import ChatAction
from telegram.error import Forbidden, TelegramError
from telegram.ext import (
    Application,
    CommandHandler,
    ContextTypes,
    MessageHandler,
    filters,
)

from ai_agent import DEFAULT_MODEL, PlantBuddyAgent, format_reminder_fallback
from db import (
    DEFAULT_DB_PATH,
    create_plant,
    create_reminder,
    delete_chat_data,
    get_due_reminders,
    get_plant,
    init_db,
    list_plants,
    set_reminder_status,
)

logger = logging.getLogger("plantbuddy.bot")

BASE_DIR = Path(__file__).resolve().parent
TEST_PLANT_NICKNAME = "Brian"
TEST_PLANT_SCIENCE_NAME = "Monstera deliciosa"
TEST_REMINDER_DELAY_SECONDS = 60
REMINDER_CHECK_INTERVAL_SECONDS = 10

TEST_PLANT_PERSONA = (
    "Du bist Brian, eine leicht dramatische, aber liebevolle Monstera deliciosa. "
    "Sprich in der Ich-Perspektive, warm und mit einem Augenzwinkern. "
    "Erinnere an Wasser, Licht und gelegentliches Düngen, ohne zu nerven."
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
    """Fallback reminder text when Gemini is not available."""
    return format_reminder_fallback(plant, reminder)


def _get_agent(context: ContextTypes.DEFAULT_TYPE) -> PlantBuddyAgent | None:
    application = getattr(context, "application", None)
    bot_data = getattr(application, "bot_data", None)
    if not bot_data:
        return None
    return bot_data.get("agent")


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
        plant, _due_at = ensure_test_plant(chat.id)
    except Exception:
        logger.exception("Could not prepare test plant for chat %s", chat.id)
        await message.reply_text(
            "Beim Anlegen der Testpflanze ist etwas schiefgelaufen. "
            "Bitte versuche es gleich noch einmal."
        )
        return

    if plant is None:
        names = ", ".join(p["nickname"] for p in list_plants(chat.id)[:5])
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
        "Mit /start legst du Brian neu an."
    )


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

    await message.reply_text(reply.text)


async def photo_message(
    update: Update, context: ContextTypes.DEFAULT_TYPE
) -> None:
    del context
    message = update.effective_message
    if message is None:
        return
    await message.reply_text(
        "Fotos kann ich mir noch nicht ansehen – die Foto-Diagnose kommt in "
        "Schritt 4. 📷\n\nBeschreib mir das Problem gern erst einmal in Textform."
    )


async def send_due_reminders(context: ContextTypes.DEFAULT_TYPE) -> None:
    """JobQueue job: deliver due reminders and mark them as done."""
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

        text = format_reminder(plant, reminder)
        if agent is not None:
            try:
                text = await agent.generate_reminder(plant, reminder)
            except Exception:
                logger.exception(
                    "Agent reminder generation failed; using fallback"
                )

        try:
            await context.bot.send_message(
                chat_id=plant["chat_id"],
                text=text,
            )
        except Forbidden:
            logger.warning(
                "Bot was blocked in chat %s; marking reminder %s done",
                plant["chat_id"],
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
                agent.record_reminder(plant["chat_id"], text)
            logger.info(
                "Sent reminder %s for plant %s to chat %s",
                reminder_id,
                plant["id"],
                plant["chat_id"],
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
    application.add_handler(
        CommandHandler("delete_my_data", delete_my_data_command)
    )
    if agent is not None:
        application.bot_data["agent"] = agent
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
    return application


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
    init_db()
    agent = PlantBuddyAgent(api_key, timezone_name=timezone_name, model=model)
    application = build_application(token, agent=agent)
    logger.info(
        "PlantBuddy startet (Gemini %s, Zeitzone %s, DB %s)",
        model,
        timezone_name,
        DEFAULT_DB_PATH,
    )
    application.run_polling(allowed_updates=Update.ALL_TYPES)


if __name__ == "__main__":
    main()
