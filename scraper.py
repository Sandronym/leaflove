"""Product scraper and affiliate helpers for PlantBuddy.

Scrapes Austrian garden shops for a small set of plant-care categories,
respects robots.txt, keeps a polite delay between requests and stores
normalized products in SQLite. Amazon is never scraped; optional fallback
products come from ``fallback_products.json`` (or from the official PA-API,
which can feed the same product dictionaries into ``sync_fallback_products``).
"""

from __future__ import annotations

import argparse
import json
import os
import re
import time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Callable
from urllib.parse import parse_qsl, quote, urlencode, urljoin, urlsplit, urlunsplit
from urllib.robotparser import RobotFileParser

import httpx
from bs4 import BeautifulSoup
from dotenv import load_dotenv

from products import is_relevant, select_products
from db import (
    DEFAULT_DB_PATH,
    PRODUCT_CATEGORIES,
    PRODUCT_SHOPS,
    init_db,
    list_products,
    upsert_products,
)

PROJECT_ROOT = Path(__file__).resolve().parent
FALLBACK_PRODUCTS_PATH = PROJECT_ROOT / "fallback_products.json"
APP_PRODUCTS_ASSET_PATH = (
    PROJECT_ROOT / "app" / "src" / "main" / "assets" / "products.json"
)

USER_AGENT = (
    "PlantBuddyBot/0.1 (LeafLover plant-care app; "
    "+https://github.com/Sandronym/leaflove)"
)
USER_AGENT_TOKEN = "PlantBuddyBot"
REQUEST_TIMEOUT_SECONDS = 20.0
REQUEST_DELAY_SECONDS = 2.0
AUSTRIAN_SHOPS = (
    "garten-bienen.at",
    "samen-maier.at",
    "gartenwelt.at",
    "bellaflora.at",
)

# Query wording can differ slightly from the category key.
CATEGORY_QUERIES = {
    "nematoden": "nematoden",
    "gelbtafeln": "gelbtafeln",
    "raubmilben": "raubmilben",
    "substrat": "substrat",
    "duenger": "dünger",
    "samen": "samen",
    "pflanzen": "zimmerpflanze",
}

GARTENBIENEN_BASE_URL = "https://shop.garten-bienen.at/"
GARTENBIENEN_SEARCH_URL = (
    "https://shop.garten-bienen.at/store-search-result.php?keywords={query}"
)
SAMENMAIER_BASE_URL = "https://www.samen-maier.at/"
SAMENMAIER_PRODUCTS_API = (
    "https://www.samen-maier.at/wp-json/wc/store/v1/products"
    "?search={query}&per_page=20"
)
GARTENWELT_BASE_URL = "https://www.gartenwelt.at/"
GARTENWELT_SEARCH_URL = "https://www.gartenwelt.at/suche?q={query}"
BELLAFLORA_BASE_URL = "https://www.bellaflora.at/"
BELLAFLORA_SEARCH_URL = (
    "https://www.bellaflora.at/suchergebnis"
    "?q={query}&redirect=true&type=Article,Page,Report"
)

AFFILIATE_PARAM_ENV = {
    "garten-bienen.at": "GARTENBIENEN_AFF_PARAM",
    "samen-maier.at": "SAMENMAIER_AFF_PARAM",
    "gartenwelt.at": "GARTENWELT_AFF_PARAM",
    "bellaflora.at": "BELLAFLORA_AFF_PARAM",
    "amazon.at": "AMAZON_AFF_TAG",
}
AFFILIATE_TEMPLATE_ENV = {
    "garten-bienen.at": "GARTENBIENEN_AFF_URL_TEMPLATE",
    "samen-maier.at": "SAMENMAIER_AFF_URL_TEMPLATE",
    "gartenwelt.at": "GARTENWELT_AFF_URL_TEMPLATE",
    "bellaflora.at": "BELLAFLORA_AFF_URL_TEMPLATE",
    "amazon.at": "AMAZON_AFF_URL_TEMPLATE",
}


