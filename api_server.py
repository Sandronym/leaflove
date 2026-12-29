"""Local HTTP API for the LeafLover Android app.

The app talks to this server so PlantDoc answers can come from Gemini while
chats stay strictly separated. Every message carries a hidden scope marker:

    [[ll:plant:<id>]]  [[ll:doc:general]]  [[ll:fleet:general]]

The server validates the marker, derives a synthetic chat id (separate history
per plant, per general PlantDoc chat and per fleet chat), strips the marker
before Gemini sees the text and attaches the marker to the reply so the app can
verify that an answer belongs to the chat it asked for.
"""

from __future__ import annotations

import asyncio
import json
import logging
import os
import re
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from zoneinfo import ZoneInfo

from dotenv import load_dotenv

from ai_agent import DEFAULT_MODEL, PlantBuddyAgent
from app_sync import NEW_PLANT_FIELDS, sync_fleet, sync_plants_for_chat
from db import (
    DEFAULT_DB_PATH,
    init_db,
    list_all_plants,
    set_app_pending,
)
from plant_access import owner_chat_ids
from products import select_products

logger = logging.getLogger("plantbuddy.api")

BASE_DIR = Path(__file__).resolve().parent
DEFAULT_API_HOST = "127.0.0.1"
DEFAULT_API_PORT = 8787
MAX_BODY_BYTES = 64 * 1024

DOC_GENERAL_SCOPE = "doc:general"
FLEET_GENERAL_SCOPE = "fleet:general"
PLANT_SCOPE_PREFIX = "plant:"
DOC_GENERAL_CHAT_ID = -1
FLEET_GENERAL_CHAT_ID = -2
PLANT_CHAT_ID_BASE = 1000

_MARKER_RE = re.compile(r"\[\[ll:([^\[\]]+)\]\]")
_VALID_SCOPE_RE = re.compile(r"^(?:doc:general|fleet:general|plant:[1-9][0-9]*)$")


def is_valid_scope(scope: str) -> bool:
    return bool(_VALID_SCOPE_RE.fullmatch(scope))


def chat_id_for_scope(scope: str) -> int:
    """Map a validated scope marker to a synthetic chat id."""
    if scope == DOC_GENERAL_SCOPE:
        return DOC_GENERAL_CHAT_ID
    if scope == FLEET_GENERAL_SCOPE:
        return FLEET_GENERAL_CHAT_ID
    if scope.startswith(PLANT_SCOPE_PREFIX):
        plant_part = scope[len(PLANT_SCOPE_PREFIX):]
        if plant_part.isdigit() and not plant_part.startswith("0"):
            return -(PLANT_CHAT_ID_BASE + int(plant_part))
    raise ValueError(f"Ungültiger Chat-Marker: {scope!r}")


def parse_chat_message(raw: Any) -> tuple[str, str]:
    """Return ``(scope, clean_text)`` or raise ``ValueError`` for bad input."""
    if not isinstance(raw, str) or not raw.strip():
        raise ValueError("Nachricht fehlt.")
    markers = [match.strip() for match in _MARKER_RE.findall(raw)]
    if not markers:
        raise ValueError("Chat-Marker fehlt.")
    for marker in markers:
        if not is_valid_scope(marker):
            raise ValueError("Ungültiger Chat-Marker.")
    unique_scopes = set(markers)
    if len(unique_scopes) > 1:
        raise ValueError("Mehrere Chat-Marker in einer Nachricht.")
    scope = markers[0]
    clean_text = _MARKER_RE.sub("", raw).strip()
    if not clean_text:
        raise ValueError("Nachricht fehlt.")
    return scope, clean_text


def attach_marker(scope: str, reply_text: str) -> str:
    clean_reply = _MARKER_RE.sub("", reply_text or "").strip()
    return f"[[ll:{scope}]] {clean_reply}".strip()


# Reply text, first reminder, all reminders, products.
ApiReply = tuple[
    str, dict[str, Any] | None, list[dict[str, Any]], list[dict[str, Any]]
]


