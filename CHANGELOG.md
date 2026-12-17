# Änderungen

## Unveröffentlicht

## [0.2.0] – 17.12.2026

### Kurz zusammengefasst
- Instagram-Pausen: Alle 5 Minuten hält Instagram für 10 Sekunden an und fragt „Muss das sein?“.
  Schließen geht erst, wenn die Zeit um ist. Wie oft, wie lange und der Text sind in den Regeln
  unter Instagram einstellbar (auch abschaltbar).

### Einzelheiten
- Gezählt wird nur die Zeit in Instagram. Verlässt man Instagram während einer Pause, kommt sie beim
  Zurückkehren mit vollem Countdown wieder.
- Pausen-Bildschirm als Bedienungshilfen-Overlay (keine zusätzliche Berechtigung), fängt alle
  Berührungen ab; Knöpfe „Weiter“ (erst nach Ablauf) und „Instagram verlassen“.
- Grenzen: alle 1–60 min, 5–120 s.

## [0.1.0] – 16.12.2026

### Kurz zusammengefasst
- Erste Version von ScrollNo.
- Instagram: Reels sind gesperrt – außer denen, die dir jemand im Chat schickt.
- YouTube: Shorts sind gesperrt.
- Tageslimit für Instagram und YouTube, einzeln einstellbar.
- Wenn das Limit erreicht ist: warten, einen Satz abtippen oder Sperre bis morgen – du wählst.
- Regeln sind gesperrt und lassen sich nur nach einer Wartezeit ändern – die Sperre kannst du in den Regeln ausschalten.
- Keine Internetverbindung, keine Werbung, kein Tracking.

- Test-Version aus Android Studio heißt „ScrollNo Test“ und läuft neben der echten App.
- Instagram: Der Reels-Knopf unten ist abgedunkelt und lässt sich nicht mehr antippen.
- Behoben: Startseite, Nachrichten und Profil wurden fälschlich geblockt, und Instagram schloss sich
  („Zum Beenden erneut tippen“).

- Vorbereitet: Sperrflächen auch für YouTube (Shorts-Knopf, Shorts-Reihe) und Shorts aus Playlists
  erlauben – wird aktiv, sobald die Diagnose die Element-Namen von YouTube zeigt.

- Instagram: Startseite beim Öffnen wählbar – „Für dich“ oder „Gefolgt“ (Standard). Gesperrt wird
  dabei nichts, man fängt nur auf der gewählten Seite an.
- „Regeln sperren“ ist jetzt standardmäßig aus.
- Wischen zwischen Status, Regeln und Diagnose klappt überall, auch über Kacheln und Schaltern.
- YouTube: Die Shorts-Reihe auf der Startseite ist abgedunkelt und lässt sich nicht antippen.
- Status-Seite: Einrichtungs-Liste prüft selbst, was noch fehlt (eingeschränkte Einstellungen,
  Blocker einschalten, Akku nicht einschränken) und führt mit einem Knopf an die richtige Stelle.
  Warnt, wenn ScrollNo und ScrollNo Test gleichzeitig aktiv sind.
- Instagram: Wischen Richtung Reels überspringt sie – von der Startseite geht es direkt zu den
  Nachrichten, von den Nachrichten direkt zur Startseite. Die Reels können dabei kurz zu sehen sein.
- YouTube: Shorts-Knopf in der unteren Leiste wird jetzt zuverlässig gefunden und abgedunkelt.
- Diagnose: Beim Start wird das alte Ergebnis gelöscht; unwichtige unsichtbare Elemente fallen weg,
  damit das Ergebnis nicht abgeschnitten wird.
- Instagram: Geschickte Reels werden zusätzlich am angezeigten Absender erkannt – zuverlässiger,
  auch wenn man ein Reel aus einer Benachrichtigung öffnet.
- YouTube: Der Shorts-Knopf unten ist abgedunkelt und lässt sich nicht mehr antippen.
- YouTube: Shorts, die du im Bereich „Du“ öffnest (z. B. aus Playlists), sind erlaubt.

### Einzelheiten
- Einrichtung: „Eingeschränkte Einstellungen“ über den App-Op `android:access_restricted_settings`
  (wenn nicht feststellbar: gilt als erledigt, sobald der Blocker läuft); Akku über
  `isIgnoringBatteryOptimizations`. Keine zusätzlichen Berechtigungen.
