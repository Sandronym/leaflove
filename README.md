<img src="assets/icon.svg" width="64" height="64" alt="">

# LeafLover

LeafLover ist eine native Android-App (Kotlin, Jetpack Compose, Room) zur
Pflanzenpflege mit dunklem Botanical-Forest-Design und Gold-Akzenten. Im selben
Repo bleibt der frühere Telegram-PoC **PlantBuddy** (Python, SQLite, Gemini)
erhalten.

## LeafLover Android-App

- **App-ID:** `com.leavelover.app` (alte Schreibweise bleibt absichtlich, sonst
  gingen Updates und gespeicherte Daten verloren) · **Namespace:** `com.leaflover.app`
- **Version:** `1.4.0` (versionCode `10`)
- **MinSdk:** 26 · **TargetSdk:** 36 · **CompileSdk:** 37.1
- **Build:** AGP 9.5.3, Kotlin/Compose 2.5.0, KSP 2.3.16, Gradle 9.9.4

### Funktionen

Fünf Tabs in der Bottom-Bar, zwischen denen per Wischgeste nach links/rechts
gewechselt wird (ausgenommen der horizontal scrollbare Kalenderstreifen im
Gießplan):

1. **Flotte** – Übersicht aller Pflanzen mit Foto, Standort, Gießstatus,
   „Gegossen“-Aktion, Snooze (heute 18:00 / morgen 09:00), Sortierung nach
   Fälligkeit, Urlaubs-Check, Erinnerungsübersicht und „Pflanze hinzufügen“.
   Ist die App leer (z. B. nach „Alle Daten löschen“), können Demo-Daten
   wiederhergestellt oder eine eigene Pflanze angelegt werden.
   Die Art wird beim Anlegen (und später in der Detailansicht) über die freie
   Botanik-Datenbank **GBIF** gesucht, ergänzt um eine kleine Liste deutscher
   Zimmerpflanzennamen. Von PlantDoc angelegte Pflanzen holt die App über
   `GET /api/v1/plants/pending` ab und bestätigt sie mit `POST /api/v1/plants/ack`.
2. **Gießplan** – horizontal scrollbarer Kalender (7 Tage zurück bis 13 Tage
   voraus). Der heutige Tag bleibt gold markiert; andere Tage sind antippbar und
   zeigen mit breiterem Goldrahmen, welche Pflanzen an diesem Tag gegossen werden
   müssen. Sobald „Heute“ weggescrollt ist, erscheint seitlich ein schmaler
   „Heute“-Knopf zum Zurückspringen. Darunter: Urlaubs-Check, Gießmengen und
   direktes Abhaken.
3. **Chat** – kompakte Header-/Footer-UI mit lokalem Benutzerprofil, getrennten
   Channel-Chips pro Pflanze und Allgemein-Chat sowie Modus-Umschalter
   „Chat“ / „PlantDoc AI“:
   - **Pflanzentchat:** Im Modus „Chat“ antwortet die gewählte Pflanze selbst in
     der Ich-Perspektive (z. B. Brian) – nicht PlantDoc. Nachrichten der Pflanze,
     der Gattung und des lokalen Benutzers tragen kleine Scope-Badges
     (z. B. „Gattung Monstera“, „Allgemein“).
   - **PlantDoc-Modus:** eigener Chat-Verlauf getrennt vom normalen Chat, auch
     im Allgemein-Kanal (`doc:general`). Jede gesendete Frage und jede
     PlantDoc-Antwort bleibt dort sichtbar – nicht nur gesundheitsrelevante
     Einträge; Gesundheitsdiagnosen erscheinen als Health-Card mit „ohne
     Gewähr“-Hinweis. PlantDoc-Fotos werden über den Android Photo Picker
     gewählt und als komprimiertes JPEG in `filesDir/chat_photos` gespeichert.
   - **Telegram-/Gemini-API:** Ist der Telegram-Switch aktiv und der lokale
     PlantBuddy-Server erreichbar, fragt die App PlantDoc per HTTP-API
     (`api_server.py`). Die API-Adresse ist standardmäßig
     `http://127.0.0.1:8787`; der Telegram-Bot-Name (`LeaveLoveBot`) wird bei
     Verbindung automatisch vom Server übernommen, und die App prüft die
     Verbindung automatisch erneut, bis der Server erreichbar ist. Jede Nachricht
     trägt einen versteckten Scope-Marker (`[[ll:plant:<id>]]`,
     `[[ll:doc:general]]`, `[[ll:fleet:general]]`), damit die Chats getrennt
     bleiben; der Server entfernt den Marker vor Gemini und hängt ihn an die
     Antwort. Bei Fehler oder offline antwortet die lokale PlantDoc-Logik.
   - Gesundheitsdiagnosen erscheinen als Health-Card mit „ohne Gewähr“-Hinweis
     und Produkt-CTA, der die passende Kategorie im Shop-Tab öffnet.
   - **Produktempfehlungen:** PlantDoc sucht mit dem Werkzeug `find_products` im
     gespeicherten Produktkatalog (keine Online-Suche). Treffer erscheinen als
     Produktkarten unter der Antwort, in Telegram als Liste mit Links.
