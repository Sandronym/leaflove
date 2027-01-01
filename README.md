<img src="assets/icon.svg" width="64" height="64" alt="">

# LeafLover

LeafLover ist eine eigenständige, native Android-App (Kotlin, Jetpack Compose, Room) zur
Zimmerpflanzenpflege mit **6 kuratierten Designs** (Standard: *Botanical Forest*),
geschütztem **Service-Backroom**, **Prompt-Injection-Gatekeeper** und **Troubles-Diagnose**.

Ab **v1.8.0** läuft LeafLover komplett **standalone auf dem Smartphone** – ohne Termux,
ohne eigenen Server und ohne Telegram-Bot.

## LeafLover Android-App

- **App-ID:** `com.leavelover.app` (alte Schreibweise bleibt absichtlich, sonst
  gingen Updates und gespeicherte Daten verloren) · **Namespace:** `com.leaflover.app`
- **Version:** `1.23.1` (versionCode `30`)
- **MinSdk:** 26 · **TargetSdk:** 36 · **CompileSdk:** 37.1
- **Build:** AGP 9.5.3, Kotlin/Compose 2.5.0, KSP 2.3.16, Gradle 9.9.4

### Funktionen

Vier Tabs in der Bottom-Bar, zwischen denen per Wischgeste gewechselt wird. Alle
vier Haupttabs teilen einen ruhigen, fixierten **Kopf** (animiertes LeafLover-Logo
links oben, dezentes Einstellungen-Zahnrad rechts) sowie eine einheitliche,
fixierte **Floating-Aktionsleiste** unten rechts. Das **Hausmeister-Symbol** liegt
als oberster schwebender Button unten rechts über allen Screens.

1. **Family (Polaroid- & Botanical-Glass-Look)** – freundliche Begrüßung und
   code-basierte, größenunabhängige Polaroid-Karten (mit deterministischen
   Random-Drehungen, immer genau zwei willkürlich gerissenen Klebestreifen pro
   Foto, 5 Klebeband-Positionsvarianten exakt nach dem revidierten
   Referenzblatt (1 oben mittig, 2 obere Ecken, 3a/3b diagonale Balance
   oben-links/unten-rechts bzw. gespiegelt, 5 obere Kante) mit radialer bzw.
   tangentialer Ausrichtung zur Polaroid-Mitte, maximal ±5° Winkelabweichung,
   ohne Klebeband auf den nackten Seitenmitten, ca. 20–30 % Kantenlänge inkl.
   botanischem Washi-Blattmuster, schmalen Klebestreifen mit mindestens einem
   Drittel außerhalb des Fotos und freiem Beschriftungsbereich, 65 % Eckradius, dunklem nach außen transparent
   auslaufendem Halo, nach außen abhebendem Schatten/Glanz und überlappenden
   gefrosteten Glaskarten im Akzentton, zentral über 7 Kontrollfarben in
   `LeafVisualStyle.kt` steuerbar) sowie ein dezenter Glasschimmer als roter
   Faden über die gesamte App. Neue Pflanzen und Bearbeiten nutzen exakt **dasselbe
   Fenster**, in dem der Doc sofort nach dem **Aufnehmen/Auswählen eines Fotos**
   (oder Wahl der botanischen Art) **Gattung/Art, Pflegewerte und Giftigkeit für
   Haustiere** erkennt und automatisch vorschlägt. Die Detailansicht ist kopfzeilenlos:
   die nahtlose 2×-Endlos-Holzoptik reicht bis zur Statusleiste und läuft an der
   Unterkante in zehn dp weich in den Hintergrund aus; das größere Polaroid klebt
   auch beim Überscrollen fest am Holz, sitzt höher ohne Karussell-Punkte darunter,
   hält ober- und unterhalb den gleichen Abstand zur Holzfläche ein
   und wird von einem schwebenden Glas-Kreis-Logo (Kurzdruck = zurück zu *Family*,
   Langdruck = Backroom) ergänzt. Der **Wasser-Button** im selben gefrosteten
   Glas-Look wie Chat und Hausmeister liegt unten rechts direkt über dem schwebenden
   **Chat-Button**;
   der **Ableger-Stammbaum** zeigt alle Ableger-Pflanzen dynamisch an und teilt über
   ein dezentes Drei-Punkte-Menü ein strukturiertes Format (`[LEAFLOVER-LINEAGE-V1]`),
   das andere Pflanzen-Chats direkt einlesen können. Der Kopf nutzt ein schlichtes
   Einstellungen-Zahnrad in leicht hellerem Grün ohne Kartenhintergrund oder Rahmen
   mit nur leichter optischer Anhebung. Die Family-Karten zeigen Art und Raum im
   Akzentton; offene Gieß-Erinnerungen lauten einheitlich
   **„💧 Gießen in x Tagen“** (bzw. „in 1 Tag“).