class RobotsDisallowedError(RuntimeError):
    """Raised when robots.txt forbids a request."""


@dataclass
class ScrapeOutcome:
    shop_name: str
    category: str
    status: str  # ok, empty, blocked, js_required, error
    products: list[dict[str, Any]] = field(default_factory=list)
    message: str = ""


def _clean_text(value: Any) -> str:
    if value is None:
        return ""
    return re.sub(r"\s+", " ", str(value)).strip()


def parse_price_eur(value: Any) -> float | None:
    """Parse German or English price text into euros, or None if unknown."""
    if value is None or isinstance(value, bool):
        return None
    if isinstance(value, (int, float)):
        price = float(value)
        return round(price, 2) if price >= 0 else None
    text = _clean_text(value).replace("\xa0", " ")
    if text in {"", "--", "-"}:
        return None
    match = re.search(
        r"\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+\.\d{1,2}|\d+(?:,\d{1,2})?",
        text,
    )
    if not match:
        return None
    number = match.group(0)
    if re.fullmatch(r"\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?", number):
        number = number.replace(".", "").replace(",", ".")
    elif "," in number:
        number = number.replace(",", ".")
    try:
        price = float(number)
    except ValueError:
        return None
    return round(price, 2) if price >= 0 else None


def _absolute_url(base: str, href: str | None) -> str:
    if not href:
        return ""
    return urljoin(base, href.strip())


def _tile_text(tile: Any) -> str:
    return _clean_text(tile.get_text(" ", strip=True)).casefold()


def _extract_image_url(tile: Any, base_url: str) -> str | None:
    """Pick the first non-placeholder product image URL inside a shop tile."""
    for img in tile.select("img"):
        for attr in ("data-src", "data-lazy-src", "src", "data-original"):
            raw = img.get(attr)
            if not raw:
                continue
            cleaned = str(raw).strip()
            lowered = cleaned.casefold()
            if (
                not cleaned
                or lowered.startswith("data:")
                or "placeholder" in lowered
                or "spacer" in lowered
                or "spinner" in lowered
            ):
                continue
            url = _absolute_url(base_url, cleaned)
            if url.startswith(("http://", "https://")):
                return url
        srcset = img.get("srcset") or img.get("data-srcset")
        if srcset:
            first = str(srcset).split(",")[0].strip().split()[0]
            if first and not first.casefold().startswith("data:"):
                url = _absolute_url(base_url, first)
                if url.startswith(("http://", "https://")):
                    return url
    return None


def _samenmaier_image(item: dict[str, Any]) -> str | None:
    images = item.get("images")
    if not isinstance(images, list):
        return None
    for entry in images:
        if not isinstance(entry, dict):
            continue
        raw = entry.get("thumbnail") or entry.get("src")
        if raw:
            url = _absolute_url(SAMENMAIER_BASE_URL, str(raw))
            if url.startswith(("http://", "https://")):
                return url
    return None


# ---------------------------------------------------------------------------
# Affiliate URLs
# ---------------------------------------------------------------------------