4. **Shop** – vom Server gescrapte Produkte österreichischer Händler
   (**Bellaflora**, **biohelp Garten & Bienen**, **Samen Maier**, **Gartenwelt
   Trapp**) mit Preis und Direktlink, filterbar nach Kategorie und Händler. Die
   letzte Liste bleibt offline verfügbar. Willhaben wird ausschließlich für die
   Suche nach Pflanzen, Stecklingen und Ablegern genutzt.

   Die Zurück-Taste führt aus jedem Tab zur Flotte; erst zweimal kurz
   hintereinander schließt sie die App.
5. **Einstellungen** – Telegram-/PlantDoc-API-Dialog (Status, API-Adresse,
   Telegram-Bot-Name, „Speichern & prüfen“, Bot-öffnen-Link), Theme-Anzeige,
   Erinnerungen/Ruhezeit, „Alle Daten löschen“ und „Demo-Daten wiederherstellen“.

### Datenmodell & Logik

Room-Datenbank mit Tabellen `plants`, `reminders` und `messages`:

- **`reminders`** (`plantId` als FK, `kind = "water"`, `dueAtEpochMs`) speichert
  Gieß-Erinnerungen getrennt vom Chat. Eine Gieß-Erinnerung wird **nie** als
  Chatnachricht angelegt.
- **`messages`** enthält `scopeType` (`plant`/`genus`/`user`), `scopeKey`,
  `sender` (`plant`/`user`/`plantdoc`), `text`, `createdAtEpochMs`,
  `healthRelevant`, `chatMode` (`chat`/`plantdoc`), `priority`,
  `kind` (`text`/`photo_question`/`health_card`),
  `photoKey`, Diagnosefelder und `productKey`.
- **Gattung:** wird aus dem ersten Wort des wissenschaftlichen Namens abgeleitet
  (z. B. `Monstera deliciosa` → `monstera`).
- **Versteckter Priority-Marker:** `HiddenPriority` (`NORMAL=0`, `IMPORTANT=1`,
  `HEALTH=2`) wird pro Nachricht persistiert, aber **nie in der UI gerendert**.
- **Gesundheitskeywords** markieren Nachrichten als gesundheitsrelevant und
  bestimmen den versteckten Priority-Marker; dringende Schädlinge/Schimmel
  erhalten `HEALTH`.
- **Lokaler Benutzer:** es gibt kein Login und kein Konto pro Gerät; Nachrichten
  des Benutzers gehören zum Scope `user`/`local`.
- **Demo-Seed:** Brian (Monstera deliciosa, Wohnzimmer, 100 ml/7 Tage, heute
  fällig), Luna (Calathea orbifolia, Schlafzimmer, 120 ml/6 Tage, heute fällig),
  Freddy (Epipremnum aureum, Büro, 80 ml/7 Tage, +3 Tage) mit drei Remindern
  und typischen Chat-/Health-Nachrichten. Nach dem Löschen aller Daten bleibt
  die App leer (`seeded_once`-Flag), bis Demo-Daten wiederhergestellt oder eine
  Pflanze angelegt wird.
- **PlantDoc:** lokale Logik in `HealthCoach.kt` als Fallback; optionaler
  Gemini-Call über den lokalen PlantBuddy-Server. Es liegt kein API-Key in der
  App. Antworten enthalten den Hinweis „KI-Einschätzung ohne Gewähr“ und ggf.
  einen Produkt-CTA.
- **Shop-Auswahl:** `preferredShopKey`, `apiBaseUrl` und `telegramBotUsername`
  werden lokal in `SharedPreferences` gespeichert.

### Lokale API für die App

`api_server.py` (Python-Standardbibliothek, `ThreadingHTTPServer`, Standard
`127.0.0.1:8787`) stellt bereit:

