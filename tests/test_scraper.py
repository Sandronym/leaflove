"""Tests for scraper.py with HTML/JSON fixtures and a fake HTTP client."""

from __future__ import annotations

import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from db import init_db, list_products, upsert_products
from scraper import (
    Fetcher,
    apply_affiliate_tag,
    get_best_products,
    load_fallback_products,
    parse_bellaflora,
    parse_gartenbienen,
    parse_gartenwelt,
    parse_price_eur,
    parse_samenmaier,
    scrape_category,
    scrape_shop,
    sync_fallback_products,
)

GARTENBIENEN_HTML = """
<div data-xo-hover-show="p1" class="product xo-product-container-outer">
  <a class="card-img-top xo-product-image"
     href="https://shop.garten-bienen.at/pflanzen-schuetzen/nematoden-10m.html">
    <img src="images/thumbnail/produkte/small/AR_60265_0.jpg" alt="Nematoden" />
  </a>
  <div class="card-body">
    <span class="card-title xo-line-clamp-mobile-3">Nematoden gegen Trauermücken</span>
    <div class="product-short-description"><p>Nematoden</p></div>
    <span data-xo-po-part="price">ab 18,50 EUR</span>
    <span class="priceunit"> / Set</span>
    <div class="product-quantity">Mehr als 10 Set auf Lager</div>
  </div>
</div>
<div data-xo-hover-show="p2" class="product xo-product-container-outer">
  <a class="card-img-top xo-product-image"
     href="/pflanzen-schuetzen/nematop-kaefer-stopp.html"></a>
  <div class="card-body">
    <span class="card-title">Nematop Käfer-Stopp</span>
    <span data-xo-po-part="price">21,90 EUR</span>
    <span class="priceunit"> / Stk</span>
    <div class="product-quantity">Vorbestellbar ab 26. März 2027, aktuell nicht verfügbar</div>
  </div>
</div>
"""

GARTENWELT_HTML = """
<div class="searchpanelitem2 isPanelFor-Artikel">
  <div class="item-box">
    <figure><a href="/pflanzenschutz/bestell-set-nuetzlinge" title="Bestell-Set"><img data-src="/content/files/1/nuetzlinge.webp" /></a></figure>
    <div class="item-box-desc">
      <div class="content-area">
        <a href="/pflanzenschutz/bestell-set-nuetzlinge"><span class="h4">Bestell-Set Nützlinge</span></a>
        <p class="text-center">Geg. Bodenschädlinge Großflächen</p>
        <div class="price"><span>&#x20AC; 34,99</span></div>
      </div>
      <div class="availableArea"><div class="txt">Lieferbar</div></div>
    </div>
  </div>
</div>
<div class="searchpanelitem2 isPanelFor-Artikel">
  <div class="item-box">
    <div class="item-box-desc">
      <div class="content-area">
        <a id="link-to-article" href="/pflanzenschutz/ausverkauft"></a>
        <span class="h4">Nützlinge 10 m²</span>
        <p class="text-center"></p>
        <div class="price"><span>€ 19,99</span></div>
      </div>
      <div class="availableArea"><div class="txt">Nicht lieferbar</div></div>
    </div>
  </div>
</div>
"""

BELLAFLORA_HTML = """
<div id="contents">
  <div class="searchpanelitem isPanelFor-Artikel">
    <div class="item-box">
      <a href="/gartenzubehoer/gutschein-nuetzlinge" title="Gutschein für Nützlinge">
        <img src="/content/files/42/gutschein.webp" />
        <div class="item-box-desc">
          <div class="content-area">
            <span class="h4">Pflanzenschutz</span>
            <p class="center">Gutschein für Nützlinge 10 m²</p>
            <div class="infoText">12 g</div>
            <div class="price"><div class="priceView">
              <span class="pricevalue">--</span><span class="priceCent">--</span>
            </div></div>
          </div>
        </div>
      </a>
    </div>
  </div>
  <div class="searchpanelitem isPanelFor-Generic">
    <div class="item-box">
      <a href="/pflanzen/nuetzlinge-set" title="Nützlinge Set">
        <div class="item-box-desc">
          <div class="content-area">
            <span class="h4">Nützlinge</span>
            <p class="center">Nützlinge Set</p>
            <div class="price"><div class="priceView">
              <span class="pricevalue">19</span><span class="priceCent">,99</span>
            </div></div>
          </div>
        </div>
      </a>
    </div>
  </div>
</div>
"""