- Reels beim Wischen: `REELS_PEEK` = Reels-Bereich (`clips_viewer_*`) sichtbar und untere Tab-Leiste
  sichtbar → ohne Bestätigung auf den Tab hinter den Reels (Startseite ↔ Nachrichten); danach 1,5 s
  keine weitere Aktion, damit Instagram in Ruhe umschalten kann. (Ein dunkler Vorhang wurde getestet und
  auf Wunsch wieder entfernt.)
  Scroll-Ereignisse in Instagram werden dafür alle 80 ms geprüft.
- YouTube-Leiste: Knöpfe = äußerste antippbare Elemente in `pivot_bar`, egal wie tief verschachtelt.
- Shorts-Reihe: einzige Stelle, an der Text angesehen wird – nur der Vergleich mit „Shorts“
  (Absprache 16.12.2026). Fläche = erstes übergeordnetes Element der Überschrift, das die Kacheln enthält.
- Geschickte Reels: `sender_username_or_fullname` / `sender_profile_pic` im Player → erlaubt;
  Weiterwischen bleibt geblockt.
- Wischen: eigene Erkennung vor den Inhalten (`PointerEventPass.Initial`); klar waagerecht und
  mind. 48 dp → blättern. Senkrechtes Scrollen und Tippen bleiben unberührt.
- „Gefolgt“: beim Öffnen von Instagram auf den Titel tippen, dann den obersten Menü-Eintrag – ohne
  Texte zu lesen (die Einträge haben keine eigenen Namen, „Gefolgt“ steht oben). Nur einmal pro Öffnen.
- YouTube-Shorts-Knopf hat keinen eigenen Namen → Sperrfläche nach Position (2. Knopf in `pivot_bar`).
- YouTube-Playlists haben kein eigenes Merkmal → erlaubt sind Shorts, die bis 4 s nach dem
  ausgewählten Reiter „Du“ (`you_tab_border`) geöffnet werden. Das schließt den Verlauf dort ein.
- Shorts-Kacheln auf der YouTube-Startseite haben keine Element-Namen; dort bleibt es beim schnellen
  Zurückspringen.
- Sperrflächen allgemein: mehrere Flächen je App (`Rules.shieldIds`), wandern beim Scrollen mit.
- YouTube: Shorts, die aus einer Playlist geöffnet werden, sind erlaubt – auch Weiterwischen
  (`Rules.ytPlaylist`, noch leer).
- Erkennung zählt nur noch sichtbare Elemente; ein Reel-/Shorts-Player muss bildschirmfüllend sein.
  Instagram behält den Reels-Bildschirm unsichtbar im Hintergrund – das löste vorher Fehlalarme aus.
- Vor dem Blocken wird nach 0,2 s nochmal geprüft; danach 2 s lang kein weiteres „Zurück“.
- Sperrfläche über dem Reels-Knopf (Bedienungshilfen-Overlay, keine zusätzliche Berechtigung);
  verschwindet, sobald Instagram nicht mehr vorne ist.
- Diagnose sammelt jetzt 15 Sekunden lang bis zu 8 verschiedene Bildschirme, mit Merkmalen
  (unsichtbar, vollbild, ausgewählt, antippbar).
- Blocker als Bedienungshilfe; sieht nur Instagram und YouTube und dort nur technische Element-Namen.
- Reels aus dem Chat: erlaubt, wenn sie kurz nach einem offenen Chat geöffnet werden. Wischt man zum
  nächsten Reel, wird zurückgesprungen. Der Reels-Tab führt zurück zur Startseite.
- Nutzungszeit wird pro Sekunde gezählt, nur bei eingeschaltetem Bildschirm. Neuer Tag ab einstellbarer
  Uhrzeit (Standard 4:00 Uhr).
- Hürde „Warten“: Wartezeit läuft nur, solange man auf dem Bildschirm bleibt.
- Hürde „Satz abtippen“: Einfügen wird erkannt und zählt nicht.
- Nach geschaffter Hürde ist die App für eine einstellbare Zeit frei (Standard 5 Minuten).
- In den ersten 15 Minuten nach dem Einschalten sind die Regeln frei änderbar, danach mit 2 Minuten
  Wartezeit für 10 Minuten.
- Sperre der Regeln abschaltbar (Regeln → „Regeln sperren“). Einschalten geht jederzeit, Ausschalten nur,
  wenn die Regeln gerade offen sind.
- Sicherung der Regeln als Datei (speichern und laden).
- Diagnose: erfasst die Element-Namen eines Bildschirms zum Weitergeben, falls die Erkennung nach
  einem App-Update nicht mehr klappt.
- Hell- und Dunkel-Modus im TE-Stil.
