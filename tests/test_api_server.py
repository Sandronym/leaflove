"""Tests for the local LeafLover HTTP API and its hidden scope markers."""

from __future__ import annotations

import json
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path
from types import SimpleNamespace

from api_server import (
    attach_marker,
    chat_id_for_scope,
    create_server,
    parse_chat_message,
    sync_plants_for_chat,
)
from db import create_plant, set_app_pending, init_db, list_plants, mark_watered, upsert_products


class ScopeProtocolTests(unittest.TestCase):
    def test_valid_scopes_parse_and_strip_marker(self) -> None:
        for raw, expected_scope, expected_text in [
            ("[[ll:plant:12]] Hallo Brian", "plant:12", "Hallo Brian"),
            ("[[ll:doc:general]]\nWie oft gießen?", "doc:general", "Wie oft gießen?"),
            ("[[ll:fleet:general]] Flottenbericht bitte", "fleet:general", "Flottenbericht bitte"),
        ]:
            scope, text = parse_chat_message(raw)
            self.assertEqual(scope, expected_scope)
            self.assertEqual(text, expected_text)

    def test_marker_is_not_passed_to_agent_text(self) -> None:
        scope, text = parse_chat_message("[[ll:plant:3]] Blatt wird braun")
        self.assertEqual(scope, "plant:3")
        self.assertNotIn("[[ll:", text)

    def test_invalid_inputs_are_rejected(self) -> None:
        for raw in [
            None,
            "",
            "   ",
            "Hallo ohne Marker",
            "[[ll:]] Hallo",
            "[[ll:plant:0]] Hallo",
            "[[ll:plant:abc]] Hallo",
            "[[ll:unknown:general]] Hallo",
            "[[ll:plant:3]] [[ll:doc:general]] Hallo",
            "[[ll:plant:3]]   ",
        ]:
            with self.subTest(raw=raw):
                with self.assertRaises(ValueError):
                    parse_chat_message(raw)

    def test_scope_maps_to_separate_synthetic_chat_ids(self) -> None:
        self.assertEqual(chat_id_for_scope("doc:general"), -1)
        self.assertEqual(chat_id_for_scope("fleet:general"), -2)
        self.assertEqual(chat_id_for_scope("plant:1"), -1001)
        self.assertEqual(chat_id_for_scope("plant:77"), -1077)
        self.assertNotEqual(
            chat_id_for_scope("plant:1"),
            chat_id_for_scope("plant:2"),
        )
        with self.assertRaises(ValueError):
            chat_id_for_scope("bad")

    def test_attach_marker_strips_stray_markers_from_reply(self) -> None:
        self.assertEqual(
            attach_marker("doc:general", "[[ll:fleet:general]] Antwort"),
            "[[ll:doc:general]] Antwort",
        )


class FakeAgent:
    model = "gemini-test"

    def __init__(self) -> None:
        self.calls: list[tuple[int, str]] = []
        self.active_plants: list[str | None] = []
        self.plant_calls: list[tuple[int, str, str, str]] = []
        self.fail = False
        self.products: list[dict] = []

    async def suggest_care(self, info: dict) -> dict:
        if not info.get("scientific_name"):
            raise ValueError("Die Pflanzenart fehlt.")
        return {"water_interval_days": {"value": 9, "reason": "Winter"}}

    async def handle_text(
        self,
        chat_id: int,
        text: str,
        *,
        active_plant_name: str | None = None,
    ) -> SimpleNamespace:
        self.calls.append((chat_id, text))
        self.active_plants.append(active_plant_name)
        if self.fail:
            raise RuntimeError("Agent kaputt")
        reminders = (
            [
                {
                    "kind": "custom",
                    "plant_name": active_plant_name or "Brian",
                    "note": "Zweite Dosis Nematoden",
                    "due_at_epoch_ms": 1800000000000,
                }
            ]
            if "nematoden" in text.casefold()
            else []
        )
        return SimpleNamespace(
            text=f"Antwort {chat_id}: {text}",
            reminder=reminders[0] if reminders else None,
            reminders=reminders,
            products=self.products,
        )

    async def handle_plant_chat(
        self,
        chat_id: int,
        text: str,
        *,
        nickname: str,
        scientific_name: str = "",
    ) -> SimpleNamespace:
        self.plant_calls.append((chat_id, text, nickname, scientific_name))
        if self.fail:
            raise RuntimeError("Agent kaputt")
        reminder = (
            {
                "kind": "seasonal",
                "note": "Ableger",
                "due_at_epoch_ms": 1803900000000,
            }
            if "ableger" in text.casefold()
            else None
        )
        return SimpleNamespace(text=f"{nickname} sagt: {text}", reminder=reminder)


