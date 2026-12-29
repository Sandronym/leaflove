"""Selection of scraped products for PlantDoc, the Telegram bot and the app.

Shop searches return loosely related hits (leaflets, books, pet snacks), so
every consumer goes through ``select_products`` instead of the raw table.
"""

from __future__ import annotations

import re
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any

from db import DEFAULT_DB_PATH, PRODUCT_CATEGORIES, list_products

# Products a shop no longer lists are not refreshed and drop out after this.
MAX_PRODUCT_AGE = timedelta(days=14)
SCRAPE_INTERVAL = timedelta(hours=24)

_NEVER = re.compile(
    r"faltblatt|broschüre|produktkatalog|gutschein|bestellkarte|bestell-set|"
    r"wer knabbert|hühner|energieblock|dosiergerät|drucksprüher|schildkröte|"
    r"kompostwürmer|vogelmilbe|holzwolle|selber machen"
)
_REQUIRED = {
    "nematoden": re.compile(r"nemat|nema-|nemaplus|nemamax|trauermücken sorgenfrei"),
    "gelbtafeln": re.compile(r"tafel|sticker"),
    "raubmilben": re.compile(r"raubmilbe"),
    "substrat": re.compile(r"substrat|erde\b|\w*pon\b|neudohum|granulat"),
    "duenger": re.compile(
        r"dünge|hornspäne|kali\b|humus|schafwollpellets|nährstoff|agenasol|wurmtee"
    ),
}
_EXCLUDED = {
    "nematoden": re.compile(r"raubmilbe|falle|lockstoff"),
    # Shop searches for plants also return soil, fertiliser and leaflets.
    "pflanzen": re.compile(
        r"erde|substrat|dünge|\w*pon\b|keramik|würmchen|faltblatt|broschüre|katalog|"
        r"buch|ratgeber|superfood|\d\s*(?:ml|l|liter|kg)\b|tafel|wurmtee|"
        r"aktivator|verbesserer|organic-balance|perfect leaf|topdress|granulat|neudohum|-$"
    ),
    "samen": re.compile(r"dosierstift|wie man|pflanzen pro woche|erdbeeren$|klosterheilkunde|erde$"),
}
# Mostly garden use; indoor plants come first unless the user asks for these.
_OUTDOOR = re.compile(
    r"rasen|hecke|garten|rosen|rhodo|tomate|gemüse|beere|obst|baum|konifer|"
    r"lavendel|hochbeet|hortensie|walnuss|apfelwickler|engerling|ameisen|"
    r"maulwurfsgrille|dickmaulrüssler|wein|balkon|\b(?:5|10|20) kg|5-kg|10-kg"
)
_INDOOR = re.compile(
    r"trauermücken|für grünpflanzen|grünpflanzend|grünpflanzen-$|zimmerpflanze|"
    r"orchid|kakteen|hydro|lechuza|universal"
)
_DANGLING_END = re.compile(r"(?:\s*(?:-|&|\bund|\bfür))+$")
_FOLD = str.maketrans({"ä": "ae", "ö": "oe", "ü": "ue", "ß": "ss"})


def _fold(text: str) -> str:
    return text.casefold().translate(_FOLD)


def is_relevant(category: str, title: str, price_eur: float | None = None) -> bool:
    lowered = title.lower()
    if price_eur == 0 or _NEVER.search(lowered):
        return False
    required = _REQUIRED.get(category)
    if required is not None and not required.search(lowered):
        return False
    excluded = _EXCLUDED.get(category)
    return excluded is None or not excluded.search(lowered)


def _public(row: dict[str, Any]) -> dict[str, Any]:
    url = row.get("affiliate_url") or row["product_url"]
    return {
        "category": row["category"],
        # Some shops cut titles off mid-word ("Aussaat- und").
        "title": _DANGLING_END.sub("", row["title"]) or row["title"],
        "shop_name": row["shop_name"],
        "price_eur": row["price_eur"],
        "unit_info": row["unit_info"],
        "url": url,
        "image_url": row.get("image_url"),
        "is_affiliate": url != row["product_url"],
    }


def select_products(
    category: str | None = None,
    *,
    keywords: str = "",
    limit: int | None = None,
    now: datetime | None = None,
    db_path: str | Path = DEFAULT_DB_PATH,
) -> list[dict[str, Any]]:
    """Return available, relevant products; best match first per category."""
    cutoff = ((now or datetime.now(timezone.utc)) - MAX_PRODUCT_AGE).strftime(
        "%Y-%m-%dT%H:%M:%SZ"
    )
    words = [w for w in re.findall(r"\w+", _fold(keywords)) if len(w) > 2]

    def rank(row: dict[str, Any]) -> tuple[Any, ...]:
        title = _fold(row["title"])
        return (
            PRODUCT_CATEGORIES.index(row["category"]),
            -sum(word in title for word in words),
            bool(_OUTDOOR.search(row["title"].lower())),
            not _INDOOR.search(row["title"].lower()),
            row["price_eur"] is None,
            row["price_eur"] or 0,
            row["id"],
        )

    rows = [
        row
        for row in list_products(category=category, db_path=db_path)
        if row["in_stock"]
        and row["last_scraped_at"] >= cutoff
        and is_relevant(row["category"], row["title"], row["price_eur"])
    ]
    result = [_public(row) for row in sorted(rows, key=rank)]
    return result if limit is None else result[:limit]


def scrape_is_due(
    *, now: datetime | None = None, db_path: str | Path = DEFAULT_DB_PATH
) -> bool:
    latest = max(
        (row["last_scraped_at"] for row in list_products(db_path=db_path)
         if row["shop_name"] != "amazon.at"),
        default=None,
    )
    if latest is None:
        return True
    age = (now or datetime.now(timezone.utc)) - datetime.fromisoformat(
        latest.replace("Z", "+00:00")
    )
    return age >= SCRAPE_INTERVAL


def format_product_links(products: list[dict[str, Any]]) -> str:
    """Plain-text product list for Telegram, which has no product cards."""
    lines = []
    for item in products:
        price = item["price_eur"]
        price_text = (
            f"{price:.2f} €".replace(".", ",") if price is not None else "Preis im Shop"
        )
        ad = " (Anzeige)" if item["is_affiliate"] else ""
        lines.append(
            f"🛒 {item['title']} – {price_text}, {item['shop_name']}{ad}\n{item['url']}"
        )
    return "\n\n".join(lines)
