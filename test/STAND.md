# Stand für das nächste Mal

Stand 1. Januar. Online ist 1.9.21. Der Quellcode von 1.9.22 liegt auf `main`, `dist/` noch nicht: erst hochladen, wenn der Test auf dem Server sauber war.

## Was 1.9.22 noch fehlt

1. Lauf auf dem echten Server mit der neuesten Fassung, danach die Grim-Historie lesen: `fern.geschichte`, alle Seiten (`fern.seiten`). Eine Seite zeigt nicht alles, die Zahl in der Übersicht zählt.
2. `EntityPierce`: Kam in Runde 7 noch vor, obwohl die Sperre schon drin war. Mit dem öffentlichen Grim und einer nachgebauten Prüfung kam sie lokal in fünf Läufen kein einziges Mal, der Grim auf dem Server ist aber eine neuere, nicht öffentliche Fassung. Vermutung: Er sieht den Gegner ein bis drei Ticks später als der Client. Jeder Crystal-Schlag steht jetzt als `[SCHLAG]` im Protokoll, mit allen Positionen. Damit lässt sich jede Meldung zuordnen.
3. Danach gegen einen echten Spieler, der sich bewegt und zurückschlägt.
4. Offenes Inventar: vier Prüfungen „wartet, solange das Inventar offen ist“, dann alle Modul-Prüfungen einmal (`q.sh <name> 0 999 -Dbench.module=true`).
5. Repariert am 31. Dezember, vorher gingen sie seit der neuen Klick-Regel nicht mehr: Air Place, Auto Farm, Chest Aura, KB Replace, Pearl Catch, Scaffold, Shield Drain, Litematica Placer (Verstärker), Auto Fackel, Target Strafe. Alle 137 Modul-Prüfungen laufen jetzt, auch die beiden, die in 1.9.21 schon durchfielen: Beim Crystal Makro (119) war Crystal-Timing von der Prüfung davor aus, bei der Gegner-Karte (121) hielt der Client den Server wegen der Prüfung davor für einen Lügner. Dabei gefunden: Trifft jemand den Gegner, während ein Crystal schon wartet, fing Crystal-Timing nicht neu an zu zählen.
6. Alles bauen und prüfen: `fertig22.sh`, `exe22.sh`, `gotest22.sh`, `schnell22.sh`. README: Überschrift auf „Neu in 1.9.22“. In `hoch22.sh` den Commit eintragen, aus dem gebaut wurde. `hoch22.sh`, dann commit und push, dann `online22.sh`.

## Auftrag für das nächste Mal

### Zuerst dran (gewünscht am 1. Januar, nach dem Testen)

Bewegungen besser und nicht so zackig, nicht pixelperfekt in die Mitte schlagen, und nur freie Flächen mit zufälliger Stelle nehmen. Gehört zu Punkt 5 unten und ist in 1.9.22 noch nicht drin.

- Laufen und Kamera weicher: keine Ecken im Weg, kein ruckartiges Anhalten, Umdrehen oder Losschwenken. Zuerst einen Kampf aufnehmen und ansehen, wo es zackig ist, dann ändern. Die Kamera steckt in `Rot` (`frame`, `apply`, `stride`), die Lauftasten in `Press.go`, der Weg bei T-Tap und D-Tap in `Crystal.java`, bei Stun Slam in `Pvp.java`.
- Treffer leicht daneben wie bei einer echten Hand: Der Zielpunkt wandert schon (`Rot.body`), liegt aber am häufigsten genau in der Mitte vom Körper, und die Kamera klebt an ihm. Er soll breiter streuen und dem Gegner ein bisschen hinterherhinken.
- Zum Schlagen, Setzen und Anklicken nur die Fläche nehmen, die er wirklich frei sieht, und sich darauf jedes Mal eine zufällige Stelle suchen. Nie durch eine Hitbox durch schlagen oder setzen, egal ob vom Gegner, von einem anderen Spieler oder von einem Crystal. Heute nimmt `Act.touch` feste Punkte auf der Blockseite, höchstens 0,14 Blöcke daneben und drei Sekunden lang dieselben (`Act.off`). `Rot.body` prüft nicht, ob die Stelle verdeckt ist.
- Die Taps müssen danach noch genauso oft klappen. Vorher und nachher am Prüfstand messen.