- `GET /api/v1/health` → Status, Gemini-Modell und Telegram-Bot-Name
- `POST /api/v1/chat` mit `{"message": "[[ll:<scope>]] Text"}` → validierter
  Scope, synthetische getrennte Chat-ID (`doc:general` → `-1`,
  `fleet:general` → `-2`, `plant:<id>` → `-(1000+id)`), Antwort mit Marker
  `{"reply": "[[ll:<scope>]] Antwort"}`. Optional `mode: "chat"` mit
  `plant_name`/`plant_species` lässt Gemini als die Pflanze selbst antworten
  (normaler Chat); ohne `mode` bzw. mit `"plantdoc"` antwortet PlantBuddy.

Startmöglichkeiten:

```bash
.venv/bin/python api_server.py        # nur API
.venv/bin/python bot.py               # Telegram-Bot + API (API_ENABLED=1)
```

Variablen in `.env` (siehe `.env.example`): `API_ENABLED`, `API_HOST`,
`API_PORT`, `TELEGRAM_BOT_USERNAME`. In der App unter Einstellungen →
„Telegram & PlantDoc API“ ist die API-Adresse konfigurierbar (z. B.
`http://<rechner-ip>:8787` im Heimnetz; Klartext-HTTP ist im Manifest erlaubt).
Der Telegram-Bot-Name wird bei erreichbarem Server automatisch aus
`GET /api/v1/health` übernommen und gespeichert.

Auf dem Android-Telefon startet das Fleet-Repo den Bot samt API als
Termux-Service `plantbuddy` (Autostart nach `fleet-deploy`, Status mit
`sv status plantbuddy`). Der Service läuft unabhängig von T3 Code und startet
nach einem Termux-/Handy-Neustart mit den Termux-Services wieder.

### Build & Tests

Voraussetzungen: JDK 17/21 und Android SDK (`ANDROID_HOME` gesetzt).

```bash
./gradlew testDebugUnitTest assembleDebug --console=plain
```

Debug-APK: `app/build/outputs/apk/debug/app-debug.apk`

```bash
./gradlew assembleRelease --console=plain
```

Release-APK: `app/build/outputs/apk/release/app-release.apk` (wird für das
GitHub-Release als `LeafLover-v1.2.0.apk` bereitgestellt).

Hinweis zum Signing: Der Release-Build verwendet in `app/build.gradle.kts`
bewusst `signingConfigs.getByName("debug")`, d. h. den lokalen Debug-Key. So
können mit Obtainium installierte Updates über ältere Builds derselben
Maschine installiert werden. Für eine Veröffentlichung im Play Store wäre ein
eigener Release-Key nötig. Build-Ausgaben (`build/`, `app/build/`, `*.apk`) sind
gitignoriert.

### Installation per Obtainium

1. Obtainium installieren und als Quelle die GitHub-Repo-URL hinzufügen:
   `https://github.com/Sandronym/leaflove`
2. Obtainium erkennt die Releases und lädt das APK-Asset
   (`LeafLover-v1.2.0.apk`) aus dem passenden GitHub-Release.
3. Installation erlauben; bei späteren Releases mit steigendem `versionCode`
   kann Obtainium die App direkt aktualisieren.

## PlantBuddy Telegram-Bot (PoC)

Der ursprüngliche Telegram-Bot bleibt im Repo:

- `bot.py`, `ai_agent.py`, `api_server.py`, `db.py`, `personas.py`,
  `photo_store.py`, `guardrails.py`, `usage.py`
- Konfiguration über `.env` (siehe `.env.example`; keine Secrets committen)
- Tests: `.venv/bin/python -m unittest discover -s tests`

### Kosten-, Modell- & Missbrauchsschutz

- **Modelle:** Standard für Chat, PlantDoc und Vision-Preflight ist
  `gemini-3.5-flash-lite` (`GEMINI_MODEL`); für die Foto-Diagnose kann optional
  `GEMINI_VISION_MODEL` gesetzt werden. Ausgabengrenzen: 400 Tokens (Chat),
  800 (Foto-Diagnose), 300 (Reminder), 32 (Vision-Preflight); max. 6
  Gesprächs-Turns Historie, Fotos werden auf 1024 px Kante verkleinert.
- **Limits in SQLite:** Tabellen `users` und `usage_logs`; im Free-Tier
  5 Pflanzen, 2 Foto-Diagnosen/Monat, 30 KI-Chats/Monat, max. 5 KI-Nachrichten
  pro Minute pro Chat und max. 500 Zeichen pro Nutzernachricht. Monatszählung
  in UTC; Limits sind per `.env` konfigurierbar. Bei Erreichen des Limits
  antwortet der Bot freundlich ohne Gemini-Aufruf.
