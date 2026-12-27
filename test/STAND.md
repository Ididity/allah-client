# Stand für das nächste Mal

Stand 27. Dezember, 21:40 Uhr. **Angehalten. Erst weitermachen, wenn es ausdrücklich gesagt wird.**
Online ist 1.9.21. 1.9.22 ist geschrieben, aber noch nicht online.

## Was 1.9.22 noch fehlt

1. Ganz neu und noch nicht getestet: Sind Inventar oder Kiste offen, wechselt kein Modul das Item in der Hand (`Eat.sorting`). Ausnahme wie beim Essen: Auto D-Hand.
   Dafür gibt es vier Prüfungen „wartet, solange das Inventar offen ist“, dann alle Modul-Prüfungen einmal (`q.sh <name> 0 133 -Dbench.module=true`).
2. Alles bauen und prüfen: `fertig22.sh`, `exe22.sh`, `gotest22.sh`, `schnell22.sh`. Mit dem Bau davor waren 26.4.1 und 1.21.11 als Mod und 26.3 injiziert sauber, der Rest war noch nicht dran.
3. Kurz Stun Slam und Spear (der Lauf `st22` in `rest22b.sh`) und Triple gegen Gegner in Bewegung, Nummern 2090 bis 2179. Bisher 77 von 87, die Fassung davor 80 von 87, wahrscheinlich Zufall.
4. README: Überschrift auf „Neu in 1.9.22“ und das mit dem offenen Inventar dazu. In `hoch22.sh` den Commit eintragen, aus dem gebaut wurde.
5. `hoch22.sh`, dann commit und push, dann `online22.sh`. `dist/` erst hochladen, wenn alles sauber war.

## Auftrag für das nächste Mal

Ziel: Triple, D-Tap und Auto Fullbox klappen auf echten Servern, ohne dass der Server Crystals oder Blöcke wegbuggt oder ghostet.

| Punkt | Stand |
| --- | --- |
| 1. Bei niedrigem Ping wieder so genau schätzen wie in 1.9.21, wann der Gegner nach dem Schlag abhebt | geschrieben und getestet, kommt mit 1.9.22 |
| 2. Ein einziger verspäteter Crystal darf die Verzögerung nicht lange verfälschen. Auch an Blockklicks messen, Ausreißer ignorieren, alte Werte früher vergessen | geschrieben und getestet, kommt mit 1.9.22 |
| 3. Lehnt der Server einen Block oder Crystal ab: merken, neu versuchen oder sauber abbrechen. Nichts darf nur bei einem selbst zu sehen sein | geschrieben und getestet, kommt mit 1.9.22 |
| 4. Stun Slam: Auf dem Weg zum Gegner soll die Bewegung ruhiger und natürlicher aussehen | offen |
| 5. Bewegungen allgemein ruhiger und natürlicher | offen. Nur, damit es besser aussieht. Der Client wird nicht darauf gebaut, einen Anti-Cheat zu umgehen |

Regeln: Triple höchstens 3 Crystals und normalerweise 2 Obsidian, D-Tap höchstens 2 Crystals, kein Airplace.

### Neu gewünscht am 27. Dezember

- Kein Itemwechsel, während man etwas anderes macht, zum Beispiel bei offenem Inventar: geschrieben, siehe oben. Beim Essen war es schon so.
- Platzieren, Schlag und Itemwechsel in der Reihenfolge eines normalen Bewegungs-Ticks senden: **wird nicht gebaut.** Daran erkennt der Anti-Cheat den Client, und fürs Spiel ändert es nichts: In allen vier Runden auf dem Server gab es keinen Geisterblock.

### Wunschliste, erst wenn es gesagt wird

- Tap-Anzeige zählt nur weiter, wenn beim Gegner wirklich ein Totem poppt
- Auto Fullbox, wenn man selbst drin steht: Cobwebs setzen, nach unten schauen und Obsidian darauf. Nur mit Gegner
- Mit Spear in der Hand immer erst Spear, dann Mace, nicht nur beim One-Hit
- Eigener Profil-Tab
- Stun Slam: menschlichere Bewegung auf dem Weg zum Gegner. Mit Spear immer als D-Tap, richtig getimt
- Duelle nicht mehr im Chat, mit Annehmen und Ablehnen
- Visuals auch sichtbar, wenn andere Mods installiert sind
- KI steuert Baritone und baut Makros. Der Anfang liegt im Zweig `ki-geparkt`, er gehört in keine Veröffentlichung