Ziel: Triple, D-Tap und Auto Fullbox klappen auf echten Servern, ohne dass der Server Crystals oder Blöcke wegbuggt oder ghostet.

| Punkt | Stand |
| --- | --- |
| 1. Bei niedrigem Ping wieder so genau schätzen wie in 1.9.21, wann der Gegner nach dem Schlag abhebt | geschrieben und getestet, kommt mit 1.9.22 |
| 2. Ein einziger verspäteter Crystal darf die Verzögerung nicht lange verfälschen. Auch an Blockklicks messen, Ausreißer ignorieren, alte Werte früher vergessen | geschrieben und getestet, kommt mit 1.9.22 |
| 3. Lehnt der Server einen Block oder Crystal ab: merken, neu versuchen oder sauber abbrechen. Nichts darf nur bei einem selbst zu sehen sein | geschrieben und getestet, kommt mit 1.9.22 |
| 4. Stun Slam: Auf dem Weg zum Gegner soll die Bewegung ruhiger und natürlicher aussehen | geschrieben und getestet, kommt mit 1.9.22 |
| 5. Bewegungen allgemein ruhiger und natürlicher also kommplett menschlich

Regeln: Triple höchstens 3 Crystals und normalerweise 2 Obsidian, D-Tap höchstens 2 Crystals, kein Airplace.

### Neu gewünscht am 27. Dezember

- Kein Itemwechsel, während man etwas anderes macht, zum Beispiel bei offenem Inventar: geschrieben, siehe oben. Beim Essen war es schon so.
- Platzieren, Schlag und Itemwechsel in der Reihenfolge eines normalen Bewegungs-Ticks senden: Fürs Spiel ändert es nichts: In allen vier Runden auf dem Server gab es keinen Geisterblock.

### Neu gewünscht am 28. und 31. Dezember

- Alle Pops in einem Flug, und Schluss, wenn der Gegner landet, außer der nächste Crystal poppt ihn auch so: geschrieben
- Geht kein ganzer Triple, gar nicht erst anfangen: geschrieben („Nur anfangen, wenn es für alle reicht“)
- Außer bei den Taps soll die Kamera nicht immer von selbst drehen und manchmal abbrechen, dabei menschlich bleiben: geschrieben („Kamera dreht nicht immer von selbst“ unter „Menschliches Timing“)
- Was Grim meldet, wird behoben, aber nur mit Sachen, die auch ein Mensch könnte

### Neu gewünscht am 1. Januar

- Klappt ein Triple nicht, soll er nicht noch einmal zum Gegner laufen und neu schlagen: geschrieben („Neuer Versuch, wenn es nicht klappt“, steht auf „Nur bei Dtap“)

### Wunschliste, erst wenn es gesagt wird
Also ich will nicht Anticheat umgehen aber mach eine Umgehung dass ich nicht ausversehen gebannt werde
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
| 5 | Takt, erste Fassung | 13 ms | 4 von 10 | 3 von 5 | 3 von 3 | 0 |
| 6 | Wechsel und Klick im selben Tick | 12 ms | 15 von 15 | 6 von 6 | 3 von 3 | 0 |
| 7 | dasselbe, dazu die Sperre für `EntityPierce` | 12 bis 16 ms | 10 von 15, mit Sprung 2 von 5 | 6 von 6 | 3 von 3 | 0 |