SAMENMAIER_PAYLOAD = [
    {
        "name": "BIO Tagetes Ehrenlegion",
        "permalink": "https://www.samen-maier.at/produkt/bio-tagetes-ehrenlegion",
        "is_in_stock": True,
        "is_on_backorder": False,
        "images": [
            {
                "thumbnail": "https://www.samen-maier.at/wp-content/uploads/tagetes-400x400.jpg",
                "src": "https://www.samen-maier.at/wp-content/uploads/tagetes.jpg",
            }
        ],
        "prices": {
            "price": "429",
            "currency_code": "EUR",
            "currency_minor_unit": 2,
        },
        "short_description": "<p><strong>Inhalt:</strong> 0,25 g</p>",
    },
    {
        "name": "Nicht auf Lager",
        "permalink": "https://www.samen-maier.at/produkt/nicht-auf-lager",
        "is_in_stock": False,
        "prices": {"price": "999", "currency_code": "EUR", "currency_minor_unit": 2},
    },
]


class FakeResponse:
    def __init__(self, status_code: int = 200, text: str = "", payload=None) -> None:
        self.status_code = status_code
        self.text = text
        self._payload = payload

    def json(self):
        if self._payload is None:
            raise ValueError("no json")
        return self._payload


class FakeClient:
    def __init__(self, responses: dict[str, FakeResponse]) -> None:
        self.responses = responses
        self.urls: list[str] = []

    def get(self, url: str, **kwargs):
        del kwargs
        self.urls.append(url)
        for prefix, response in self.responses.items():
            if url.startswith(prefix):
                return response
        return FakeResponse(404, "not found")

    def close(self) -> None:
        pass


class PriceAndAffiliateTests(unittest.TestCase):
    def test_parse_german_prices_and_unknown(self) -> None:
        self.assertEqual(parse_price_eur("ab 18,50 EUR"), 18.5)
        self.assertEqual(parse_price_eur("€ 34,99"), 34.99)
        self.assertEqual(parse_price_eur("1.234,56 €"), 1234.56)
        self.assertEqual(parse_price_eur("1.234 €"), 1234.0)
        self.assertEqual(parse_price_eur("19.99"), 19.99)
        self.assertEqual(parse_price_eur("19"), 19.0)
        self.assertIsNone(parse_price_eur("--"))
        self.assertIsNone(parse_price_eur(""))
        self.assertIsNone(parse_price_eur(None))
        self.assertIsNone(parse_price_eur(-3))

    def test_apply_affiliate_tag_params_and_template(self) -> None:
        url = "https://shop.garten-bienen.at/produkt.html?sort=1#top"
        with patch.dict(os.environ, {}, clear=True):
            self.assertEqual(apply_affiliate_tag(url, "garten-bienen.at"), url)
        with patch.dict(
            os.environ,
            {"GARTENBIENEN_AFF_PARAM": "ref=abc&source=leaflove"},
            clear=True,
        ):
            tagged = apply_affiliate_tag(url, "garten-bienen.at")
            self.assertEqual(
                tagged,
                "https://shop.garten-bienen.at/produkt.html?sort=1&ref=abc&source=leaflove#top",
            )
        with patch.dict(
            os.environ, {"GARTENWELT_AFF_PARAM": "nurcode"}, clear=True
        ):
            self.assertEqual(
                apply_affiliate_tag("https://www.gartenwelt.at/x", "gartenwelt.at"),
                "https://www.gartenwelt.at/x?ref=nurcode",
            )
        with patch.dict(
            os.environ, {"AMAZON_AFF_TAG": "leaflove-21"}, clear=True
        ):
            self.assertEqual(
                apply_affiliate_tag(
                    "https://www.amazon.at/dp/B000?th=1", "amazon.at"
                ),
                "https://www.amazon.at/dp/B000?th=1&tag=leaflove-21",
            )
        with patch.dict(
            os.environ,
            {"SAMENMAIER_AFF_URL_TEMPLATE": "https://partner.test/click?u={url}&id=7"},
            clear=True,
        ):
            self.assertEqual(
                apply_affiliate_tag(
                    "https://www.samen-maier.at/produkt/tagetes", "samen-maier.at"
                ),
                "https://partner.test/click?u=https%3A%2F%2Fwww.samen-maier.at%2Fprodukt%2Ftagetes&id=7",
            )


