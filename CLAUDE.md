# Projektregeln ScrollNo

Grundlage sind **alle** Regeln in `docs/PRINZIPIEN.md`. Hier stehen die Kernregeln und die
Absprachen für dieses Projekt. Neue Absprachen mit Datum unten ergänzen.

## Kernregeln (Kurzfassung)

- **Kein Internet.** Die App hat keine Internet-Berechtigung (`tools:node="remove"` im Manifest);
  die CI bricht ab, wenn `INTERNET` in einer APK auftaucht. Keine Bibliothek mit Netzwerkzugriff,
  kein Google Play Services, kein Firebase, kein Tracking, keine Absturzmelder.
- **Bedienungshilfen-Dienst minimal:** nur Ereignisse aus Instagram und YouTube (`packageNames`),
  nur Element-Namen (`viewIdResourceName`) auswerten – **nie Texte oder Beschreibungen lesen,
  loggen oder speichern**. Einzige Ausnahme (16.12.2026): YouTube, Vergleich „lautet Text/Beschreibung
  genau ‚Shorts‘?“ für die Shorts-Reihe (`ShortsShelf`). Nichts davon speichern. Diagnose enthält nur Element-Namen, Versionen und Gerätetyp.
- **Daten bleiben lokal:** `allowBackup="false"`, `data_extraction_rules.xml`; eigene Sicherung als Datei.
- **Keine bestehende Funktion entfernen** ohne ausdrückliches Okay. Vor jedem Commit im Diff prüfen.
- **Testdaten immer künstlich**, keine persönlichen Daten in Logs, Commits, Tests.
- **Sprache:** Deutsch, App-Texte in Du-Form, freundlich und knapp. Fehlermeldungen sagen, was
  passiert ist und was man tun kann.
- **Design:** TE-Stil (Punktraster, Doto / Space Grotesk / Space Mono, eine Signalfarbe, Kacheln).
  Keine weißen Flächen.
- **Pflege bei jeder Änderung:** `CHANGELOG.md` (unter „Unveröffentlicht“), neue Bildschirme/Funktionen
  bekommen Schritte in `docs/TESTSCHRITTE.md`, Aufbau in `docs/ARCHITEKTUR.md`,
  Release-Stand in `docs/UEBERGABE.md`.
- **Neue Logik bekommt Unit-Tests** (`app/src/test`, reine Kotlin-Logik in `logic/`).
- **Kleine Commits** mit deutscher Beschreibung, was sich für die Nutzerin ändert.
- **Sparsam:** CI nur bei Push auf `main` (ohne reine Doku-Änderungen) und beim Release.
- **Versionsnummern:** neue Funktionen → zweite Stelle, nur Fehlerbehebungen → dritte Stelle.
  `versionCode` bei jedem Release um 1 erhöhen.
- **Release:** wenn die Besitzerin „jetzt neues release“ sagt: Version in `app/build.gradle.kts`
  erhöhen, CHANGELOG-Abschnitt „Unveröffentlicht“ in Version mit Datum umwandeln, UEBERGABE
  aktualisieren, committen, auf `main` pushen. Das Ändern von `app/build.gradle.kts` mit neuer
  `versionName` startet `release.yml` von selbst (baut, signiert, legt Tag + Release an; gibt es das
  Release schon, passiert nichts). Hintergrund (16.12.2026): Tag-Pushes und das Starten von Abläufen
  gehen aus der Claude-Sitzung nicht durch. Notfalls startet die Besitzerin von Hand:
  Actions → „Release (Android)“ → „Run workflow“.
  Die letzte Änderung vor dem Tag darf nicht nur `.github/workflows/` betreffen.
- **Signaturschlüssel** nur als GitHub-Secrets (`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`,
  `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`), nie im Repository.

## Absprachen

- 16.12.2026 – Nur Android (kein KMP, kein iPhone): Auf iOS technisch nicht möglich.
- 16.12.2026 – Dauerhaft laufender Bedienungshilfen-Dienst ist erlaubt (ohne Dauerbenachrichtigung).
- 16.12.2026 – Keine Internetverbindung – ausdrücklich wichtig.
- 16.12.2026 – Ausschalten wird nur in der App erschwert (Regeln gesperrt, Entsperren mit Wartezeit).
  Kein Geräteinhaber-Modus.
- 16.12.2026 – Hürden: Warten, Satz abtippen, Sperre bis morgen – alle drei wählbar in der App.
  Limits je App in der App einstellbar.
- 16.12.2026 – Design: TE-Stil wie BandPlan (kann sich noch ändern).
- 16.12.2026 – Die Sperre der Regeln (2 Minuten warten) ist in den Regeln abschaltbar; Standard: **aus**.
- 16.12.2026 – Ausnahme Texte: In YouTube darf geprüft werden, ob eine Überschrift genau „Shorts“ lautet
  (für die Sperrfläche über der Shorts-Reihe). Kein anderer Text, nichts speichern.
- 16.12.2026 – Instagram: Wischen Richtung Reels überspringt sie (Startseite ↔ Nachrichten).
- 16.12.2026 – Instagram-Startseite wählbar („Für dich“ / „Gefolgt“, Standard „Gefolgt“); nichts wird gesperrt.

## Wenn die Erkennung nicht mehr klappt

Instagram/YouTube benennen ihre Bildschirm-Elemente gelegentlich um. Die Besitzerin schickt dann
eine Diagnose (Reiter „Diagnose“ in der App). Muster in `logic/ScreenClassifier.kt` → `Rules`
ergänzen (alte Muster drin lassen) und einen Unit-Test mit den neuen Namen hinzufügen.