## Auf dem echten Server gemessen

Zwei echte Clients, Schwierigkeit schwer, volle Netherite-Rüstung, Rückstoß-Schutz 0.4. Beide Clients sind gleich weit weg, der Gegner fliegt also doppelt verspätet:

| Runde | Fassung | Ping | Triple, 3 Pops | D-Tap, 2 Pops | Fullbox zu | Geisterblöcke |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | vorher | 163 ms | 4 von 8 | 4 von 5 | 2 von 2 | 0 |
| 2 | vorher | 118 ms | 5 von 12 | 6 von 6 | 1 von 1 | 0 |
| 3 | fast 1.9.22 | 87 ms | 12 von 15 | 5 von 6 | 2 von 2 | 0 |
| 4 | 1.9.22 | 165 ms | 8 von 18 | 5 von 6 | 2 von 2 | 0 |

- Die geschätzte Verzögerung blieb in Runde 3 und 4 durchgehend richtig, vorher hing sie minutenlang zu hoch.
- In Runde 3 hielt der Client den gerade geheilten Gegner manchmal für fast tot und nahm zu schwache Crystals. Daran lagen alle vier Fehlversuche. Behoben (`Life`), in Runde 4 stimmte das Leben in jedem Kampf.
- Der Ping ist jedes Mal anders, weil die Rechner von GitHub woanders stehen. Runden mit verschiedenem Ping darum nicht direkt vergleichen.

## Was bei hohem Ping noch fehlt

Runde 4, 165 ms: Die Fehlversuche haben keine gemeinsame Ursache mehr.

- Der Crystal steht, aber der Gegner fliegt anders als gerechnet, und er wird nicht mehr gesprengt (Triple 1, 3, Sprung 1, 4).
- Gerechnet war ein Pop, angekommen ist zu wenig (Triple 6, 10, 11, 13).
- Der erste Crystal hätte ihn nicht gepoppt, darum wurde keiner gesetzt (Triple 4, 12, D-Tap 1).

Noch nicht angefasst: Aus weniger als einem halben Block Abstand noch einmal schlagen hilft fast nie (`werkzeug/nah.py`), und wenn kein Crystal geht,
schlägt er manchmal fünf- oder sechsmal hintereinander (`Crystal.retry`, `outlook`).

## Am Prüfstand und in echter Zeit

| Prüfung | 1.9.22 | vorher |
| --- | --- | --- |
| Echte Zeit, 20 ms, 3 Pops (`werkzeug/lkvgl.sh`) | 30 von 32 | 1.9.21: 59 von 62 |
| Stehender Gegner, Triple | 58 von 59 | 57 von 59 |
| Hoher Ping, Triple | 55 von 59 | 53 bis 56 von 59 |
| Erste Antwort hängt (`-Dbench.erster=true`) | 56 von 59 | 52 von 59 |
| Server lehnt 12 % der Klicks ab (`-Dbench.nein=0.12`) | 57 von 59 | 44 von 59 |
| dasselbe bei hohem Ping | 52 von 59 | 41 von 59 |
| D-Tap, Server lehnt 12 % ab | 59 von 59 | |

- In echter Zeit nur auf ruhigem Rechner messen, mindestens zweimal 16 Kämpfe.
- Prüfungen im Spiel nie gleichzeitig mit dem Prüfstand laufen lassen: Der Speicher reicht nicht, dann fallen sie um, obwohl alles stimmt.
- „Crystal Makro, mit Crystal-Timing, dazu mein Schwert“ fällt am Prüfstand durch, mit der Fassung davor genauso. Noch nicht untersucht.

## Servertest

- Wieder starten: `test/fern/zweig.sh`, `los.sh`, `warte.sh` (Adresse und Namen stehen absichtlich nicht drin). Der private Schlüssel und das Passwort der Test-Accounts liegen nur in der Ablage. Ist die weg, braucht es ein neues Schlüsselpaar und neue Namen.
- Aufräumen, wenn alles fertig getestet ist: Workflow, `test/fern` und die Zweige `servertest-ergebnis` und `servertest-mod`. Daran erinnern, dem Test-Account OP wieder wegzunehmen.