def apply_affiliate_tag(url: str, shop_name: str) -> str:
    """Apply the shop's configured affiliate template or query parameter.

    ``*_AFF_URL_TEMPLATE`` (with ``{url}`` placeholder) wins over query
    parameters. For shops, ``*_AFF_PARAM`` may contain one or more query
    pairs (e.g. ``ref=abc&source=leaflove``) or a bare value (-> ``ref=...``).
    Amazon uses ``AMAZON_AFF_TAG`` (appended as ``tag``).
    """
    if not isinstance(url, str) or not url.strip():
        return url
    template_name = AFFILIATE_TEMPLATE_ENV.get(shop_name)
    if template_name:
        template = os.getenv(template_name, "").strip()
        if template and "{url}" in template:
            return template.replace("{url}", quote(url, safe=""))
    env_name = AFFILIATE_PARAM_ENV.get(shop_name)
    if not env_name:
        return url
    raw = os.getenv(env_name, "").strip().lstrip("?&")
    if not raw:
        return url
    if shop_name == "amazon.at":
        pairs = [("tag", raw)]
    else:
        pairs = parse_qsl(raw, keep_blank_values=False)
        if not pairs and "=" not in raw:
            pairs = [("ref", raw)]
    if not pairs:
        return url

    parts = urlsplit(url)
    new_keys = {key for key, _ in pairs}
    existing = [
        (key, value)
        for key, value in parse_qsl(parts.query, keep_blank_values=True)
        if key not in new_keys
    ]
    query = urlencode(existing + pairs)
    return urlunsplit(
        (parts.scheme, parts.netloc, parts.path, query, parts.fragment)
    )


def _with_affiliate(product: dict[str, Any]) -> dict[str, Any]:
    enriched = dict(product)
    enriched["affiliate_url"] = apply_affiliate_tag(
        str(enriched.get("product_url") or ""),
        str(enriched.get("shop_name") or ""),
    )
    return enriched


# ---------------------------------------------------------------------------
# HTTP fetcher with robots.txt and polite delay
# ---------------------------------------------------------------------------


class Fetcher:
    """Small httpx wrapper that enforces robots.txt and request spacing."""

    def __init__(
        self,
        *,
        client: Any | None = None,
        delay: float = REQUEST_DELAY_SECONDS,
        timeout: float = REQUEST_TIMEOUT_SECONDS,
        user_agent: str = USER_AGENT,
        sleeper: Callable[[float], None] = time.sleep,
        clock: Callable[[], float] = time.monotonic,
    ) -> None:
        self._owns_client = client is None
        self.client = client or httpx.Client(
            headers={"User-Agent": user_agent},
            follow_redirects=True,
            timeout=timeout,
        )
        self.delay = delay
        self.sleeper = sleeper
        self.clock = clock
        self._last_request: float | None = None
        self._robots: dict[str, RobotFileParser | bool] = {}

    def close(self) -> None:
        if self._owns_client:
            self.client.close()

    def __enter__(self) -> "Fetcher":
        return self

    def __exit__(self, *_: Any) -> None:
        self.close()

    def _wait(self) -> None:
        if self._last_request is not None and self.delay > 0:
            remaining = self.delay - (self.clock() - self._last_request)
            if remaining > 0:
                self.sleeper(remaining)
        self._last_request = self.clock()

    def _request(self, url: str, **kwargs: Any) -> Any:
        self._wait()
        return self.client.get(url, **kwargs)

    def _robots_parser(self, url: str) -> RobotFileParser | bool:
        parts = urlsplit(url)
        origin = f"{parts.scheme}://{parts.netloc}"
        if origin in self._robots:
            return self._robots[origin]
        robots_url = f"{origin}/robots.txt"
        try:
            response = self._request(robots_url)
        except Exception:
            self._robots[origin] = False
            return False
        if response.status_code == 404:
            parser = RobotFileParser()
            parser.parse([])
            self._robots[origin] = parser
            return parser
        if response.status_code >= 400:
            self._robots[origin] = False
            return False
        parser = RobotFileParser()
        parser.parse((response.text or "").splitlines())
        self._robots[origin] = parser
        return parser

    def is_allowed(self, url: str) -> bool:
        parser = self._robots_parser(url)
        if parser is False:
            return False
        assert isinstance(parser, RobotFileParser)
        return parser.can_fetch(USER_AGENT_TOKEN, url)

    def get(self, url: str, **kwargs: Any) -> Any:
        if not self.is_allowed(url):
            raise RobotsDisallowedError(url)
        return self._request(url, **kwargs)


# ---------------------------------------------------------------------------
# Shop parsers
# ---------------------------------------------------------------------------