class _AgentRunner:
    """Runs async agent calls on one persistent event loop with a lock."""

    def __init__(self, agent: Any) -> None:
        self._agent = agent
        self._lock = threading.Lock()
        self._loop = asyncio.new_event_loop()
        self._thread = threading.Thread(
            target=self._run_loop,
            name="plantbuddy-api-agent",
            daemon=True,
        )
        self._thread.start()

    def _run_loop(self) -> None:
        asyncio.set_event_loop(self._loop)
        self._loop.run_forever()

    def run(self, coroutine: Any) -> Any:
        with self._lock:
            future = asyncio.run_coroutine_threadsafe(coroutine, self._loop)
            return future.result(timeout=120)

    def _await_reply(self, coroutine: Any) -> ApiReply:
        reply = self.run(coroutine)
        reply_text = getattr(reply, "text", None)
        if not isinstance(reply_text, str):
            reply_text = str(reply)
        raw_reminder = getattr(reply, "reminder", None)
        reminder = raw_reminder if isinstance(raw_reminder, dict) else None
        raw_reminders = getattr(reply, "reminders", None)
        reminders = (
            [item for item in raw_reminders if isinstance(item, dict)]
            if isinstance(raw_reminders, list)
            else ([reminder] if reminder is not None else [])
        )
        if reminder is None and reminders:
            reminder = reminders[0]
        products = getattr(reply, "products", None) or []
        return reply_text.strip(), reminder, reminders, products

    def handle_text(
        self,
        chat_id: int,
        text: str,
        *,
        active_plant_name: str | None = None,
    ) -> ApiReply:
        if active_plant_name:
            return self._await_reply(
                self._agent.handle_text(
                    chat_id, text, active_plant_name=active_plant_name
                )
            )
        return self._await_reply(self._agent.handle_text(chat_id, text))

    def handle_plant_chat(
        self,
        chat_id: int,
        text: str,
        *,
        nickname: str,
        scientific_name: str = "",
    ) -> ApiReply:
        return self._await_reply(
            self._agent.handle_plant_chat(
                chat_id,
                text,
                nickname=nickname,
                scientific_name=scientific_name,
            )
        )

    def close(self) -> None:
        if self._loop.is_closed():
            return
        self._loop.call_soon_threadsafe(self._loop.stop)
        if self._thread.is_alive() and threading.current_thread() is not self._thread:
            self._thread.join(timeout=2)
        self._loop.close()