class ParserTests(unittest.TestCase):
    def test_parse_gartenbienen(self) -> None:
        products = parse_gartenbienen(GARTENBIENEN_HTML, "nematoden")
        self.assertEqual(len(products), 2)
        first = products[0]
        self.assertEqual(first["title"], "Nematoden gegen Trauermücken")
        self.assertEqual(first["shop_name"], "garten-bienen.at")
        self.assertEqual(first["price_eur"], 18.5)
        self.assertEqual(first["unit_info"], "Set")
        self.assertTrue(first["in_stock"])
        self.assertEqual(
            first["product_url"],
            "https://shop.garten-bienen.at/pflanzen-schuetzen/nematoden-10m.html",
        )
        self.assertEqual(
            first["image_url"],
            "https://shop.garten-bienen.at/images/thumbnail/produkte/small/AR_60265_0.jpg",
        )
        second = products[1]
        self.assertEqual(second["price_eur"], 21.9)
        self.assertFalse(second["in_stock"])
        self.assertEqual(
            second["product_url"],
            "https://shop.garten-bienen.at/pflanzen-schuetzen/nematop-kaefer-stopp.html",
        )

    def test_parse_gartenwelt(self) -> None:
        products = parse_gartenwelt(GARTENWELT_HTML, "nematoden")
        self.assertEqual(len(products), 2)
        first = products[0]
        self.assertEqual(first["title"], "Bestell-Set Nützlinge")
        self.assertEqual(first["price_eur"], 34.99)
        self.assertEqual(first["unit_info"], "Geg. Bodenschädlinge Großflächen")
        self.assertTrue(first["in_stock"])
        self.assertEqual(
            first["product_url"],
            "https://www.gartenwelt.at/pflanzenschutz/bestell-set-nuetzlinge",
        )
        self.assertEqual(
            first["image_url"],
            "https://www.gartenwelt.at/content/files/1/nuetzlinge.webp",
        )
        self.assertFalse(products[1]["in_stock"])
        self.assertEqual(products[1]["product_url"], "https://www.gartenwelt.at/pflanzenschutz/ausverkauft")

    def test_parse_bellaflora(self) -> None:
        products = parse_bellaflora(BELLAFLORA_HTML, "raubmilben")
        self.assertEqual(len(products), 2)
        self.assertEqual(products[0]["title"], "Gutschein für Nützlinge 10 m²")
        self.assertIsNone(products[0]["price_eur"])
        self.assertEqual(products[0]["unit_info"], "12 g")
        self.assertEqual(
            products[0]["image_url"],
            "https://www.bellaflora.at/content/files/42/gutschein.webp",
        )
        self.assertEqual(products[1]["price_eur"], 19.99)
        self.assertEqual(
            products[1]["product_url"],
            "https://www.bellaflora.at/pflanzen/nuetzlinge-set",
        )

    def test_parse_samenmaier_json(self) -> None:
        products = parse_samenmaier(SAMENMAIER_PAYLOAD, "samen")
        self.assertEqual(len(products), 2)
        first = products[0]
        self.assertEqual(first["title"], "BIO Tagetes Ehrenlegion")
        self.assertEqual(first["shop_name"], "samen-maier.at")
        self.assertEqual(first["price_eur"], 4.29)
        self.assertEqual(first["unit_info"], "0,25 g")
        self.assertEqual(
            first["image_url"],
            "https://www.samen-maier.at/wp-content/uploads/tagetes-400x400.jpg",
        )
        self.assertTrue(first["in_stock"])
        self.assertFalse(products[1]["in_stock"])


