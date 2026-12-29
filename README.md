<img src="assets/icon.svg" width="64" height="64" alt="">

# LeafLover

LeafLover ist eine eigenständige, native Android-App (Kotlin, Jetpack Compose, Room) zur
Zimmerpflanzenpflege im dunklen Botanical-Forest-Design mit Gold-Akzenten.

Ab **v1.8.0** läuft LeafLover komplett **standalone auf dem Smartphone** – ohne Termux,
ohne eigenen Server und ohne Telegram-Bot.

## LeafLover Android-App

- **App-ID:** `com.leavelover.app` (alte Schreibweise bleibt absichtlich, sonst
  gingen Updates und gespeicherte Daten verloren) · **Namespace:** `com.leaflover.app`
- **Version:** `1.8.0` (versionCode `14`)
- **MinSdk:** 26 · **TargetSdk:** 36 · **CompileSdk:** 37.1
- **Build:** AGP 9.5.3, Kotlin/Compose 2.5.0, KSP 2.3.16, Gradle 9.9.4

### Funktionen

Vier Tabs in der Bottom-Bar, zwischen denen per Wischgeste gewechselt wird. Alle
Bildschirme teilen einen einheitlichen Kopf mit dem **Hausmeister**-Symbol (links
neben dem Zahnrad) und den **Einstellungen** rechts oben.

1. **Family** – Übersicht aller Pflanzen mit schmalem Status-Badge oben, Such-Lupe
   unten rechts, Foto, Standort, Gießstatus, „Gegossen“, Snooze und „Pflanze
   hinzufügen“. In der Detailansicht lassen sich alle Daten bearbeiten (inkl.
   botanischer Artexsuche über **GBIF** und direkter Gemini-Pflegevorschläge).
   Unten in der Detailansicht öffnet das Chat-Symbol das Gespräch mit der Pflanze:
   jede Pflanze antwortet über Google Gemini in der Ich-Perspektive mit einer von
   12 eigenen Persönlichkeiten (ohne API-Key mit lokaler Antwort-Logik).
2. **Planer & lokale Benachrichtigungen** – kompakter Kalenderstreifen mit
   Monats-/Jahres-Auswahl, Terminen (Ableger, Behandlung, Kauferinnerung, Urlaub)
   und direktem Gieß-Eintrag. Fällige Gieß- und Planer-Erinnerungen melden sich
   lokal per **Android-Benachrichtigung** (inkl. „Gegossen“-Knopf direkt in der
   Benachrichtigung, Ruhezeit 22:00–07:00 und automatischer Neuplanung nach
   Neustart).
3. **Doc (PlantDoc KI – direkt über Gemini)** – ein gemeinsamer PlantDoc-Verlauf
   für alle Pflanzen mit Foto-Upload, Health-Cards („ohne Gewähr“), Termin-Erkennung
   und passenden österreichischen Produktkarten aus dem eingebauten Katalog.
   - **Bring Your Own Key:** Jede Nutzerin hinterlegt unter *Einstellungen →
     PlantDoc KI (Gemini)* ihren eigenen (kostenlosen) Google AI Studio API-Key.
     Ohne Key oder offline antwortet PlantDoc weiterhin lokal.
4. **Market** – kuratierte Auswahl von 167 Produkten österreichischer Händler
   (**Bellaflora**, **biohelp Garten & Bienen**, **Samen Maier**, **Gartenwelt
   Trapp**) direkt in der App verpackt (`app/src/main/assets/products.json`),
   filterbar nach Kategorie und Händler. In der Kategorie „Pflanzen“ steht
   Willhaben mit Suchfeld ganz oben, darunter erscheinen Zimmerpflanzen der vier
   Händler.
5. **Hausmeister (Feedback-Notizen)** – über das Werkzeug-Symbol links neben dem
   Zahnrad auf jedem Screen erreichbar. Funktioniert wie ein Offline-Chat für
   Auffälligkeiten, Ideen und Bugs, loggt **automatisch den aktuellen Tab bzw. das
   aktuelle Fenster** (z. B. `Family`, `Planer`, `Pflanze: Brian`, `Einstellungen`)
   mit Datum und Uhrzeit in `hausmeister-notizen.txt` mit und lässt sich direkt per
   Share-Sheet teilen oder als `.txt`-Datei speichern.

### Datenmodell & Datenschutz

- **Room-Datenbank** (`plants`, `reminders`, `messages`, `vacations`): alle Daten
  bleiben lokal auf dem Gerät; Gieß-Erinnerungen werden streng getrennt vom Chat
  gespeichert.
- **Hausmeister-Notizen:** gespeichert in `filesDir/hausmeister/` (`entries.json`
  und `hausmeister-notizen.txt`).
- **Gemini API-Key:** gespeichert in lokalen `SharedPreferences`; es liegt kein
  API-Key in der APK.

### Build & Tests

Voraussetzungen: JDK 17/21 und Android SDK (`ANDROID_HOME` gesetzt).

```bash
./gradlew testDebugUnitTest --console=plain
./gradlew assembleRelease --console=plain
```

Release-APK: `app/build/outputs/apk/release/app-release.apk` (wird für das
GitHub-Release als `LeafLover-v1.8.0.apk` bereitgestellt).

Hinweis zum Signing: Der Release-Build verwendet in `app/build.gradle.kts`
bewusst `signingConfigs.getByName("debug")`, damit Obtainium-Updates derselben
Build-Maschine nahtlos über ältere Versionen installiert werden können.

### Installation per Obtainium

1. Obtainium installieren und als Quelle die GitHub-Repo-URL hinzufügen:
   `https://github.com/Sandronym/leaflove`
2. Obtainium lädt das APK-Asset (`LeafLover-v1.8.0.apk`) aus dem Release.
3. Optional für KI-Funktionen: unter *Einstellungen → PlantDoc KI (Gemini)*
   einen eigenen API-Key aus dem [Google AI Studio](https://aistudio.google.com/apikey)
   eintragen.

## Produkt-Scraper (optional, zum Aktualisieren des Market-Katalogs)

Der leichtgewichtige Python-Scraper (`scraper.py`, `products.py`, `db.py`) dient
nur noch zum gelegentlichen Aktualisieren der eingebauten Market-Produkte in
`app/src/main/assets/products.json`:

```bash
.venv/bin/python scraper.py --all           # scrapt alle Kategorien & exportiert assets/products.json
.venv/bin/python scraper.py --export-only   # exportiert aus plants.db ohne neue HTTP-Requests
.venv/bin/python -m unittest discover -s tests
```

---

Created in [T3 Code](https://t3.codes).