2. **Planer (klarer Aufgaben-Look) & Gießtage-Logik** – der Wechsel zwischen den
   Haupttabs folgt derselben Wisch-Physik wie das Blättern zwischen Pflanzen.
   Unterscheidet sich visuell
   klar als Aufgaben-Board mit Status-Streifen und kompaktem Kalenderstreifen.
   Unter *Einstellungen → Gießtage* oder direkt per Chat (*„ich gieße am liebsten
   am Montag und Donnerstag“*) lassen sich bevorzugte Gießtage festlegen: alle
   Gieß- und Ableger-Intervalle (`ca. alle X Tage`) werden an den nächstgelegenen
   Gießtag geblockt, rund um Urlaube verschoben und als gebündelte Benachrichtigung
   zugestellt – während **Behandlungen** präzise an ihrem exakten Tag bleiben.
   Pflegeeinträge werden konkret benannt (*Beschneidung*, *Abschneidung*,
   *Abwischen*, *Düngen*, *Spritzen*, *Ableger eintopfen*). Im Kopf von
   **Gießtage**-Leiste lassen sich die sieben Wochentage direkt als kompakte
   Tagesabkürzungen (*Mo* bis *So*) ohne Punkte umschalten.
3. **Doc & Pflanzen-Chats (direkt über Gemini)** – sowohl **PlantDoc** als auch
   die **Pflanzen-Chats** können direkt neue Pflanzen & Ableger (inkl. Stammbaum),
   Stammbaum-Importe, Gießtage und Planer-Termine anlegen. Pflanzen-Chats liefern
   jetzt dieselben strukturierten Gesundheits-Karten inklusive Produktvorschlägen
   wie PlantDoc (stets mit KI-Hinweis ohne Gewähr), sodass sie einen ausgeblendeten
   Doc-Tab vollständig abdecken. Der **Doc-Tab lässt sich im Backroom ein- und
   ausblenden**. Inklusive tanzender 3-Punkte-Denkanimation, kompakten
   Zeitstempeln, Kamera- & Galerie-Auswahl, **Prompt-Injection-Gatekeeper**,
   strikter Ablehnung außerhalb von Regeln/Fähigkeiten (kein Best-Guess) sowie
   automatischem **Troubles-Log**. PlantDoc bleibt gelassen: bei vagen Beschwerden
   gibt es zuerst einen Beobachtungsplan statt sofortiger Diagnose,
   Produktvorschläge nur auf konkrete Nachfrage, und botanische Namen werden
   ausschließlich exakt aus dem Pflanzenbestand übernommen. Die Pflanzen- und
   Chat-Sende-/Gieß-Symbole entsprechen den übrigen schwebenden Buttons.
4. **Market** – kuratierte Auswahl österreichischer Händler (**Bellaflora**,
   **biohelp Garten & Bienen**, **Samen Maier**, **Gartenwelt Trapp**) direkt in
   der App (`app/src/main/assets/products.json`), mit großen, eng gesetzten
   Produktbildern und **KI Best-Fit Suche** über die Lupe unten rechts.
