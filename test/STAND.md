# Stand für das nächste Mal

Stand 27. Dezember, Version 1.9.22 (Quelltext fertig, gebaut aus Commit 7912f8a).

## Was auf dem echten Server herauskam

Zwei Runden mit zwei echten Clients, Schwierigkeit schwer, volle Netherite-Rüstung, Rückstoß-Schutz 0.4:

| Runde | Ping | Triple, 3 Pops | D-Tap, 2 Pops | Fullbox zu |
| --- | --- | --- | --- | --- |
| 1 | 163 ms | 4 von 8 | 4 von 5 | 2 von 2 |
| 2 | 118 ms | 5 von 12 | 6 von 6 | 1 von 1 |

- Nie mehr als 3 Crystals beim Triple und 2 beim D-Tap. Keine Geisterblöcke.
- In Runde 2 gingen die ersten sieben Triples gar nicht und danach alle fünf hintereinander, an denselben Stellen.

## Warum es manchmal gar nicht ging

Es hängt fast nur daran, mit welcher Verzögerung der Client rechnet (`Spots.ping()`, in Ticks):

| geschätzt | Kämpfe | alle Pops |
| --- | --- | --- |
| 2 bis 3 | 21 | 18 |
| 4 bis 5 | 10 | 1 |

(Kämpfe, in denen der Wert wechselte, zählen dort, wo er die meiste Zeit stand.)

Der Client misst die Verzögerung nur an eigenen Crystals. Kommt der erste durch einen Hänger spät an, glaubt er 1200 Ticks lang
an 4 oder 5 statt 2 oder 3. Damit findet er für den ersten Crystal keinen Platz mehr, setzt keinen und misst darum auch nicht neu.
Nach genau diesen 1200 Ticks ging es in Runde 2 wieder.

## Als Nächstes

1. `Spots.ping()`: auch an den Antworten auf Blockklicks messen (die kommen immer, `handleBlockChangedAck`), einem einzelnen
   Ausreißer nicht glauben, alte Werte viel früher vergessen. Danach dieselben zwei Runden auf dem Server wiederholen.
2. Nicht so nah an ihn heranlaufen: Schlägt der Client aus weniger als einem halben Block Abstand noch einmal, findet er danach
   fast nie einen Platz (Auswertung: `bench/werkzeug/nah.py`).
3. Nicht fünf- oder sechsmal nur schlagen, wenn kein Crystal geht (`Crystal.retry`, `outlook`: „Neuer Schlag brächte“ ist bei hohem Ping zu gut geschätzt).

## Gemessen am Prüfstand

- D-Tap wie beim Üben mit dem stehenden Gegner: 59 von 59, Triple 57 von 59.
- Triple bei hohem Ping: 220 von 236 mit dem jetzigen Stand, 223 von 236 mit dem davor. Der Unterschied ist Zufall.
- Prüfungen im Spiel nie gleichzeitig mit dem Prüfstand laufen lassen: Der Speicher reicht nicht, dann fallen sie um, obwohl alles stimmt.