class FetchAndScrapeTests(unittest.TestCase):
    def test_scrape_shop_success_and_affiliate(self) -> None:
        client = FakeClient(
            {
                "https://shop.garten-bienen.at/robots.txt": FakeResponse(
                    200, "User-agent: *\nDisallow: /secret\n"
                ),
                "https://shop.garten-bienen.at/store-search-result.php": FakeResponse(
                    200, GARTENBIENEN_HTML
                ),
            }
        )
        fetcher = Fetcher(client=client, delay=0)
        with patch.dict(
            os.environ, {"GARTENBIENEN_AFF_PARAM": "ref=test"}, clear=True
        ):
            outcome = scrape_shop("garten-bienen.at", "nematoden", fetcher=fetcher)
        self.assertEqual(outcome.status, "ok")
        self.assertEqual(len(outcome.products), 2)
        self.assertTrue(outcome.products[0]["affiliate_url"].endswith("?ref=test"))
        self.assertIn("keywords=nematoden", client.urls[-1])

    def test_robots_disallow_is_reported_without_page_request(self) -> None:
        client = FakeClient(
            {
                "https://www.gartenwelt.at/robots.txt": FakeResponse(
                    200, "User-agent: *\nDisallow: /suche\n"
                ),
                "https://www.gartenwelt.at/suche": FakeResponse(200, GARTENWELT_HTML),
            }
        )
        fetcher = Fetcher(client=client, delay=0)
        outcome = scrape_shop("gartenwelt.at", "nematoden", fetcher=fetcher)
        self.assertEqual(outcome.status, "blocked")
        self.assertIn("robots.txt", outcome.message)
        self.assertEqual(outcome.products, [])
        self.assertFalse(
            any("suche?q=" in url for url in client.urls),
            client.urls,
        )

    def test_empty_and_js_required_pages_are_reported(self) -> None:
        empty_client = FakeClient(
            {
                "https://www.bellaflora.at/robots.txt": FakeResponse(200, ""),
                "https://www.bellaflora.at/suchergebnis": FakeResponse(
                    200, '<div gs-totalItems="0"></div>'
                ),
            }
        )
        outcome = scrape_shop(
            "bellaflora.at",
            "nematoden",
            fetcher=Fetcher(client=empty_client, delay=0),
        )
        self.assertEqual(outcome.status, "empty")

        js_client = FakeClient(
            {
                "https://www.gartenwelt.at/robots.txt": FakeResponse(200, ""),
                "https://www.gartenwelt.at/suche": FakeResponse(
                    200, '<div id="app">Lade...</div><script>new gsAjax();</script>'
                ),
            }
        )
        outcome = scrape_shop(
            "gartenwelt.at",
            "nematoden",
            fetcher=Fetcher(client=js_client, delay=0),
        )
        self.assertEqual(outcome.status, "js_required")

    def test_scrape_samenmaier_json_endpoint(self) -> None:
        client = FakeClient(
            {
                "https://www.samen-maier.at/robots.txt": FakeResponse(
                    200,
                    "User-agent: *\nDisallow: /?s=\nCrawl-delay: 10\n",
                ),
                "https://www.samen-maier.at/wp-json/wc/store/v1/products": FakeResponse(
                    200, "", payload=SAMENMAIER_PAYLOAD
                ),
            }
        )
        outcome = scrape_shop(
            "samen-maier.at",
            "samen",
            fetcher=Fetcher(client=client, delay=0),
        )
        self.assertEqual(outcome.status, "ok")
        self.assertEqual(len(outcome.products), 2)
        self.assertIn("search=samen", client.urls[-1])


