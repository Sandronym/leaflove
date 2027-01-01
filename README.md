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
- **Version:** `1.25.0` (versionCode `32`)
- **MinSdk:** 26 · **TargetSdk:** 36 · **CompileSdk:** 37.1
- **Build:** AGP 9.5.3, Kotlin/Compose 2.5.0, KSP 2.3.16, Gradle 9.9.4

### Funktionen

Vier Tabs in der Bottom-Bar, zwischen denen per Wischgeste gewechselt wird. Alle
vier Haupttabs teilen einen ruhigen, fixierten **Kopf** (animiertes LeafLover-Logo
links oben, dezentes Einstellungen-Zahnrad rechts) sowie eine einheitliche,
fixierte **Floating-Aktionsleiste** unten rechts. Das **Hausmeister-Symbol** liegt
als oberster schwebender Button unten rechts über allen Screens.

1. **Family (Polaroid- & Botanical-Glass-Look)** – stehender, mitscrollender
   Holz-Hintergrund hinter den Pflanzen (Kopf- und Fußleiste unverändert) sowie
   code-basierte, größenunabhängige Polaroid-Karten (+4 mm größer skaliert, ca.
   3 mm Abstand, ±9,4° Drehungsvariation ohne gleiche Drehungen untereinander
   mit mindestens 2 Varianten Abstand, breit tangential zur Außenkante geklebte
   Klebestreifen à 12±1 mm × 25±5 mm auf dem S24 ohne radiale Streifen zur Mitte
   – bei `TOP_CENTER` genau ein mittiger Streifen, sonst zwei garantiert
   überlappungsfreie Streifen –, 5 Positionsvarianten mit freiem
   Beschriftungsbereich, 65 % Eckradius, dunklem Halo) über 5 mm kompakteren,
   halbtransparenten Glaskarten im aktiven Farbschema. Länge, Breite und
   Winkelvariation der Klebestreifen, die Polaroid-Drehung und die Deckkraft der
   Family-Infokarte lassen sich über Live-Regler auf der Family-Seite und in
   den Einstellungen justieren; „Visuelle Anpassung einfrieren“ blendet alle
   Regler dauerhaft aus. Neue Pflanzen und Bearbeiten nutzen exakt
   **dasselbe Fenster**, in dem der Doc sofort nach dem **Aufnehmen/Auswählen
   eines Fotos** (oder Wahl der botanischen Art) **Gattung/Art, Pflegewerte und
   Giftigkeit für Haustiere** erkennt und automatisch vorschlägt. Die
   Detailansicht ist kopfzeilenlos: die nahtlose 2×-Endlos-Holzoptik reicht bis
   zur Statusleiste, das Polaroid sitzt 5 mm höher und das Holz darunter ist
   7 mm näher herangeführt (10 dp weicher Auslauf); das schwebende Glas-Kreis-Logo
   (Kurzdruck = zurück zu *Family*, Langdruck = Backroom) bleibt oben links. Alle
   runden Aktions-Buttons (Tropfen-Gießen, Absenden, Chat, Hausmeister-Frontroom)
   nutzen ohne Altlasten dasselbe generelle Farb- und Glas-Schema; im Backroom
   trägt das Hausmeister-Symbol den passenden Industrie-Look. Tab-Swipes
   teilen die identische Härte-, Beschleunigungs- und Dämpfungsphysik der
   Pflanzenslides – auch bei ausgeblendetem Doc-Tab. Der **Ableger-Stammbaum**
   zeigt alle Ableger-Pflanzen dynamisch an und teilt über ein dezentes
   Drei-Punkte-Menü ein strukturiertes Format (`[LEAFLOVER-LINEAGE-V1]`). Die
   Family-Karten zeigen Art und Raum im Akzentton; offene Gieß-Erinnerungen
   lauten einheitlich **„💧 Gießen in x Tagen“** (bzw. „in 1 Tag“).
2. **Planer (klarer Aufgaben-Look) & Gießtage-Logik** – der Wechsel zwischen den
   Haupttabs folgt derselben Wisch-Physik wie das Blättern zwischen Pflanzen.
   Unterscheidet sich visuell
   klar als Aufgaben-Board mit Status-Streifen, kompakterem Kalenderstreifen,
   70 % Kartenradius und sichelförmig in die Rundungen laufendem Akzentbalken.
   Der Planer startet auf dem nächsten anstehenden Tag; heute bleibt dezent
   abgesetzt, während der Auswahlrahmen dem gewählten Tag folgt. Unter
   *Einstellungen → Gießtage*, direkt im Dialog **Kommende Termine** oder per
   Chat (*„ich gieße am liebsten am Montag und Donnerstag“*) lassen sich
   bevorzugte Gießtage festlegen: alle Gieß- und Ableger-Intervalle
   (`ca. alle X Tage`) werden an den nächstgelegenen Gießtag geblockt, rund um
   Urlaube verschoben und als gebündelte Benachrichtigung zugestellt – während
   **Behandlungen** präzise an ihrem exakten Tag bleiben. **Kommende Termine**
   projiziert Gießungen und Planer-Ereignisse für ein ganzes Jahr; ein Tipp
   springt direkt zum Termin. „Verschieben“ setzt einen einmaligen Gießtag
   außerhalb der bevorzugten Wochentage und bietet Pflanzen im Umkreis von
   ±2 Tagen zum Mitverschieben an. Bei langen Urlauben entsteht für empfindliche
   Pflanzen ein **Netter Nachbar**-Termin mitten im Urlaub, der optional per
   *Termin übertragen* mit „Nachbarn Pflanzen gießen fragen“ im Kalender landet.
   Planer-Einträge werden komfortabel im Bearbeiten-Dialog geändert oder explizit
   gelöscht statt per Ein-Tipp-Häkchen entfernt. Pflegeeinträge werden konkret
   benannt (*Beschneidung*, *Abschneidung*, *Abwischen*, *Düngen*, *Spritzen*,
   *Ableger eintopfen*). Im Kopf von **Gießtage**-Leiste lassen sich die sieben
   Wochentage direkt als kompakte Tagesabkürzungen (*Mo* bis *So*) ohne Punkte
   umschalten.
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
   Button unten rechts erreichbar. Das Eingabefeld nutzt die volle Breite; langes
   Drücken auf den Senden-Button öffnet ein nach oben aufklappendes Speed-Dial
   (*Teilen*, *Exportieren*, *Vorschau*, *Leeren*). Notizblasen zeigen Zeitstempel
   links sowie größere Bearbeiten-/Löschen-Schaltflächen rechts. Die
   Hausmeister-Antworten lassen sich in den Einstellungen ein- und ausschalten.
   Unterstützt Screenshots/Kamera-Fotos mit Referenz in `hausmeister-notizen.txt`
   und exportiert bzw. teilt alles gemeinsam mit `troubles-log.txt` und allen
   Bildern als **`.zip`-Paket**.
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
GitHub-Release als `LeafLover-v1.25.0.apk` bereitgestellt).

### Installation per Obtainium

1. Obtainium installieren und als Quelle die GitHub-Repo-URL hinzufügen:
   `https://github.com/Sandronym/leaflove`
2. Obtainium lädt das APK-Asset (`LeafLover-v1.25.0.apk`) aus dem Release.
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