class ApiServerTests(unittest.TestCase):
    def setUp(self) -> None:
        self.agent = FakeAgent()
        self.server = create_server(
            self.agent,
            host="127.0.0.1",
            port=0,
            bot_username="@mein_plantbuddy_bot",
        )
        self.thread = threading.Thread(
            target=self.server.serve_forever,
            daemon=True,
        )
        self.thread.start()
        port = self.server.server_address[1]
        self.base = f"http://127.0.0.1:{port}"

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)

    def _request(
        self,
        method: str,
        path: str,
        payload: dict | None = None,
        raw_body: bytes | None = None,
    ) -> tuple[int, dict]:
        data = raw_body
        if payload is not None:
            data = json.dumps(payload).encode("utf-8")
        request = urllib.request.Request(
            f"{self.base}{path}",
            data=data,
            method=method,
            headers={"Content-Type": "application/json"},
        )
        try:
            with urllib.request.urlopen(request, timeout=10) as response:
                return response.status, json.loads(response.read().decode("utf-8"))
        except urllib.error.HTTPError as error:
            return error.code, json.loads(error.read().decode("utf-8"))

    def test_health_reports_model_and_telegram_bot(self) -> None:
        status, body = self._request("GET", "/api/v1/health")
        self.assertEqual(status, 200)
        self.assertEqual(body["status"], "ok")
        self.assertEqual(body["model"], "gemini-test")
        self.assertEqual(body["telegram_bot"], "mein_plantbuddy_bot")

    def test_chat_strips_marker_and_returns_marker(self) -> None:
        status, body = self._request(
            "POST",
            "/api/v1/chat",
            {"message": "[[ll:plant:7]] Warum wird mein Blatt braun?"},
        )
        self.assertEqual(status, 200)
        self.assertEqual(body["scope"], "plant:7")
        self.assertTrue(body["reply"].startswith("[[ll:plant:7]] "))
        self.assertIn("Warum wird mein Blatt braun?", body["reply"])
        self.assertEqual(self.agent.calls, [(-1007, "Warum wird mein Blatt braun?")])

    def test_plant_chat_mode_uses_plant_voice_and_context(self) -> None:
        status, body = self._request(
            "POST",
            "/api/v1/chat",
            {
                "message": "[[ll:plant:7]] hey brian was geht?",
                "mode": "chat",
                "plant_name": "Brian",
                "plant_species": "Monstera deliciosa",
            },
        )
        self.assertEqual(status, 200)
        self.assertTrue(body["reply"].startswith("[[ll:plant:7]] "))
        self.assertIn("Brian sagt:", body["reply"])
        self.assertEqual(
            self.agent.plant_calls,
            [(-1007, "hey brian was geht?", "Brian", "Monstera deliciosa")],
        )
        self.assertEqual(self.agent.calls, [])

    def test_plantdoc_mode_keeps_assistant_agent(self) -> None:
        status, _ = self._request(
            "POST",
            "/api/v1/chat",
            {
                "message": "[[ll:plant:7]] Warum wird mein Blatt braun?",
                "mode": "plantdoc",
                "plant_name": "Brian",
                "plant_species": "Monstera deliciosa",
            },
        )
        self.assertEqual(status, 200)
        self.assertEqual(self.agent.plant_calls, [])
        self.assertEqual(
            self.agent.calls,
            [(-1007, "Warum wird mein Blatt braun?")],
        )

    def test_general_chats_use_separate_histories(self) -> None:
        self._request(
            "POST",
            "/api/v1/chat",
            {"message": "[[ll:doc:general]] Frage an PlantDoc"},
        )
        self._request(
            "POST",
            "/api/v1/chat",
            {"message": "[[ll:fleet:general]] Frage zur Flotte"},
        )
        self.assertEqual(
            self.agent.calls,
            [
                (-1, "Frage an PlantDoc"),
                (-2, "Frage zur Flotte"),
            ],
        )

    def test_chat_rejects_bad_messages_with_400(self) -> None:
        for payload in [
            {},
            {"message": "ohne Marker"},
            {"message": "[[ll:plant:0]] Hallo"},
            {"message": 42},
        ]:
            with self.subTest(payload=payload):
                status, body = self._request("POST", "/api/v1/chat", payload)
                self.assertEqual(status, 400)
                self.assertIn("error", body)

        status, body = self._request(
            "POST",
            "/api/v1/chat",
            raw_body=b"{kaputt",
        )
        self.assertEqual(status, 400)
        self.assertIn("error", body)

    def test_agent_failure_returns_502(self) -> None:
        self.agent.fail = True
        status, body = self._request(
            "POST",
            "/api/v1/chat",
            {"message": "[[ll:doc:general]] Hallo"},
        )
        self.assertEqual(status, 502)
        self.assertIn("error", body)

    def test_unknown_routes_and_wrong_methods(self) -> None:
        status, _ = self._request("GET", "/api/v1/nope")
        self.assertEqual(status, 404)
        status, _ = self._request("GET", "/api/v1/chat")
        self.assertEqual(status, 405)
        status, _ = self._request("POST", "/api/v1/health", {})
        self.assertEqual(status, 405)

    def test_plant_chat_forwards_optional_reminder_metadata(self) -> None:
        status, body = self._request(
            "POST",
            "/api/v1/chat",
            {
                "message": "[[ll:plant:1]] Erinnere mich im Frühling an Ableger",
                "mode": "chat",
                "plant_name": "Brian",
                "plant_species": "Monstera deliciosa",
            },
        )
        self.assertEqual(status, 200)
        self.assertEqual(
            body["reminder"],
            {
                "kind": "seasonal",
                "note": "Ableger",
                "due_at_epoch_ms": 1803900000000,
            },
        )
        status2, body2 = self._request(
            "POST",
            "/api/v1/chat",
            {
                "message": "[[ll:plant:1]] Hallo Brian",
                "mode": "chat",
                "plant_name": "Brian",
            },
        )
        self.assertEqual(status2, 200)
        self.assertNotIn("reminder", body2)

    def test_products_endpoint_and_chat_products(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db_path = Path(tmp) / "plants.db"
            init_db(db_path)
            upsert_products(
                [
                    {
                        "category": "gelbtafeln",
                        "title": "Gelbtafeln",
                        "shop_name": "garten-bienen.at",
                        "is_austrian": True,
                        "price_eur": 9.2,
                        "product_url": "https://x.at/g",
                        "in_stock": True,
                    }
                ],
                db_path=db_path,
            )
            self.agent.db_path = db_path
            status, body = self._request("GET", "/api/v1/products")
            self.assertEqual(status, 200)
            self.assertEqual(body["products"][0]["url"], "https://x.at/g")
            self.agent.products = body["products"]
            _, chat = self._request(
                "POST", "/api/v1/chat", {"message": "[[ll:doc:general]] Produkt?"}
            )
            self.assertEqual(chat["products"], body["products"])

    def test_pending_plants_are_listed_until_acknowledged(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db_path = Path(tmp) / "plants.db"
            init_db(db_path)
            self.agent.db_path = db_path
            tommy = create_plant(-1001, "Tommy", db_path=db_path, water_interval_days=21)
            create_plant(-1001, "Brian", db_path=db_path)
            set_app_pending([tommy], True, db_path=db_path)
            _, body = self._request("GET", "/api/v1/plants/pending")
            self.assertEqual([p["nickname"] for p in body["plants"]], ["Tommy"])
            self.assertEqual(body["plants"][0]["water_interval_days"], 21)
            status, _ = self._request("POST", "/api/v1/plants/ack", {"ids": ["x"]})
            self.assertEqual(status, 400)
            status, _ = self._request("POST", "/api/v1/plants/ack", {"ids": [tommy]})
            self.assertEqual(status, 200)
            _, body = self._request("GET", "/api/v1/plants/pending")
            self.assertEqual(body["plants"], [])

    def test_fleet_sync_endpoint(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db_path = Path(tmp) / "plants.db"
            init_db(db_path)
            self.agent.db_path = db_path
            self.agent.shared_chat_ids = frozenset({42})
            create_plant(42, "Pia", db_path=db_path)
            status, body = self._request(
                "POST", "/api/v1/plants/sync", {"plants": [{"nickname": "Luna"}]}
            )
            self.assertEqual(status, 200)
            self.assertEqual([p["nickname"] for p in body["new_plants"]], ["Pia"])
            self.assertEqual(len(list_plants(-2, db_path=db_path)), 1)
            status, _ = self._request("POST", "/api/v1/plants/sync", {"plants": "x"})
            self.assertEqual(status, 400)

    def test_care_suggestions_endpoint(self) -> None:
        path = "/api/v1/care/suggest"
        status, body = self._request("POST", path, {"scientific_name": "Aloe vera"})
        self.assertEqual(status, 200)
        self.assertEqual(body["suggestions"]["water_interval_days"]["value"], 9)
        self.assertEqual(self._request("POST", path, {"room": "Bad"})[0], 400)

    def test_sync_plants_for_chat_is_idempotent_and_preserves_watering(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db_path = Path(tmp) / "plants.db"
            init_db(db_path)
            count = sync_plants_for_chat(
                -1001,
                [
                    {
                        "nickname": "Brian",
                        "scientific_name": "Monstera deliciosa",
                        "room": "Wohnzimmer",
                        "water_amount_ml": 100,
                        "water_interval_days": 7,
                    },
                    {
                        "nickname": "Luna",
                        "scientific_name": "Calathea orbifolia",
                        "room": "Schlafzimmer",
                    },
                ],
                db_path=db_path,
            )
            self.assertEqual(count, 2)
            plants = list_plants(-1001, db_path=db_path)
            brian = next(p for p in plants if p["nickname"] == "Brian")
            mark_watered(brian["id"], "2026-12-20T10:00:00Z", db_path=db_path)

            # Re-sync with updated room must keep last_watered_at intact and not duplicate
            sync_plants_for_chat(
                -1001,
                [
                    {
                        "nickname": "Brian",
                        "scientific_name": "Monstera deliciosa",
                        "room": "Büro",
                    }
                ],
                db_path=db_path,
            )
            plants_after = list_plants(-1001, db_path=db_path)
            self.assertEqual(len(plants_after), 2)
            brian_after = next(p for p in plants_after if p["nickname"] == "Brian")
            self.assertEqual(brian_after["room"], "Büro")
            self.assertEqual(brian_after["last_watered_at"], "2026-12-20T10:00:00Z")

    def test_plantdoc_syncs_plants_passes_active_plant_and_returns_reminders(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db_path = Path(tmp) / "plants.db"
            init_db(db_path)
            self.agent.db_path = db_path
            status, body = self._request(
                "POST",
                "/api/v1/chat",
                {
                    "message": "[[ll:plant:1]] brian bekommt nematoden, erinnere mich in 14 Tagen an die zweite dosis",
                    "mode": "plantdoc",
                    "plant_name": "Brian",
                    "plant_species": "Monstera deliciosa",
                    "plants": [
                        {
                            "nickname": "Brian",
                            "scientific_name": "Monstera deliciosa",
                            "room": "Wohnzimmer",
                            "water_amount_ml": 100,
                            "water_interval_days": 7,
                        },
                        {
                            "nickname": "Luna",
                            "scientific_name": "Calathea orbifolia",
                            "room": "Schlafzimmer",
                        },
                    ],
                },
            )
            self.assertEqual(status, 200)
            self.assertEqual(self.agent.active_plants[-1], "Brian")
            synced = list_plants(-1001, db_path=db_path)
            self.assertEqual({p["nickname"] for p in synced}, {"Brian", "Luna"})
            self.assertEqual(len(body["reminders"]), 1)
            self.assertEqual(body["reminders"][0]["plant_name"], "Brian")
            self.assertEqual(body["reminders"][0]["note"], "Zweite Dosis Nematoden")


if __name__ == "__main__":
    unittest.main()