def parse_gartenbienen(html: str, category: str) -> list[dict[str, Any]]:
    soup = BeautifulSoup(html, "html.parser")
    products: list[dict[str, Any]] = []
    for tile in soup.select("div.product"):
        title_tag = tile.select_one(".xo-card-title, .card-title")
        link_tag = (
            tile.select_one("a.xo-product-image[href]")
            or tile.select_one("a[href*='.html']")
        )
        href = link_tag.get("href") if link_tag else None
        title = _clean_text(title_tag.get_text(" ", strip=True)) if title_tag else ""
        if not title and link_tag:
            title = _clean_text(link_tag.get("title"))
        if not title or not href:
            continue
        price_tag = tile.select_one('[data-xo-po-part="price"]')
        price = parse_price_eur(price_tag.get_text(" ", strip=True) if price_tag else None)
        unit_tag = tile.select_one(".priceunit")
        unit_info = _clean_text(unit_tag.get_text(" ", strip=True)).lstrip("/").strip()
        tile_lower = _tile_text(tile)
        in_stock = not any(
            marker in tile_lower
            for marker in ("nicht verfügbar", "ausverkauft", "vorbestellbar")
        )
        products.append(
            {
                "category": category,
                "title": title,
                "shop_name": "garten-bienen.at",
                "is_austrian": True,
                "price_eur": price,
                "unit_info": unit_info or None,
                "product_url": _absolute_url(GARTENBIENEN_BASE_URL, href),
                "image_url": _extract_image_url(tile, GARTENBIENEN_BASE_URL),
                "in_stock": in_stock,
            }
        )
    return products


def parse_gartenwelt(html: str, category: str) -> list[dict[str, Any]]:
    soup = BeautifulSoup(html, "html.parser")
    products: list[dict[str, Any]] = []
    for tile in soup.select(".searchpanelitem2.isPanelFor-Artikel"):
        link_tag = (
            tile.select_one("a#link-to-article[href]")
            or tile.select_one("figure a[href]")
            or tile.select_one("a[href]")
        )
        href = link_tag.get("href") if link_tag else None
        title_tag = tile.select_one(".h4")
        title = _clean_text(title_tag.get_text(" ", strip=True)) if title_tag else ""
        if not title and link_tag:
            title = _clean_text(link_tag.get("title"))
        if not title or not href:
            continue
        price_tag = tile.select_one(".price")
        price = parse_price_eur(price_tag.get_text(" ", strip=True) if price_tag else None)
        unit_tag = tile.select_one(".stkInfo") or tile.select_one("p.text-center")
        unit_info = _clean_text(unit_tag.get_text(" ", strip=True)) if unit_tag else ""
        stock_tag = tile.select_one(".availableArea .txt")
        stock_text = _clean_text(stock_tag.get_text(" ", strip=True)).casefold() if stock_tag else ""
        if stock_text:
            in_stock = "lieferbar" in stock_text and "nicht lieferbar" not in stock_text
        else:
            in_stock = True
        products.append(
            {
                "category": category,
                "title": title,
                "shop_name": "gartenwelt.at",
                "is_austrian": True,
                "price_eur": price,
                "unit_info": unit_info or None,
                "product_url": _absolute_url(GARTENWELT_BASE_URL, href),
                "image_url": _extract_image_url(tile, GARTENWELT_BASE_URL),
                "in_stock": in_stock,
            }
        )
    return products


def _bellaflora_price(tile: Any) -> float | None:
    value_tag = tile.select_one(".pricevalue")
    cent_tag = tile.select_one(".priceCent")
    value = _clean_text(value_tag.get_text(" ", strip=True)) if value_tag else ""
    cent = _clean_text(cent_tag.get_text(" ", strip=True)) if cent_tag else ""
    combined = f"{value}{cent}".replace(" ", "")
    if re.search(r"\d", combined):
        return parse_price_eur(combined)
    price_tag = tile.select_one(".price")
    if price_tag:
        return parse_price_eur(price_tag.get_text(" ", strip=True))
    return None


