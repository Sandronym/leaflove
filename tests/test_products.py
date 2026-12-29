"""Tests for product relevance, ranking and scrape scheduling."""

from __future__ import annotations

import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

import bot
from db import init_db, upsert_products
from products import format_product_links, is_relevant, scrape_is_due, select_products


def product(title: str, price: float | None, **extra: object) -> dict[str, object]:
    return {
        "category": "duenger",
        "title": title,
        "shop_name": "gartenwelt.at",
        "is_austrian": True,
        "price_eur": price,
        "product_url": f"https://x.at/{title.replace(' ', '-')}",
        "in_stock": True,
        **extra,
    }


class ProductTests(unittest.IsolatedAsyncioTestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self._tmp.cleanup)
        self.db_path = Path(self._tmp.name) / "p.db"
        init_db(self.db_path)

    def test_unrelated_search_hits_are_rejected(self) -> None:
        self.assertFalse(is_relevant("duenger", "Faltblatt Dünger", 0.0))
        self.assertFalse(is_relevant("samen", "Dokas Hühnerbrust - Leinsamen"))
        self.assertFalse(is_relevant("nematoden", "Hypoaspis - Raubmilben geg. Nematoden"))
        self.assertTrue(is_relevant("nematoden", "SF-Nematoden gegen Trauermücken", 9.0))

    def test_ranking_prefers_indoor_unless_keywords_say_otherwise(self) -> None:
        upsert_products(
            [
                product("Rasendünger", 5.0),
                product("Universaldünger", 20.0),
                product("Langzeitdünger und", 10.0),
                product("Ausverkaufter Dünger", 1.0, in_stock=False),
            ],
            db_path=self.db_path,
        )
        titles = [p["title"] for p in select_products("duenger", db_path=self.db_path)]
        self.assertEqual(titles, ["Universaldünger", "Langzeitdünger", "Rasendünger"])
        first = select_products("duenger", keywords="Rasen", db_path=self.db_path)[0]
        self.assertEqual(first["title"], "Rasendünger")

    def test_old_products_disappear_and_scrape_becomes_due(self) -> None:
        self.assertTrue(scrape_is_due(db_path=self.db_path))
        upsert_products([product("Dünger", 5.0)], db_path=self.db_path)
        now = datetime.now(timezone.utc)
        self.assertFalse(scrape_is_due(now=now, db_path=self.db_path))
        self.assertTrue(scrape_is_due(now=now + timedelta(days=2), db_path=self.db_path))
        self.assertEqual(
            select_products(now=now + timedelta(days=15), db_path=self.db_path), []
        )

    def test_plant_category_keeps_only_plants(self) -> None:
        for title in ("Phalaenopsis Balanz Mix", "Caladium XL", "Monstera deliciosa"):
            self.assertTrue(is_relevant("pflanzen", title, None), title)
        for title in (
            "Grünpflanzenerde",
            "Keramik Würmchen",
            "Lechuza PON 3 Liter",
            "Organic-Balance® 250ml",
            "Das große GU Praxishandbuch Pflanzenschnitt",
            "Neudohum Grünpflanzen-",
        ):
            self.assertFalse(is_relevant("pflanzen", title, 5.0), title)
        upsert_products(
            [product("Monstera deliciosa", 19.90, category="pflanzen", shop_name="bellaflora.at")],
            db_path=self.db_path,
        )
        self.assertEqual(
            [p["title"] for p in select_products("pflanzen", db_path=self.db_path)],
            ["Monstera deliciosa"],
        )

    def test_init_db_migrates_old_products_check_constraint(self) -> None:
        import sqlite3

        old_db = Path(self._tmp.name) / "old.db"
        conn = sqlite3.connect(old_db)
        conn.executescript(
            """
            CREATE TABLE products (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL CHECK (
                    category IN ('nematoden', 'gelbtafeln', 'raubmilben', 'substrat', 'duenger', 'samen')
                ),
                title TEXT NOT NULL,
                shop_name TEXT NOT NULL,
                is_austrian INTEGER NOT NULL DEFAULT 1,
                price_eur REAL,
                unit_info TEXT,
                product_url TEXT NOT NULL,
                affiliate_url TEXT,
                in_stock INTEGER NOT NULL DEFAULT 1,
                last_scraped_at TEXT NOT NULL,
                UNIQUE(category, shop_name, product_url)
            );
            INSERT INTO products (
                category, title, shop_name, is_austrian, price_eur,
                product_url, in_stock, last_scraped_at
            ) VALUES (
                'duenger', 'Altbestand Dünger', 'gartenwelt.at', 1, 9.9,
                'https://x.at/old', 1, '2026-12-28T00:00:00Z'
            );
            """
        )
        conn.commit()
        conn.close()
        init_db(old_db)
        upsert_products(
            [product("Caladium XL", 14.9, category="pflanzen", shop_name="bellaflora.at")],
            db_path=old_db,
        )
        self.assertEqual(
            [p["title"] for p in select_products("pflanzen", db_path=old_db)],
            ["Caladium XL"],
        )
        self.assertEqual(
            [p["title"] for p in select_products("duenger", db_path=old_db)],
            ["Altbestand Dünger"],
        )

    def test_telegram_links(self) -> None:
        upsert_products([product("Dünger", 5.5)], db_path=self.db_path)
        text = format_product_links(select_products(db_path=self.db_path))
        self.assertIn("5,50 €", text)
        self.assertIn("https://x.at/Dünger", text)

    def test_api_start_waits_for_a_busy_port(self) -> None:
        with (
            patch("bot.start_server_thread", side_effect=[OSError, "server"]) as start,
            patch("bot.sleep"),
        ):
            self.assertEqual(bot._start_api_with_retry(None, port=1), "server")
        self.assertEqual(start.call_count, 2)

    async def test_refresh_job_only_scrapes_when_due(self) -> None:
        for due in (False, True):
            with (
                patch("bot.scrape_is_due", return_value=due),
                patch("bot.scrape_all", return_value=[]) as scrape,
            ):
                await bot.refresh_products(SimpleNamespace())
            self.assertEqual(scrape.called, due)


if __name__ == "__main__":
    unittest.main()
