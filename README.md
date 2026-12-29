<img src="assets/icon.svg" width="64" height="64" alt="">

# LeafLover

LeafLover ist eine eigenständige, native Android-App (Kotlin, Jetpack Compose, Room) zur
Zimmerpflanzenpflege mit **6 kuratierten Designs** (Standard: *Botanical Forest*) und
geschütztem **Service-Backroom**.

Ab **v1.8.0** läuft LeafLover komplett **standalone auf dem Smartphone** – ohne Termux,
ohne eigenen Server und ohne Telegram-Bot.

## LeafLover Android-App

- **App-ID:** `com.leavelover.app` (alte Schreibweise bleibt absichtlich, sonst
  gingen Updates und gespeicherte Daten verloren) · **Namespace:** `com.leaflover.app`
- **Version:** `1.10.0` (versionCode `16`)
- **MinSdk:** 26 · **TargetSdk:** 36 · **CompileSdk:** 37.1
- **Build:** AGP 9.5.3, Kotlin/Compose 2.5.0, KSP 2.3.16, Gradle 9.9.4

### Funktionen

Vier Tabs in der Bottom-Bar, zwischen denen per Wischgeste gewechselt wird. Alle
vier Haupttabs teilen einen ruhigen, fixierten **Kopf** (animiertes LeafLover-Logo
links oben, Hausmeister-Symbol und Einstellungen rechts; nur der Tab-Titel gleitet
nach dem Loslassen der Wischgeste mit weichem Rand-Fade herein) sowie eine
einheitliche, fixierte **Floating-Aktionsleiste** unten rechts.

1. **Family** – Übersicht aller Pflanzen mit schmalem Status-Badge oben, fixierten
   Floating-Buttons unten rechts (`+` zum Hinzufügen und Lupe zum Suchen), Foto,
   Standort, Gießstatus, „Gegossen“ und Snooze. In der Detailansicht bleiben
   Zurück/Hausmeister/Einstellungen beim Scrollen oben fixiert, die Fakten-Chips
   sind kompakt in maximal 2 Zeilen, die Pflegedetails stehen über dem Stammbaum,
   der Pflanzen-Chat liegt rechts oben als Floating-Button und der goldene
   **Gießkannen-Button** öffnet ein verankertes **Wassermengen-Rad** (50 ml Schritte)
   mit direkter Doppel-Tip-Bestätigung exakt an derselben Position.
2. **Planer & lokale Benachrichtigungen** – kompakter Kalenderstreifen mit
   Monats-/Jahres-Auswahl, Terminen (Ableger, Behandlung, Kauferinnerung, Urlaub)
   und Karten-Footer: links die nächste Gieß-Uhrzeit, in der Mitte **„Erinnern“**
   (verankertes Datums- & Uhrzeit-Rad) und rechts der **Gießkannen-Button**
   (verankertes Wassermengen-Rad). Fällige Gieß- und Planer-Erinnerungen melden sich
   lokal per **Android-Benachrichtigung** (inkl. „Gegossen“-Knopf direkt in der
   Benachrichtigung, Ruhezeit 22:00–07:00 und automatischer Neuplanung nach
   Neustart).
3. **Doc (PlantDoc KI – direkt über Gemini)** – ein gemeinsamer PlantDoc-Verlauf
   für alle Pflanzen. Das schwebende Eingabefeld (inkl. dezentem Foto-Symbol im
   Feld) **gleitet horizontal aus dem stationären Senden-Button heraus** (gleiches
   Farbschema wie die Lupe) und schwebt über einem weichen **Grün-zu-Transparent-Verlauf**
   samt KI-Hinweis („ohne Gewähr“). Inklusive kopierbarem Chat-Text, Health-Cards,
   Termin-Erkennung und passenden österreichischen Produktkarten.
4. **Market** – kuratierte Auswahl von 167 Produkten österreichischer Händler
   (**Bellaflora**, **biohelp Garten & Bienen**, **Samen Maier**, **Gartenwelt
   Trapp**) direkt in der App verpackt (`app/src/main/assets/products.json`),
   inkl. **Produktbildern** (lokaler Cache + Galerie-Austausch im Backroom) sowie
   **KI Best-Fit Suche** über die Lupe unten rechts. In der Kategorie „Pflanzen“
   steht Willhaben mit Suchfeld ganz oben.
5. **Hausmeister (Feedback-Notizen)** – über das Werkzeug-Symbol links neben dem
   Zahnrad erreichbar. Loggt automatisch den aktuellen Tab bzw. das aktuelle
   Fenster mit Zeitstempel in `hausmeister-notizen.txt`, unterstützt nachträgliches
   Bearbeiten, Kopieren, Teilen und sauberes Überschreiben beim SAF-Dateiexport.
6. **6 Designs & lebendiges Maskottchen-Logo** – unter *Einstellungen → Aussehen*
   lassen sich 6 abgestimmte Themes live umschalten (*Botanical Forest*, *Midnight
   Moss*, *Terracotta Atelier*, *Nordic Eucalyptus*, *Orchid Twilight* und das
   helle *Sunlit Greenhouse*). Das LeafLover-Logo links oben blinzelt gelegentlich
   von selbst und schließt beim Antippen freudig lächelnd die Augen, während die
   Blättchen fröhlich wackeln.
7. **Service-Backroom (Admin-Konsole im Industrie-Design)** – durch **langes
   Drücken auf das LeafLover-Logo** links oben öffnet sich der geschützte
   Login-Dialog (`admin`). Im dunklen Industrie-Serviceraum lassen sich:
   - **Produkte** hinzufügen, umbenennen/bearbeiten, löschen und Produktbilder per
     URL oder Smartphone-Galerie ersetzen,
   - der **On-Device Live-Scraper** direkt auf dem Handy anstoßen,
   - **Lieferanten** und **Produktkategorien** anlegen oder entfernen,
   - **PlantDoc & sprechende Pflanzen** per **KI-Trainer-Chat**, Berechtigungs-Switches
     und angelernten Regeln erweitern,
   - sensible **System-Einstellungen** (Gemini API-Key, Modellwahl, Hausmeister-Sichtbarkeit,
     Bild-Cache, Admin-Passwort, Demo-Reset und Komplettlöschung) verwalten und vor
     normalen Nutzerinnen verbergen.

### Datenmodell & Datenschutz

- **Room-Datenbank** (`plants`, `reminders`, `messages`, `vacations`): alle Daten
  bleiben lokal auf dem Gerät; Gieß-Erinnerungen werden streng getrennt vom Chat
  gespeichert.
- **Hausmeister-Notizen:** gespeichert in `filesDir/hausmeister/` (`entries.json`
  und `hausmeister-notizen.txt`).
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
GitHub-Release als `LeafLover-v1.10.0.apk` bereitgestellt).

Hinweis zum Signing: Der Release-Build verwendet in `app/build.gradle.kts`
bewusst `signingConfigs.getByName("debug")`, damit Obtainium-Updates derselben
Build-Maschine nahtlos über ältere Versionen installiert werden können.

### Installation per Obtainium

1. Obtainium installieren und als Quelle die GitHub-Repo-URL hinzufügen:
   `https://github.com/Sandronym/leaflove`
2. Obtainium lädt das APK-Asset (`LeafLover-v1.10.0.apk`) aus dem Release.
3. Optional für KI-Funktionen: über langes Drücken auf das Logo den
   **Service-Backroom** öffnen (oder API-Key-Sichtbarkeit für normale Nutzer
   aktivieren) und unter *System* einen eigenen API-Key aus dem
   [Google AI Studio](https://aistudio.google.com/apikey) hinterlegen.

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