def parse_bellaflora(html: str, category: str) -> list[dict[str, Any]]:
    soup = BeautifulSoup(html, "html.parser")
    products: list[dict[str, Any]] = []
    for tile in soup.select(".searchpanelitem"):
        link_tag = tile.select_one(".item-box a[href]")
        href = link_tag.get("href") if link_tag else None
        title_tag = tile.select_one("p.center")
        title = _clean_text(title_tag.get_text(" ", strip=True)) if title_tag else ""
        if not title and link_tag:
            title = _clean_text(link_tag.get("title"))
        if not title or not href:
            continue
        unit_tag = tile.select_one(".infoText")
        unit_info = _clean_text(unit_tag.get_text(" ", strip=True)) if unit_tag else ""
        products.append(
            {
                "category": category,
                "title": title,
                "shop_name": "bellaflora.at",
                "is_austrian": True,
                "price_eur": _bellaflora_price(tile),
                "unit_info": unit_info or None,
                "product_url": _absolute_url(BELLAFLORA_BASE_URL, href),
                "image_url": _extract_image_url(tile, BELLAFLORA_BASE_URL),
                "in_stock": True,
            }
        )
    return products


def _samenmaier_price(prices: Any, price_html: Any) -> float | None:
    if isinstance(prices, dict):
        currency = prices.get("currency_code")
        if currency and currency != "EUR":
            return None
        raw_price = prices.get("price")
        if raw_price not in (None, ""):
            try:
                minor_unit = int(prices.get("currency_minor_unit", 2))
                return round(int(str(raw_price)) / (10**minor_unit), 2)
            except (TypeError, ValueError):
                pass
    if price_html:
        plain = BeautifulSoup(str(price_html), "html.parser").get_text(" ", strip=True)
        return parse_price_eur(plain)
    return None


def _samenmaier_unit(item: dict[str, Any]) -> str | None:
    for field_name in ("short_description", "description"):
        html = item.get(field_name)
        if not html:
            continue
        plain = BeautifulSoup(str(html), "html.parser").get_text(" ", strip=True)
        match = re.search(
            r"Inhalt:\s*([0-9.,]+\s*[A-Za-zÄÖÜäöüß]+)", plain, re.IGNORECASE
        )
        if match:
            return _clean_text(match.group(1))
    return None


def parse_samenmaier(
    payload: Any, category: str
) -> list[dict[str, Any]]:
    if not isinstance(payload, list):
        return []
    products: list[dict[str, Any]] = []
    for item in payload:
        if not isinstance(item, dict):
            continue
        title = _clean_text(item.get("name"))
        href = item.get("permalink") or item.get("link")
        if not title or not href:
            continue
        in_stock = bool(item.get("is_in_stock", True)) and not bool(
            item.get("is_on_backorder", False)
        )
        products.append(
            {
                "category": category,
                "title": title,
                "shop_name": "samen-maier.at",
                "is_austrian": True,
                "price_eur": _samenmaier_price(
                    item.get("prices"), item.get("price_html")
                ),
                "unit_info": _samenmaier_unit(item),
                "product_url": _absolute_url(SAMENMAIER_BASE_URL, str(href)),
                "image_url": _samenmaier_image(item),
                "in_stock": in_stock,
            }
        )
    return products


# ---------------------------------------------------------------------------
# Scraping orchestration
# ---------------------------------------------------------------------------


def _js_or_empty_message(html: str) -> tuple[str, str]:
    text = html.casefold()
    if any(
        marker in text
        for marker in (
            'gs-totalitems="0"',
            "hat 0 ergebnisse",
            "keine treffer",
            "0 produkte",
        )
    ):
        return "empty", "Keine Treffer"
    if any(
        marker in text
        for marker in ("gsajax", "singlepage", "__next_data__", "window.__")
    ):
        return (
            "js_required",
            "Seite liefert Produkte offenbar nur per JavaScript",
        )
    return "empty", "Keine Produkte im statischen HTML gefunden"


