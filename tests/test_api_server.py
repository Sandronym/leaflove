"""Tests for the local LeaveLover HTTP API and its hidden scope markers."""

from __future__ import annotations

import json
import threading
import unittest
import urllib.error
import urllib.request
from types import SimpleNamespace

from api_server import (
    attach_marker,
    chat_id_for_scope,
    create_server,
    parse_chat_message,
)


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
        self.plant_calls: list[tuple[int, str, str, str]] = []
        self.fail = False

    async def handle_text(self, chat_id: int, text: str) -> SimpleNamespace:
        self.calls.append((chat_id, text))
        if self.fail:
            raise RuntimeError("Agent kaputt")
        return SimpleNamespace(text=f"Antwort {chat_id}: {text}")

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


if __name__ == "__main__":
    unittest.main()