- **Guardrails & Domain-Lock:** Off-Topic-/Injection-/Code-Anfragen werden
  lokal abgefangen; System-Prompt und Pflanzen werden als isolierter
  JSON-Datenblock behandelt; finale Antworten laufen über Structured Output
  (`reply_to_user` bzw. JSON-Schema), damit `in_scope=false` eine
  Standard-Absage erzwingt. Die Foto-Diagnose prüft vorab mit einem günstigen
  Preflight (ohne Caption), ob das Bild überhaupt eine Pflanze zeigt.
- **Zero-LLM Fast-Path:** Erinnerungen werden deterministisch ohne LLM
  verschickt und enthalten Inline-Buttons **[Gegossen]**, **[18:00]**,
  **[+1 Std]**, **[Später]**. Callbacks schreiben direkt in SQLite
  (nächster Gießtermin, Snooze bis 18:00 / +1 Std / morgen 09:00), ohne
  Gemini-/Agent-Aufruf.
- **API-Health:** `GET /api/v1/health` meldet `model` und `vision_model`.

### Produkt-Scraper & Affiliate-Engine

- **Dateien:** `scraper.py`, `fallback_products.json`, Tabelle `products` in
  `db.py`, Tests in `tests/test_scraper.py`.
- **Kategorien:** `nematoden`, `gelbtafeln`, `raubmilben`, `substrat`,
  `duenger`, `samen`.
- **Shops:** `garten-bienen.at` (Suchseite), `samen-maier.at`
  (WooCommerce-Store-API, da Such-URLs per robots.txt gesperrt),
  `gartenwelt.at` (Suchseite), `bellaflora.at` (`type=Article,Page,Report`).
  Amazon wird **nicht** gescrapt; Fallbacks kommen aus
  `fallback_products.json` oder über `sync_fallback_products(products=...)`
  (z. B. PA-API-Ergebnisse).
- **CLI:**
  ```bash
  .venv/bin/python scraper.py --category nematoden
  .venv/bin/python scraper.py --all
  ```
  Speichert die Produkte per Upsert in `plants.db` (Unique-Key:
  `category`, `shop_name`, `product_url`), synchronisiert Fallbacks und zeigt
  je Kategorie die beste Empfehlung.
- **Empfehlung:** `get_best_products(category, show_amazon_option=True)`
  liefert primär das günstigste verfügbare AT-Produkt mit bekanntem Preis
  (sonst Amazon-Fallback) und optional den günstigsten Amazon-Link als
  zweiten Button. Bellaflora-Preise sind im statischen HTML teils `--`; solche
  Produkte werden gespeichert, aber nicht als Primärprodukt gewählt.
- **Faire Nutzung:** eigener User-Agent (`PlantBuddyBot`), `robots.txt`-Check
  pro Shop, 2 s Pause zwischen Anfragen, maximal 20 s Timeout pro Request.
  Blockierte/JS-lastige/leere Seiten werden in `ScrapeOutcome.status`
  (`blocked`, `js_required`, `empty`, `error`) mit klarer Meldung geführt.
- **Affiliate:** Konfiguration in `.env` (siehe `.env.example`), Standard leer =
  URLs bleiben unverändert:
  - `GARTENBIENEN_AFF_PARAM`, `SAMENMAIER_AFF_PARAM`,
    `GARTENWELT_AFF_PARAM`, `BELLAFLORA_AFF_PARAM`: Query-Paare wie
    `ref=abc&source=leaflove` oder Einzelwert (wird zu `ref=...`).
  - `AMAZON_AFF_TAG`: Amazon-Tag, wird als `tag=...` ergänzt.
  - Optionale `*_AFF_URL_TEMPLATE`-Variablen mit `{url}`-Platzhalter für
    Netzwerk-/Redirect-Links (URL-kodiert).
- **Automatik:** Der Bot-Dienst prüft stündlich, ob der letzte Lauf älter als
  24 h ist, und scrapt dann alle Kategorien (`refresh_products` in `bot.py`).
- **Auswahl:** `products.py` filtert Fehltreffer der Shop-Suchen (Faltblätter,
  Bücher, Tiersnacks), sortiert Zimmerpflanzen-Produkte nach vorn und lässt
  Produkte fallen, die 14 Tage nicht mehr gelistet waren. Die App lädt sie über
  `GET /api/v1/products`.
- **Noch offen (nur konzeptionell):** lokale/token-geschützte Admin-Übersicht
  für Scraper-Status, Affiliates und alle SQLite-Datenbanken.

---

Created in [T3 Code](https://t3.codes).