def _scrape_html_shop(
    fetcher: Fetcher,
    *,
    shop_name: str,
    category: str,
    url: str,
    parser: Callable[[str, str], list[dict[str, Any]]],
) -> ScrapeOutcome:
    try:
        response = fetcher.get(url)
    except RobotsDisallowedError:
        return ScrapeOutcome(
            shop_name,
            category,
            "blocked",
            message="Von robots.txt ausgeschlossen",
        )
    except httpx.HTTPError as exc:
        return ScrapeOutcome(
            shop_name,
            category,
            "error",
            message=f"Netzwerkfehler: {exc}",
        )
    if response.status_code in (401, 403, 429):
        return ScrapeOutcome(
            shop_name,
            category,
            "blocked",
            message=f"Zugriff blockiert (HTTP {response.status_code})",
        )
    if response.status_code >= 400:
        return ScrapeOutcome(
            shop_name,
            category,
            "error",
            message=f"HTTP {response.status_code}",
        )
    html = response.text or ""
    products = parser(html, category)
    if products:
        return ScrapeOutcome(
            shop_name,
            category,
            "ok",
            products=products,
            message=f"{len(products)} Produkte gefunden",
        )
    status, message = _js_or_empty_message(html)
    return ScrapeOutcome(shop_name, category, status, message=message)


def _scrape_samenmaier(
    fetcher: Fetcher, category: str, query: str
) -> ScrapeOutcome:
    shop_name = "samen-maier.at"
    url = SAMENMAIER_PRODUCTS_API.format(query=quote(query, safe=""))
    try:
        response = fetcher.get(url)
    except RobotsDisallowedError:
        return ScrapeOutcome(
            shop_name,
            category,
            "blocked",
            message="Von robots.txt ausgeschlossen",
        )
    except httpx.HTTPError as exc:
        return ScrapeOutcome(
            shop_name,
            category,
            "error",
            message=f"Netzwerkfehler: {exc}",
        )
    if response.status_code in (401, 403, 429):
        return ScrapeOutcome(
            shop_name,
            category,
            "blocked",
            message=f"Zugriff blockiert (HTTP {response.status_code})",
        )
    if response.status_code >= 400:
        return ScrapeOutcome(
            shop_name,
            category,
            "error",
            message=f"HTTP {response.status_code}",
        )
    try:
        payload = response.json()
    except (ValueError, json.JSONDecodeError):
        return ScrapeOutcome(
            shop_name,
            category,
            "js_required",
            message="Antwort war kein JSON (evtl. blockiert oder JavaScript)",
        )
    products = parse_samenmaier(payload, category)
    if products:
        return ScrapeOutcome(
            shop_name,
            category,
            "ok",
            products=products,
            message=f"{len(products)} Produkte gefunden",
        )
    return ScrapeOutcome(shop_name, category, "empty", message="Keine Treffer")