class PlantBuddyApiServer(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def __init__(
        self,
        server_address: tuple[str, int],
        agent: Any,
        *,
        bot_username: str | None = None,
    ) -> None:
        self.agent = agent
        self.bot_username = (bot_username or "").strip().lstrip("@") or None
        self.runner = _AgentRunner(agent)
        super().__init__(server_address, ApiRequestHandler)

    @property
    def model(self) -> str:
        model = getattr(getattr(self, "agent", None), "model", None)
        return model if isinstance(model, str) and model else DEFAULT_MODEL

    @property
    def vision_model(self) -> str:
        model = getattr(getattr(self, "agent", None), "vision_model", None)
        return model if isinstance(model, str) and model else self.model

    def server_close(self) -> None:
        try:
            super().server_close()
        finally:
            self.runner.close()


class ApiRequestHandler(BaseHTTPRequestHandler):
    server: PlantBuddyApiServer
    protocol_version = "HTTP/1.1"

    def log_message(self, format: str, *args: Any) -> None:  # noqa: A002
        logger.info("%s - %s", self.address_string(), format % args)

    def _send_json(self, status: int, payload: dict[str, Any]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def _read_json(self) -> dict[str, Any]:
        length_header = self.headers.get("Content-Length")
        if length_header is None:
            raise ValueError("Content-Length fehlt.")
        try:
            length = int(length_header)
        except ValueError as exc:
            raise ValueError("Ungültige Content-Length.") from exc
        if length < 0:
            raise ValueError("Ungültige Content-Length.")
        if length > MAX_BODY_BYTES:
            raise OverflowError("Anfrage ist zu groß.")
        raw = self.rfile.read(length)
        if not raw:
            raise ValueError("Leerer Anfrage-Body.")
        try:
            data = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError) as exc:
            raise ValueError("Ungültiges JSON.") from exc
        if not isinstance(data, dict):
            raise ValueError("JSON-Objekt erwartet.")
        return data

    def do_GET(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path == "/api/v1/products":
            db_path = getattr(self.server.agent, "db_path", DEFAULT_DB_PATH)
            try:
                products = select_products(db_path=db_path)
            except Exception:
                logger.exception("Could not load products")
                self._send_json(500, {"error": "Produkte nicht verfügbar."})
                return
            self._send_json(200, {"products": products})
            return
        if path == "/api/v1/plants/pending":
            db_path = getattr(self.server.agent, "db_path", DEFAULT_DB_PATH)
            plants = [
                {key: plant[key] for key in NEW_PLANT_FIELDS}
                for plant in list_all_plants(db_path=db_path)
                if plant["app_pending"]
            ]
            self._send_json(200, {"plants": plants})
            return
        if path != "/api/v1/health":
            if path == "/api/v1/chat":
                self._send_json(405, {"error": "Methode nicht erlaubt."})
                return
            self._send_json(404, {"error": "Nicht gefunden."})
            return
        self._send_json(
            200,
            {
                "status": "ok",
                "service": "leaflover-api",
                "model": self.server.model,
                "vision_model": self.server.vision_model,
                "telegram_bot": self.server.bot_username or "",
            },
        )

    def _owner_ids(self) -> frozenset[int]:
        return frozenset(getattr(self.server.agent, "shared_chat_ids", ()))

    def _sync_fleet(self) -> None:
        try:
            payload = self._read_json()
            if not isinstance(payload.get("plants"), list):
                raise ValueError("plants muss eine Liste sein.")
        except OverflowError as exc:
            self._send_json(413, {"error": str(exc)})
            return
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
            return
        agent = self.server.agent
        try:
            result = sync_fleet(
                payload["plants"],
                payload.get("deleted"),
                ops=payload.get("ops"),
                acked_changes=payload.get("acked_changes"),
                events=payload.get("events"),
                owner_ids=self._owner_ids(),
                tz=getattr(agent, "tz", None) or ZoneInfo("Europe/Berlin"),
                db_path=getattr(agent, "db_path", DEFAULT_DB_PATH),
            )
        except Exception:
            logger.exception("Fleet sync failed")
            self._send_json(500, {"error": "Abgleich fehlgeschlagen."})
            return
        self._send_json(200, result)

    def _suggest_care(self) -> None:
        try:
            suggestions = self.server.runner.run(
                self.server.agent.suggest_care(self._read_json())
            )
        except OverflowError as exc:
            self._send_json(413, {"error": str(exc)})
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
        except Exception:
            logger.exception("Care suggestions failed")
            self._send_json(502, {"error": "Der Doc konnte gerade nicht antworten."})
        else:
            self._send_json(200, {"suggestions": suggestions})

    def _ack_plants(self) -> None:
        try:
            ids = self._read_json().get("ids")
            if not isinstance(ids, list) or not all(type(i) is int for i in ids):
                raise ValueError("ids muss eine Liste ganzer Zahlen sein.")
        except OverflowError as exc:
            self._send_json(413, {"error": str(exc)})
            return
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
            return
        db_path = getattr(self.server.agent, "db_path", DEFAULT_DB_PATH)
        set_app_pending(ids, False, db_path=db_path)
        self._send_json(200, {"ok": True})

    def do_POST(self) -> None:  # noqa: N802
        path = self.path.split("?", 1)[0]
        if path == "/api/v1/plants/sync":
            self._sync_fleet()
            return
        if path == "/api/v1/care/suggest":
            self._suggest_care()
            return
        if path == "/api/v1/plants/ack":
            self._ack_plants()
            return
        if path != "/api/v1/chat":
            if path == "/api/v1/health":
                self._send_json(405, {"error": "Methode nicht erlaubt."})
                return
            self._send_json(404, {"error": "Nicht gefunden."})
            return
        try:
            payload = self._read_json()
            scope, clean_text = parse_chat_message(payload.get("message"))
            chat_id = chat_id_for_scope(scope)
        except OverflowError as exc:
            self._send_json(413, {"error": str(exc)})
            return
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
            return

        mode = payload.get("mode")
        plant_name = payload.get("plant_name")
        plant_species = payload.get("plant_species")
        raw_plants = payload.get("plants")
        plant_chat = (
            scope.startswith(PLANT_SCOPE_PREFIX)
            and mode == "chat"
        )
        clean_name = (
            plant_name.strip()[:120]
            if isinstance(plant_name, str) and plant_name.strip()
            else ("Pflanze" if plant_chat else "")
        )
        clean_species = (
            plant_species.strip()[:160]
            if isinstance(plant_species, str)
            else ""
        )

        # Keep synthetic app chat ids populated with the app's plant fleet so
        # PlantDoc always knows Brian, Luna, Freddy and any newly added plants.
        agent_db_path = getattr(self.server.agent, "db_path", None)
        if agent_db_path is not None and (
            isinstance(raw_plants, list) or clean_name
        ):
            try:
                sync_plants_for_chat(
                    chat_id,
                    raw_plants,
                    fallback_name=clean_name or None,
                    fallback_species=clean_species or None,
                    owner_ids=self._owner_ids(),
                    db_path=agent_db_path,
                )
            except Exception:
                logger.exception(
                    "Plant sync failed for scope %s (chat %s)", scope, chat_id
                )

        try:
            if plant_chat:
                result = self.server.runner.handle_plant_chat(
                    chat_id,
                    clean_text,
                    nickname=clean_name,
                    scientific_name=clean_species,
                )
            else:
                active_name = (
                    clean_name if scope.startswith(PLANT_SCOPE_PREFIX) and clean_name else None
                )
                result = self.server.runner.handle_text(
                    chat_id,
                    clean_text,
                    active_plant_name=active_name,
                )
        except Exception:
            logger.exception("Agent failed for scope %s (chat %s)", scope, chat_id)
            self._send_json(
                502,
                {"error": "PlantDoc konnte gerade nicht antworten."},
            )
            return

        reply_text, reminder_meta, reminders_list, products = result

        response_payload: dict[str, Any] = {
            "reply": attach_marker(scope, reply_text),
            "scope": scope,
        }
        if isinstance(reminder_meta, dict):
            response_payload["reminder"] = reminder_meta
        if reminders_list:
            response_payload["reminders"] = reminders_list
        if products:
            response_payload["products"] = products
        self._send_json(200, response_payload)


def create_server(
    agent: Any,
    *,
    host: str = DEFAULT_API_HOST,
    port: int = DEFAULT_API_PORT,
    bot_username: str | None = None,
) -> PlantBuddyApiServer:
    return PlantBuddyApiServer(
        (host, port),
        agent,
        bot_username=bot_username,
    )


def start_server_thread(
    agent: Any,
    *,
    host: str = DEFAULT_API_HOST,
    port: int = DEFAULT_API_PORT,
    bot_username: str | None = None,
) -> PlantBuddyApiServer:
    """Create the server and serve it in a daemon thread."""
    server = create_server(
        agent,
        host=host,
        port=port,
        bot_username=bot_username,
    )
    thread = threading.Thread(
        target=server.serve_forever,
        name="plantbuddy-api-http",
        daemon=True,
    )
    thread.start()
    return server


def main() -> None:
    logging.basicConfig(
        format="%(asctime)s %(levelname)s %(name)s: %(message)s",
        level=logging.INFO,
    )
    load_dotenv(BASE_DIR / ".env")

    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    if not api_key:
        raise SystemExit(
            "GEMINI_API_KEY fehlt in .env – bitte eintragen und erneut starten."
        )
    timezone_name = os.getenv("BOT_TIMEZONE", "Europe/Berlin").strip()
    timezone_name = timezone_name or "Europe/Berlin"
    model = os.getenv("GEMINI_MODEL", "").strip() or DEFAULT_MODEL
    vision_model = os.getenv("GEMINI_VISION_MODEL", "").strip() or model
    host = os.getenv("API_HOST", DEFAULT_API_HOST).strip() or DEFAULT_API_HOST
    try:
        port = int(os.getenv("API_PORT", str(DEFAULT_API_PORT)).strip())
    except ValueError as exc:
        raise SystemExit("API_PORT ist keine gültige Portnummer.") from exc
    bot_username = os.getenv("TELEGRAM_BOT_USERNAME", "").strip() or None

    init_db(DEFAULT_DB_PATH)
    agent = PlantBuddyAgent(
        api_key,
        timezone_name=timezone_name,
        model=model,
        vision_model=vision_model,
        shared_plant_db=True,
        shared_chat_ids=owner_chat_ids(),
    )
    server = create_server(
        agent,
        host=host,
        port=port,
        bot_username=bot_username,
    )
    logger.info(
        "LeafLover API lauscht auf http://%s:%s (Gemini %s)",
        host,
        server.server_address[1],
        model,
    )
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        logger.info("LeafLover API wird beendet")
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