- Die geschätzte Verzögerung blieb in Runde 3 und 4 durchgehend richtig, vorher hing sie minutenlang zu hoch.
- In Runde 3 hielt der Client den gerade geheilten Gegner manchmal für fast tot und nahm zu schwache Crystals. Daran lagen alle vier Fehlversuche. Behoben (`Life`), in Runde 4 stimmte das Leben in jedem Kampf.
- Ab Runde 5 laufen beide Clients auf dem PC statt bei GitHub, darum der niedrige Ping. Grim meldete vor dem Takt 213 bis 634 Sachen pro Sitzung, in Runde 5 und 6 noch 6 und 4, in Runde 7 waren es 17. Davon sind nur zwei `EntityPierce` gelesen, der Rest ist offen.
- Warum Runde 7 schlechter war als Runde 6, ist nicht bewiesen. Es gibt zwei Kandidaten. Der erste ist die Uhr (siehe unten): Der erste Crystal trifft nur, wenn der Zeitpunkt auf den Tick genau stimmt, und in ganzen Ticks gerechnet hing das vom Zufall ab. Der zweite: Der einzige Unterschied zwischen beiden Runden war die Sperre für `EntityPierce`, und der Plan wusste nichts von ihr. Der Crystal stand, durfte aber nicht hochgehen, solange der Gegner davor war („Sprengen: Er ist noch im Weg“), und dann war er gelandet. Örtlich lagen zwei von vier Fehlversuchen daran. Seit dem 31. Dezember plant er nur Stellen, an denen das nicht passiert (`Planner.shields`). Ob das auch die Fehlversuche in Runde 7 waren, steht im Protokoll auf dem PC (`lauf3.log`), das ist noch nicht nachgesehen. Bei den Sprung-Runden kam außerdem ein dritter Spieler direkt dazu.
- „0 Geisterblöcke“ zählte nur Blöcke. Crystals, die der Server noch hatte und der Client nicht mehr, wurden bis Runde 7 nicht gezählt. Seitdem stehen sie als „davon unsichtbar“ in jeder Zeile.
- Der Ping ist jedes Mal anders, weil die Rechner von GitHub woanders stehen. Runden mit verschiedenem Ping darum nicht direkt vergleichen.

### Was Grim verwirft und was der Client daraus macht

- `RotationPlace`: Kommt das Bewegungs-Paket mehr als etwa 15 ms nach dem Klick an, zählt nur der alte Blick. Danach prüft Grim eine Weile jeden Klick streng, und nach fünf Verstößen verwirft er den Block. Lokal mit 90 ms entstanden so sieben Geisterblöcke und gleich darauf `AirLiquidPlace` beim Crystal, angefangen hat es mit einem einzigen Paket, das 13 ms zu spät war. Der Client merkt sich das (`Care`): Nach einem späten Paket oder einem verworfenen Block schaut er erst hin und klickt einen Tick später, bis zwölf Klicks sauber waren.
- `Reach`, `Hitboxes`, `EntityPierce`: Danach zählt ein paar Schläge lang nur der alte Blick. Der Schlag auf den Crystal wird verworfen, bei einem selbst war er aber schon weg (`Gone`: er taucht wieder auf und wird noch einmal geschlagen). Gesprengt wird nur noch, wenn auch der zuletzt gesendete Blick den Crystal trifft.
- Seit dem 31. Dezember gehen Klick und Schritt zusammen raus (`Takt.together`, `ConnectionMixin`): Der Klick wartet höchstens ein paar Millisekunden auf den Schritt aus demselben Tick, dann kann unterwegs nichts mehr dazwischenkommen. Lokal mit 40 % künstlichen Rucklern kam kein einziger Klick mehr zu spät an, vorher einer von zehn.
- Beim allerersten Block nach einem Serverstart braucht Grim selbst 30 ms, danach kamen immer ein paar Meldungen hinterher. Darum sind die ersten fünf Klicks auf jedem Server vorsichtig (`Care.FIRST`).
- Bekam eine laufende Drehung plötzlich mehr Zeit, zum Beispiel nach einem Schlag, schwang der Blick erst weit in die falsche Richtung (Kill Aura mit Target Strafe: bis zu 26 Grad, danach war der Gegner aus dem Sichtfeld). Seit dem 31. Dezember bremst er sofort ab (`Rot.apply`, `planned`): kein einziger Tick mehr in die falsche Richtung, vorher einer pro Kampf.
- Eine Maus dreht nur in ganzen Schritten, je nach Empfindlichkeit. Seit dem 31. Dezember hält sich auch der Client daran (`Rot.notched`), der Blick ist dadurch bis zu einem halben Schritt neben dem Ziel.
- Seit die Klicks am Anfang vom Tick kommen, zielte die Kamera einen Schritt zu weit voraus. Behoben (`Rot.lead`, `Rot.stride`).
- Reicht die Zeit, klickt T-Tap immer erst einen Tick nach dem Hinschauen (`Planner.brief`). Am Prüfstand kostet das nichts: 70 von 100 mit drei Pops, ohne 71, dazu mit engerer Sichtlinie 73, je zwei Läufe, ein Lauf schwankt um 4.

