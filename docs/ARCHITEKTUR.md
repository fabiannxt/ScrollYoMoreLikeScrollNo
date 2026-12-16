# Aufbau

Eine einzige Android-App (`app/`), Kotlin + Jetpack Compose. Kein Server, kein Netzwerk.

```
app/src/main/java/io/github/fabiannxt/scrollno/
├── logic/            Reine Kotlin-Logik ohne Android → vollständig unit-getestet
│   ├── Model.kt            Apps, Einstellungen, Hürden-Arten, Grenzen
│   ├── ScreenClassifier.kt Erkennt aus Element-Namen: Reels-Tab, Reel-Player, Chat, Shorts-Player
│   ├── ShortVideoPolicy.kt Entscheidet erlauben/blocken (inkl. „Reel aus dem Chat“)
│   ├── Limits.kt           Tageswechsel, Zugang (Limit/Freigabe/Sperre), Regeln änderbar?, Satzvergleich, Einfüge-Erkennung
│   └── SettingsCodec.kt    Einstellungen ↔ Text (Speicher + Sicherungsdatei)
├── data/Store.kt     SharedPreferences: Einstellungen, Minuten pro Tag, Freigaben, Entsperr-Zeit, Diagnose
├── service/BlockerService.kt   Bedienungshilfe: beobachtet, zählt, blockt, zeigt Hürde
└── ui/
    ├── MainActivity.kt   Drei Seiten zum Wischen: Status · Regeln · Diagnose
    ├── Pages.kt          Inhalte der drei Seiten
    ├── HurdleActivity.kt Hürden-Bildschirm nach Ablauf des Limits
    ├── Components.kt     TE-Bausteine (Punktraster, Kacheln, Schalter, Stepper …)
    └── Theme.kt          Farben (hell/dunkel), Schriften
```

## Ablauf im Dienst

1. **Jede Sekunde** (`tick`): Welche App ist vorne (`rootInActiveWindow.packageName`)? Ist es
   Instagram/YouTube und der Bildschirm an → 1 Sekunde Nutzungszeit. Limit prüfen → ggf. Hürde.
2. **Bei Ereignissen** aus Instagram/YouTube (höchstens alle 250 ms): Element-Namen des Bildschirms
   sammeln → `ScreenClassifier` → `ShortVideoPolicy` → bei „blocken“: Zurück-Taste bzw. Tipp auf
   den Startseiten-Tab.
   Ein „blocken“ muss sich nach 0,2 s bestätigen (`BlockGate`), danach 2 s Pause – nie doppelt „Zurück“.
   Gezählt werden nur sichtbare Elemente; Player müssen bildschirmfüllend sein (≥ 60 %).
3. **Sperrflächen:** Über den Elementen aus `Rules.shieldIds` (Instagram: `clips_tab`) liegt je ein
   `TYPE_ACCESSIBILITY_OVERLAY`, der Antippen abfängt. Beim Scrollen alle 80 ms nachgeführt;
   entfernt, sobald die App nicht mehr vorne ist.
4. **Wisch-Ereignisse** im Reel-Player (Instagram) → `onReelPagerScrolled` → ein im Chat
   geöffnetes Reel darf nicht zum nächsten fremden Reel weitergewischt werden.

## „Reel aus dem Chat“

Der Player sieht gleich aus, egal woher man kommt. Darum merkt sich die Policy, wann zuletzt ein
Chat zu sehen war. Öffnet sich der Player innerhalb von 4 Sekunden danach, ist er erlaubt.
Wischen (nach 1,5 s Aufbauzeit) beendet die Erlaubnis.

## Shorts aus YouTube-Playlists

Wie „Reel aus dem Chat“: Öffnet sich der Shorts-Player innerhalb von 4 s nach einer Playlist,
ist er erlaubt – inklusive Weiterwischen, bis man den Player verlässt.

## Warum kein Internet

`INTERNET` wird im Manifest mit `tools:node="remove"` entfernt; die CI prüft die fertige APK
mit `aapt2 dump permissions`.

## Test-Version

Build-Typ `debug` hat `applicationIdSuffix = ".test"`, eigenen Namen („ScrollNo Test“) und
schwarzen Symbol-Hintergrund (`app/src/debug/res/values/debug.xml`). Dadurch eigene App mit eigenen
Daten neben der Release-Version.

## Speicher

Alles in `SharedPreferences` („scrollno“). Nutzungszeit und Freigaben werden beim Tageswechsel
auf null gesetzt. Keine Cloud-Sicherung.