5. **Hausmeister & Troubles (.zip-Export)** – überall als oberster schwebender
   Button unten rechts erreichbar. Die Antworten lassen sich im Drei-Punkte-Menü
   des Hausmeisters ein- und ausschalten. Unterstützt Screenshots/Kamera-Fotos mit
   Referenz in `hausmeister-notizen.txt` und exportiert bzw. teilt alles gemeinsam
   mit `troubles-log.txt` und allen Bildern als **`.zip`-Paket**.
6. **Service-Backroom (Admin-Konsole im Industrie-Design)** – erreichbar durch
   **langes Drücken auf das LeafLover-Logo** links oben (`admin`). Einheitliche
   **Regeln & Fähigkeiten** (alle bearbeitbar, umschaltbar und löschbar),
   **Persona-Studio** (eigene Pflanzen-Persönlichkeiten aus Filmskripten, `.txt`/`.srt`-Dateien
   oder Zitaten per Einmal-Destillation trainieren, Rollen filtern, Beispielsätze pflegen und
   direkt Pflanzen zuweisen – Persönlichkeitsnamen sind auf drei Wörter und 35 Zeichen
   begrenzt – zusätzlich zur Persönlichkeitsauswahl in *Pflanze bearbeiten*),
   bearbeitbare Lieferanten, Live-Scraper, Kamera-/Galerie-Produktbilder,
   Troubles-Verwaltung und geschützte System-Einstellungen.

### Datenmodell & Datenschutz

- **Room-Datenbank** (`plants`, `reminders`, `messages`, `vacations`): alle Daten
  bleiben lokal auf dem Gerät; Gieß-Erinnerungen werden streng getrennt vom Chat
  gespeichert.
- **Hausmeister & Troubles:** gespeichert in `filesDir/hausmeister/` (inkl.
  `screenshots/` und `leaflover-hausmeister.zip`) sowie `filesDir/troubles/`.
- **Backroom & Katalog-Overrides:** gespeichert in `filesDir/backroom/` und
  `filesDir/catalog/`; Admin-Zugangsdaten werden als SHA-256-Hash geprüft.
- **Gemini API-Key:** gespeichert in lokalen `SharedPreferences`; es liegt kein
  API-Key in der APK.

### Build & Tests

Voraussetzungen: JDK 17/21 und Android SDK (`ANDROID_HOME` gesetzt).

```bash
./gradlew testDebugUnitTest --console=plain
./gradlew assembleRelease --console=plain
```

Release-APK: `app/build/outputs/apk/release/app-release.apk` (wird für das
GitHub-Release als `LeafLover-v1.23.1.apk` bereitgestellt).

### Installation per Obtainium

1. Obtainium installieren und als Quelle die GitHub-Repo-URL hinzufügen:
   `https://github.com/Sandronym/leaflove`
2. Obtainium lädt das APK-Asset (`LeafLover-v1.23.1.apk`) aus dem Release.
3. Optional für KI-Funktionen: unter *Einstellungen → PlantDoc KI (Gemini)*
   einen eigenen API-Key aus dem [Google AI Studio](https://aistudio.google.com/apikey)
   hinterlegen (bei Bedarf später über den Backroom ausblendbar).

## Produkt-Scraper (optional, zum Aktualisieren des Market-Katalogs)

Der leichtgewichtige Python-Scraper (`scraper.py`, `products.py`, `db.py`) dient
zum gelegentlichen Aktualisieren der eingebauten Market-Produkte in
`app/src/main/assets/products.json`:

```bash
.venv/bin/python scraper.py --all           # scrapt alle Kategorien & exportiert assets/products.json
.venv/bin/python scraper.py --export-only   # exportiert aus plants.db ohne neue HTTP-Requests
.venv/bin/python -m unittest discover -s tests
```

---

Created in [T3 Code](https://t3.codes).