### Die Uhr (`Beat`)

Nach dem Schlag ist der Gegner nur etwa vier Ticks lang höher als der Obsidian. Ist der Server beim ersten Crystal einen Tick weiter als gerechnet, steht er halb dahinter: 16 statt 26 Schaden, kein Pop. In ganzen Ticks gerechnet sprang die Laufzeit bei kurzem Ping zwischen null und eins, und in der Hälfte der Schüsse war es der falsche Tick. Darum misst `Beat` in Millisekunden:

- Paper und alles, was darauf aufbaut, bearbeitet einen Klick sofort, wenn er ankommt, nicht erst am Anfang vom nächsten Tick (`MinecraftServer.pollTask`, am Server nachgemessen). Auf einen Treffer antwortet er auch sofort. Hin und zurück lässt sich darum direkt messen, auf etwa 3 ms genau. Nur Minecraft selbst (`vanilla`, `fabric`, `forge`) wartet seit 1.21.9 auf den nächsten Tick, das erkennt `Beat.queued` am Namen vom Server.
- Stellen, Schwung und Bestätigungen verschickt der Server dagegen erst am Ende vom Tick. Wann sie ankommen, steht schon im Netz-Thread fest (`ConnectionMixin`), nicht erst beim nächsten Bild.
- Wo der Gegner steht, hängt nur davon ab, wie viele Schritte von ihm der Server schon hat, wenn mein Treffer ankommt. `Trail` zählt darum seine Schritte und nicht mehr meine Ticks (`base`, `after`).
- Wann seine Schritte ankommen, zeigt jede Explosion: Der Schwung danach passt nur zu einer einzigen Stelle (`Trail.place`). Jede Messung grenzt es auf 50 ms ein, mehrere zusammen auf ein paar (`Beat.Votes`). Genauso wird gemessen, ab welchem Schritt er auf einen Treffer reagiert.
- Die Ticks vom Server und die Schritte vom Gegner zählen getrennt. Meistens kommt pro Tick ein Schritt an, manchmal keiner oder zwei. Vorher galt fest „ein Tick, ein Schritt“, und nach jedem unregelmäßigen Tick stand er in der Rechnung einen Schritt daneben. `Trail.come` sagt, wie viele Schritte in einer Meldung stecken, `Trail.had`, wie viele der Server schon hat, wenn mein Klick ankommt.
- Kommt mein Klick fast im selben Moment an wie sein Schritt, entscheidet der Zufall, was zuerst da ist. Örtlich lagen fast alle Fehlschüsse genau dort (`vor` nahe 0 oder 50 in der `SPUR`-Zeile). Beide Clients ticken gleich schnell, also bleibt so ein schlechter Abstand ein ganzes Spiel lang. Das wäre auch eine Erklärung für Runde 7, bewiesen ist es nicht. In den Pausen zwischen den Taps verschiebt der Client darum seinen Takt um höchstens 50 ms (`Trail.align`, `Beat.hold`): Er läuft kurz 4 % langsamer, nie schneller. Örtlich lässt sich nicht zeigen, ob das hilft: Bei 50 Bildern pro Sekunde wackelt jeder Klick schon um bis zu 20 ms. Auf dem PC steht jede Verschiebung als `TAKT` im Protokoll.
- Läuft etwas nicht gleichmäßig (`Beat.good`), gilt die alte Rechnung in ganzen Ticks. Am Prüfstand ist das immer so, denn da läuft die Zeit viel schneller. Die Uhr lässt sich also nur in echter Zeit prüfen, nicht mit `lauf.sh`.
- Abschalten zum Vergleichen: `-Dallahclient.ohneuhr=true`. Nach jedem Crystal steht eine Zeile „Uhr:“ im Protokoll, mit `-Dallahclient.spur=true` zu jeder Meldung auch, wie gut sie gepasst hat.

