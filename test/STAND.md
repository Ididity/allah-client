# Stand für das nächste Mal

Stand 27. Dezember. Online ist 1.9.21. **1.9.22 ist noch nicht veröffentlicht**, weil das Triple in echter Zeit bei niedrigem Ping schlechter ist als vorher.

## Was 1.9.22 noch aufhält

Triple in echter Zeit gegen den stehenden Übungsgegner, 20 ms Ping (`werkzeug/lkvgl.sh`), Kämpfe mit 3 Pops:

| Version | 3 Pops | Abheben einen Tick zu spät geschätzt |
| --- | --- | --- |
| 1.9.21 | 46 von 48 in drei Läufen | 0 von 48 |
| 1.9.22 | 11 von 16 | 7 von 16 |

In allen fünf Kämpfen mit nur 2 Pops nahm der Client einen Tick nach dem Schlag an, dass der Gegner erst einen Tick später abhebt.
Der erste Crystal geht dann zu spät hoch: gerechnet 26 Schaden, angekommen 15. Mit höchstens 3 Crystals fehlt danach ein Pop.
Neu seit 1.9.21 ist dort der Takt nach den Meldungen vom Server (`Spots.lead()`, `Spots.way()`, `Trail.felt`). Der Prüfstand zeigt das nicht,
weil Client und Server dort im Gleichschritt laufen. Alles andere an 1.9.22 ist geprüft und in Ordnung.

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

1. Das Abheben bei niedrigem Ping wieder so genau schätzen wie in 1.9.21, dann `lkvgl.sh` mit mindestens zweimal 16 Kämpfen.
2. `Spots.ping()`: auch an den Antworten auf Blockklicks messen (die kommen immer, `handleBlockChangedAck`), einem einzelnen
   Ausreißer nicht glauben, alte Werte viel früher vergessen. Danach dieselben zwei Runden auf dem Server wiederholen.
3. Nicht so nah an ihn heranlaufen: Schlägt der Client aus weniger als einem halben Block Abstand noch einmal, findet er danach
   fast nie einen Platz (Auswertung: `bench/werkzeug/nah.py`).
4. Nicht fünf- oder sechsmal nur schlagen, wenn kein Crystal geht (`Crystal.retry`, `outlook`: „Neuer Schlag brächte“ ist bei hohem Ping zu gut geschätzt).

## Gemessen am Prüfstand

- D-Tap wie beim Üben mit dem stehenden Gegner: 59 von 59, Triple 57 von 59.
- Triple bei hohem Ping: 220 von 236 mit dem jetzigen Stand, 223 von 236 mit dem davor. Der Unterschied ist Zufall.
- Prüfungen im Spiel nie gleichzeitig mit dem Prüfstand laufen lassen: Der Speicher reicht nicht, dann fallen sie um, obwohl alles stimmt.

## Danach

- Alle Prüfungen für die Veröffentlichung noch einmal (`werkzeug/fertig22.sh`, `rest22b.sh`, `hoch22.sh`, `online22.sh`), dann in der README die Überschrift wieder auf „Neu in 1.9.22“ stellen.
- Servertest aufräumen: Workflow, `test/fern` und die Zweige `servertest-ergebnis` und `servertest-mod`. Daran erinnern, dem Test-Account OP wieder wegzunehmen.