def scrape_shop(
    shop_name: str, category: str, *, fetcher: Fetcher
) -> ScrapeOutcome:
    if category not in PRODUCT_CATEGORIES:
        raise ValueError(f"Unknown category: {category}")
    if shop_name not in PRODUCT_SHOPS:
        raise ValueError(f"Unknown shop: {shop_name}")
    query = CATEGORY_QUERIES[category]
    encoded = quote(query, safe="")
    if shop_name == "garten-bienen.at":
        outcome = _scrape_html_shop(
            fetcher,
            shop_name=shop_name,
            category=category,
            url=GARTENBIENEN_SEARCH_URL.format(query=encoded),
            parser=parse_gartenbienen,
        )
    elif shop_name == "samen-maier.at":
        outcome = _scrape_samenmaier(fetcher, category, query)
    elif shop_name == "gartenwelt.at":
        outcome = _scrape_html_shop(
            fetcher,
            shop_name=shop_name,
            category=category,
            url=GARTENWELT_SEARCH_URL.format(query=encoded),
            parser=parse_gartenwelt,
        )
    elif shop_name == "bellaflora.at":
        outcome = _scrape_html_shop(
            fetcher,
            shop_name=shop_name,
            category=category,
            url=BELLAFLORA_SEARCH_URL.format(query=encoded),
            parser=parse_bellaflora,
        )
    else:  # pragma: no cover - guarded by PRODUCT_SHOPS/Amazon check
        raise ValueError("Amazon is never scraped")
    outcome.products = [_with_affiliate(p) for p in outcome.products]
    return outcome


def scrape_category(
    category: str,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    fetcher: Fetcher | None = None,
    save: bool = True,
    shops: tuple[str, ...] = AUSTRIAN_SHOPS,
) -> list[ScrapeOutcome]:
    if category not in PRODUCT_CATEGORIES:
        allowed = ", ".join(PRODUCT_CATEGORIES)
        raise ValueError(f"category must be one of: {allowed}")
    owns_fetcher = fetcher is None
    active = fetcher or Fetcher()
    try:
        outcomes = [
            scrape_shop(shop, category, fetcher=active) for shop in shops
        ]
    finally:
        if owns_fetcher:
            active.close()
    if save:
        products = [
            product for outcome in outcomes for product in outcome.products
        ]
        if products:
            upsert_products(products, db_path=db_path)
    return outcomes


def scrape_all(
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
    fetcher: Fetcher | None = None,
    save: bool = True,
) -> list[ScrapeOutcome]:
    owns_fetcher = fetcher is None
    active = fetcher or Fetcher()
    try:
        outcomes: list[ScrapeOutcome] = []
        for category in PRODUCT_CATEGORIES:
            outcomes.extend(
                scrape_category(
                    category,
                    db_path=db_path,
                    fetcher=active,
                    save=False,
                )
            )
    finally:
        if owns_fetcher:
            active.close()
    if save:
        products = [
            product for outcome in outcomes for product in outcome.products
        ]
        if products:
            upsert_products(products, db_path=db_path)
    return outcomes


# ---------------------------------------------------------------------------
# Amazon fallback and recommendation selection
# ---------------------------------------------------------------------------


def load_fallback_products(
    path: str | Path = FALLBACK_PRODUCTS_PATH,
) -> list[dict[str, Any]]:
    file_path = Path(path)
    if not file_path.exists():
        return []
    data = json.loads(file_path.read_text(encoding="utf-8"))
    if isinstance(data, dict):
        data = data.get("products", [])
    if not isinstance(data, list):
        raise ValueError("fallback_products.json must contain a JSON list")
    return [dict(item) for item in data if isinstance(item, dict)]