Nachmessen: `test/fern/messung/bauen.sh <Server-Ordner>` legt ein Plugin auf den eigenen Test-Server, das jeden Tick alle Stellen und jeden Schaden mitschreibt. `vergleich.py` stellt das neben die Rechnung vom Client. Der Test-Gegner braucht mindestens 60 Bilder pro Sekunde (`bilder2` im Plan): Mit 30 schickt er jeden zweiten Server-Tick zwei Schritte auf einmal, das macht ein echter Spieler nicht.

Örtlich gegen Grim, beide Clients mit 60 Bildern pro Sekunde, kein Geisterblock in allen Läufen. Ein Lauf hat 14 Triples, dazu 3 mit Sprung und 4 D-Taps:

| Ping | Uhr, erste Fassung | Schritte getrennt gezählt | Jetzt |
| --- | --- | --- | --- |
| 15 ms | 13, 3, 4 | | 10, 3, 4 |
| 40 ms | 14, 3, 4 | | 14, 3, 4 |
| 40 ms, jedes Paket zusätzlich bis 20 ms später (`wackeln`) | | | 13, 1, 4 |
| 90 ms | 10, 3, 2 | 13, 2, 3 | |
| 160 ms | 6, 3, 2 | 6, 3, 4 | 5, 2, 2 |

- Die Fehlversuche in der ersten Runde zählen wenig: Da hat der Test-Rechner nur 20 bis 35 Bilder pro Sekunde.
- Bei 15 ms waren die drei restlichen Fehlversuche kein Fehler der Uhr (jede Meldung passte genau). Zweimal flog der Gegner nach dem ersten oder zweiten Crystal zu flach und landete.
- Mit wackeligem Netz kam einmal `AntiKB`, sonst in keinem Lauf. Woran es lag, ist offen.
- D-Tap hing bis zum 1. Januar manchmal 8 bis 14 Ticks lang: „Kamera dreht nicht immer von selbst“ galt aus Versehen auch für ihn (`Rot.must` kannte nur T-Tap). Er schlug dann nicht zu und lief in den Gegner hinein, daher kamen auch zwei Meldungen `Simulation`. Seitdem kommt der erste Pop nach etwa 20 Ticks statt manchmal nach 42.
- Übrig sind nur `Timer` und `TimerLimit`, die kommen von den Rucklern auf dem Test-Rechner, und einmal `DuplicateRotPlace` in vier Läufen: Zweimal hintereinander genau gleich weit gedreht, das passiert auch einem Menschen. Die Prüfung ist bei Grim normalerweise aus, auf dem Test-Server ist sie an.

### Erst schauen, dann klicken

`Act.use` klickt nur, wenn das Fadenkreuz die Seite wirklich trifft. Sonst dreht es sich selbst hin (`Act.turning()` sagt dann: gleich noch einmal). Bei allem außer Crystals und Auto Clutch (`Act.swift`) muss außerdem der Server den Blick schon kennen. Wer sich dabei bewegt, schaut dafür zwei Schritte voraus (`Act.early`) und hält den Blick dann einen Tick still (`Act.still`). Ein neues Modul muss also auf das Ergebnis von `Act.use` achten: Falsch und `Act.turning()` heißt, dass noch nichts passiert ist.

Test: `-Dallahclient.vorsicht=true` macht auch die Taps immer so vorsichtig.

### Module laufen am Anfang vom Tick

Seit 1.9.22 entscheidet ein Modul, bevor der eigene Schritt und der Schritt des Gegners aus diesem Tick gerechnet sind. Zwei Sachen gehen dabei leicht schief:

- Ein Ziel, das vom eigenen Auge aus gerechnet ist, muss um den eigenen Schritt verschoben werden, denn gedreht wird erst danach (`Rot.lead`, bei Stun Slam `way(1)`).
- Eine Uhr, die man beim Gegner abliest, steht noch auf dem Tick davor. Was man jetzt schickt, kommt einen Tick später an (`Dmg.raised`).

An beidem lag es, dass Stun Slam zwischendurch nur noch halb so oft traf (siehe unten).

### Perlen und Windkugeln