class ProductSelectionTests(unittest.TestCase):
    def setUp(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.db_path = Path(self._tmp.name) / "test.db"
        init_db(self.db_path)

    def tearDown(self) -> None:
        self._tmp.cleanup()

    def _seed(self) -> None:
        upsert_products(
            [
                {
                    "category": "nematoden",
                    "title": "AT Nematoden günstig",
                    "shop_name": "gartenwelt.at",
                    "price_eur": 19.99,
                    "product_url": "https://www.gartenwelt.at/guenstig",
                    "in_stock": True,
                },
                {
                    "category": "nematoden",
                    "title": "AT billig aber ausverkauft",
                    "shop_name": "garten-bienen.at",
                    "price_eur": 5.0,
                    "product_url": "https://shop.garten-bienen.at/ausverkauft",
                    "in_stock": False,
                },
                {
                    "category": "nematoden",
                    "title": "AT ohne Preis",
                    "shop_name": "bellaflora.at",
                    "price_eur": None,
                    "product_url": "https://www.bellaflora.at/ohne-preis",
                    "in_stock": True,
                },
                {
                    "category": "nematoden",
                    "title": "Amazon teuer",
                    "shop_name": "amazon.at",
                    "price_eur": 25.0,
                    "product_url": "https://www.amazon.at/dp/B2",
                    "in_stock": True,
                },
                {
                    "category": "nematoden",
                    "title": "Amazon günstig",
                    "shop_name": "amazon.at",
                    "price_eur": 21.0,
                    "product_url": "https://www.amazon.at/dp/B1",
                    "in_stock": True,
                },
            ],
            db_path=self.db_path,
        )

    def test_best_products_prefers_cheapest_austrian_and_amazon_second(self) -> None:
        self._seed()
        with patch.dict(
            os.environ,
            {
                "GARTENWELT_AFF_PARAM": "ref=at",
                "AMAZON_AFF_TAG": "leaflove-21",
            },
            clear=True,
        ):
            best = get_best_products("nematoden", db_path=self.db_path)
        self.assertEqual(len(best), 2)
        self.assertEqual(best[0]["title"], "AT Nematoden günstig")
        self.assertEqual(best[0]["affiliate_url"], "https://www.gartenwelt.at/guenstig?ref=at")
        self.assertEqual(best[1]["title"], "Amazon günstig")
        self.assertEqual(
            best[1]["affiliate_url"],
            "https://www.amazon.at/dp/B1?tag=leaflove-21",
        )

        only_primary = get_best_products(
            "nematoden", show_amazon_option=False, db_path=self.db_path
        )
        self.assertEqual(len(only_primary), 1)
        self.assertEqual(only_primary[0]["title"], "AT Nematoden günstig")

    def test_amazon_is_primary_fallback_when_no_austrian_available(self) -> None:
        upsert_products(
            [
                {
                    "category": "gelbtafeln",
                    "title": "Amazon Gelbtafeln",
                    "shop_name": "amazon.at",
                    "price_eur": 12.5,
                    "product_url": "https://www.amazon.at/dp/gelb",
                    "in_stock": True,
                }
            ],
            db_path=self.db_path,
        )
        best = get_best_products("gelbtafeln", db_path=self.db_path)
        self.assertEqual(len(best), 1)
        self.assertEqual(best[0]["shop_name"], "amazon.at")
        self.assertEqual(get_best_products("raubmilben", db_path=self.db_path), [])

    def test_sync_fallback_products_from_json_and_paapi_style_list(self) -> None:
        fallback_path = Path(self._tmp.name) / "fallback_products.json"
        fallback_path.write_text(
            json.dumps(
                [
                    {
                        "category": "substrat",
                        "title": "Amazon Substrat",
                        "shop_name": "amazon.at",
                        "price_eur": 14.99,
                        "unit_info": "10 l",
                        "product_url": "https://www.amazon.at/dp/substrat",
                        "in_stock": True,
                    }
                ]
            ),
            encoding="utf-8",
        )
        self.assertEqual(len(load_fallback_products(fallback_path)), 1)
        with patch.dict(os.environ, {"AMAZON_AFF_TAG": "tag-1"}, clear=True):
            count = sync_fallback_products(
                fallback_path, db_path=self.db_path
            )
        self.assertEqual(count, 1)
        rows = list_products(category="substrat", db_path=self.db_path)
        self.assertEqual(rows[0]["is_austrian"], 0)
        self.assertEqual(rows[0]["affiliate_url"], "https://www.amazon.at/dp/substrat?tag=tag-1")

        count = sync_fallback_products(
            products=[
                {
                    "category": "duenger",
                    "title": "PA-API Dünger",
                    "shop_name": "amazon.at",
                    "price_eur": 9.99,
                    "product_url": "https://www.amazon.at/dp/duenger",
                    "in_stock": True,
                }
            ],
            db_path=self.db_path,
        )
        self.assertEqual(count, 1)
        self.assertEqual(
            list_products(category="duenger", db_path=self.db_path)[0]["title"],
            "PA-API Dünger",
        )

    def test_scrape_category_saves_products(self) -> None:
        client = FakeClient(
            {
                "https://shop.garten-bienen.at/robots.txt": FakeResponse(200, ""),
                "https://shop.garten-bienen.at/store-search-result.php": FakeResponse(
                    200, GARTENBIENEN_HTML
                ),
                "https://www.gartenwelt.at/robots.txt": FakeResponse(200, ""),
                "https://www.gartenwelt.at/suche": FakeResponse(200, GARTENWELT_HTML),
                "https://www.bellaflora.at/robots.txt": FakeResponse(200, ""),
                "https://www.bellaflora.at/suchergebnis": FakeResponse(
                    200, BELLAFLORA_HTML
                ),
                "https://www.samen-maier.at/robots.txt": FakeResponse(200, ""),
                "https://www.samen-maier.at/wp-json/wc/store/v1/products": FakeResponse(
                    200, "", payload=SAMENMAIER_PAYLOAD
                ),
            }
        )
        fetcher = Fetcher(client=client, delay=0, sleeper=lambda _: None)
        outcomes = scrape_category(
            "nematoden",
            db_path=self.db_path,
            fetcher=fetcher,
            save=True,
        )
        self.assertEqual([o.status for o in outcomes], ["ok", "ok", "ok", "ok"])
        self.assertEqual(len(list_products(category="nematoden", db_path=self.db_path)), 8)
        self.assertTrue(
            any("store-search-result.php" in url for url in client.urls)
        )
        self.assertTrue(any("suche?q=" in url for url in client.urls))
        self.assertTrue(any("suchergebnis?" in url for url in client.urls))
        self.assertTrue(any("wp-json/wc/store/v1/products" in url for url in client.urls))


if __name__ == "__main__":
    unittest.main()