def sync_fallback_products(
    path: str | Path = FALLBACK_PRODUCTS_PATH,
    *,
    products: list[dict[str, Any]] | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Store Amazon fallback products from JSON or an official PA-API feed."""
    items = (
        [dict(item) for item in products]
        if products is not None
        else load_fallback_products(path)
    )
    prepared: list[dict[str, Any]] = []
    for item in items:
        item.setdefault("shop_name", "amazon.at")
        item["affiliate_url"] = apply_affiliate_tag(
            str(item.get("product_url") or ""), str(item["shop_name"])
        )
        prepared.append(item)
    return upsert_products(prepared, db_path=db_path)


def get_best_products(
    category: str,
    show_amazon_option: bool = True,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Return primary and optional second (Amazon) product button.

    Primary is the cheapest available Austrian product with a known price,
    otherwise the cheapest available Amazon fallback. If the primary is
    Austrian and ``show_amazon_option`` is true, the cheapest available
    Amazon product is returned as a second button.
    """
    if category not in PRODUCT_CATEGORIES:
        allowed = ", ".join(PRODUCT_CATEGORIES)
        raise ValueError(f"category must be one of: {allowed}")
    rows = list_products(category=category, db_path=db_path)
    austrian = [
        row
        for row in rows
        if row["shop_name"] != "amazon.at"
        and row["is_austrian"]
        and row["in_stock"]
        and row["price_eur"] is not None
        and is_relevant(category, row["title"], row["price_eur"])
    ]
    amazon = [
        row
        for row in rows
        if row["shop_name"] == "amazon.at" and row["in_stock"]
    ]
    austrian.sort(key=lambda row: (row["price_eur"], row["id"]))
    amazon.sort(
        key=lambda row: (
            row["price_eur"] is None,
            row["price_eur"] if row["price_eur"] is not None else 0,
            row["id"],
        )
    )
    primary = austrian[0] if austrian else (amazon[0] if amazon else None)
    if primary is None:
        return []
    result = [_with_affiliate(primary)]
    if (
        primary["shop_name"] != "amazon.at"
        and show_amazon_option
        and amazon
    ):
        result.append(_with_affiliate(amazon[0]))
    return result


# ---------------------------------------------------------------------------
# CLI
# ---------------------------------------------------------------------------


def _print_outcomes(outcomes: list[ScrapeOutcome]) -> None:
    for outcome in outcomes:
        print(
            f"[{outcome.status}] {outcome.shop_name} / "
            f"{outcome.category}: {outcome.message}"
        )


def export_app_products(
    output_path: str | Path = APP_PRODUCTS_ASSET_PATH,
    *,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> int:
    """Write the curated product selection into the Android app's asset JSON."""
    items = select_products(db_path=db_path)
    target = Path(output_path)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(
        json.dumps(items, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    return len(items)


def main(argv: list[str] | None = None) -> int:
    load_dotenv(PROJECT_ROOT / ".env")
    parser = argparse.ArgumentParser(
        description="Scrape Austrian plant-care shops into SQLite and Android assets."
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument(
        "--category",
        choices=PRODUCT_CATEGORIES,
        help="Scrape one product category",
    )
    group.add_argument(
        "--all",
        action="store_true",
        help="Scrape all product categories",
    )
    group.add_argument(
        "--export-only",
        action="store_true",
        help="Export current SQLite products to app/src/main/assets/products.json without scraping",
    )
    parser.add_argument(
        "--no-export",
        action="store_true",
        help="Skip writing app/src/main/assets/products.json",
    )
    args = parser.parse_args(argv)
    init_db(DEFAULT_DB_PATH)
    if args.export_only:
        count = export_app_products(db_path=DEFAULT_DB_PATH)
        print(f"[export] {count} Produkte nach {APP_PRODUCTS_ASSET_PATH} geschrieben")
        return 0
    if args.all:
        outcomes = scrape_all(db_path=DEFAULT_DB_PATH)
        categories = list(PRODUCT_CATEGORIES)
    else:
        outcomes = scrape_category(args.category, db_path=DEFAULT_DB_PATH)
        categories = [args.category]
    fallback_count = sync_fallback_products(db_path=DEFAULT_DB_PATH)
    _print_outcomes(outcomes)
    if fallback_count:
        print(f"[fallback] {fallback_count} Amazon-Fallback-Produkte synchronisiert")
    for category in categories:
        best = get_best_products(category, db_path=DEFAULT_DB_PATH)
        if best:
            primary = best[0]
            print(
                f"Beste Empfehlung {category}: {primary['title']} "
                f"({primary['shop_name']}, {primary['price_eur']} EUR)"
            )
    if not args.no_export:
        count = export_app_products(db_path=DEFAULT_DB_PATH)
        print(f"[export] {count} Produkte nach {APP_PRODUCTS_ASSET_PATH} geschrieben")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
