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
3. **Wisch-Ereignisse** im Reel-Player (Instagram) → `onReelPagerScrolled` → ein im Chat
   geöffnetes Reel darf nicht zum nächsten fremden Reel weitergewischt werden.

## „Reel aus dem Chat“

Der Player sieht gleich aus, egal woher man kommt. Darum merkt sich die Policy, wann zuletzt ein
Chat zu sehen war. Öffnet sich der Player innerhalb von 4 Sekunden danach, ist er erlaubt.
Wischen (nach 1,5 s Aufbauzeit) beendet die Erlaubnis.

## Warum kein Internet

`INTERNET` wird im Manifest mit `tools:node="remove"` entfernt; die CI prüft die fertige APK
mit `aapt2 dump permissions`.

## Speicher

Alles in `SharedPreferences` („scrollno“). Nutzungszeit und Freigaben werden beim Tageswechsel
auf null gesetzt. Keine Cloud-Sicherung.