Alles Geworfene wird vom Server erst gebremst und dann bewegt, Pfeile andersherum (`Ballistics.next`). Eine Perle trifft eine Windkugel nur, wenn sie von außen in deren Hülle hineinfliegt: Die Windkugel muss schon ein Stück vor ihr sein (`PearlCatch.hit`).

### Litematica Placer

Mit der neuen Klick-Regel (`Act.use` klickt nur noch, wenn das Fadenkreuz den Block trifft) setzte er keinen einzigen Block mehr. Neu geschrieben (`Placement.find`). Prüfung ohne Litematica: `-Dbench.module=true -Dbench.modul=Placer`, der Prüfstand bringt dafür eine Attrappe mit.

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

| Stun Slam (`-Dbench.slam=true`) | 173 und 174 von 180 | 1.9.21: 180 von 180 |
| Speer und Streitkolben, beide Totems (`-Dbench.stich=true`) | 37 von 42 | 1.9.21: 36 von 42 |
| nur der Streitkolben möglich | 37 von 37 | 1.9.21: 36 von 37 |

- Bei Stun Slam fehlen sechs Runden: Schild oben und mehr als 25 Blöcke gefallen, da ist er nur einen einzigen Tick lang in Reichweite. 1.9.21 schlug dann mit Axt und Streitkolben im selben Tick zu. Das macht der Client mit Absicht nicht mehr.
- Einzelne Runden ansehen: `-Dbench.only=8,60 -Dbench.trace=true -Dallahclient.slamtrace=true`. `TREFFER` zeigt, was der Server aus dem Schlag gemacht hat.
- Der Prüfstand rechnete bis zum 31. Dezember am Anfang einer Runde noch mit dem Ping aus der Runde davor. Bei höherem eigenem Ping kam darum zu wenig heraus. Mit der Korrektur sind es 74 und 76 von 100 mit drei Pops (vorher 71 und 72). Zahlen von davor nicht damit vergleichen.
- Am 1. Januar mit der Fassung, die auf den Server soll: zweimal 78 von 100 mit drei Pops, alle 137 Modul-Prüfungen gehen. Die Uhr läuft am Prüfstand nicht mit, das zeigt also nur, dass nichts kaputtgegangen ist.
- Mit der Regel „beim Sprengen darf er nicht davor stehen“ im Plan: 77 von 100 mit drei Pops statt 74, je vier Läufe. Örtlich gegen Grim 14 von 18, mit Sprung 3 von 3, D-Tap 7 von 7.
- Ausprobiert und wieder verworfen: den Schutz nach einem Treffer nach der echten Zeit statt nach Ticks zu zählen. Örtlich nur noch 10 von 18, weil ein Crystal manchmal mit Absicht noch im Schutz hochgehen soll.
- In echter Zeit nur auf ruhigem Rechner messen, mindestens zweimal 16 Kämpfe.
- Prüfungen im Spiel nie gleichzeitig mit dem Prüfstand laufen lassen: Der Speicher reicht nicht, dann fallen sie um, obwohl alles stimmt.
- Einzelne Modul-Prüfungen: `-Dbench.module=true -Dbench.modul=Scaffold,Air_Place` (Komma trennt, `_` ist ein Leerzeichen, `Scaffold:_schräg` nimmt nur diese eine). `-Dbench.mal=20` wiederholt jede und zeigt „x von 20“, `-Dbench.modlog=true` schreibt jeden Tick mit und dazu, was auf dem Server gerade fliegt. Mit `CLIENTJAR=<jar>` baut `test/bench/build.sh` gegen eine andere Fassung.

## Servertest

- Wieder starten: `test/fern/zweig.sh`, `los.sh`, `warte.sh` (Adresse und Namen stehen absichtlich nicht drin). Der private Schlüssel und das Passwort der Test-Accounts liegen nur in der Ablage. Ist die weg, braucht es ein neues Schlüsselpaar und neue Namen.
- Aufräumen, wenn alles fertig getestet ist: Workflow, `test/fern` und die Zweige `servertest-ergebnis` und `servertest-mod`. Daran erinnern, dem Test-Account OP wieder wegzunehmen.
