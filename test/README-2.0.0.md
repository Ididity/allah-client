# Method Client

Client für Minecraft 1.21.11, 26.2, 26.3, 26.4 und 26.4.1. Der Injector findet laufende Spiele und holt den Client live hinein und wieder heraus, ohne Neustart. Geht mit normalem Minecraft und mit Fabric, nicht mit Forge, NeoForge oder Quilt.

## Benutzen (Windows)

1. Minecraft starten wie immer.
2. [`dist/MethodInjector.exe`](dist/MethodInjector.exe) herunterladen und starten. Es öffnet sich ein eigenes Fenster, kein Browser. Mit „Installieren“ liegt Method Client als App auf dem Desktop und im Startmenü. Das laufende Spiel erscheint von selbst, die Version wird erkannt.
3. „Injizieren“ klicken. Im Spiel öffnet die rechte Umschalttaste das Menü.
4. „Entfernen“ stellt den Originalcode von Minecraft wieder her.

Ohne Injizieren ist der Client aus. Nach einem Neustart des Spiels ist er weg. Geht die App zu, egal wie, wird der Client innerhalb von ein paar Sekunden von selbst aus dem Spiel entfernt.

Wer den Client lieber fest installiert: Die einzelnen Fabric-Jars liegen in [`dist/mods`](dist/mods). Nötig sind Fabric Loader ab 0.19.3 und die Fabric API.

Die EXE ist nicht signiert. Getestet ist sie unter Wine mit dem Windows-Minecraft 26.4.1, noch nicht auf einem echten Windows.

Wer schon den Allah Client hat: Der heißt ab 2.0.0 Method Client, die alte App holt sich das Update von selbst. Ihre Datei heißt danach trotzdem noch „Allah Client“, mit „Installieren“ kommt die neue dazu. Minecraft einmal neu starten, sonst bleibt im laufenden Spiel die alte Fassung.

Deinstallieren: den Ordner `%LOCALAPPDATA%\Programs\Method Client` und die zwei Verknüpfungen löschen.

## Aussehen

- Farbe: im großen Menü unten links auf „Farbe“ klicken. Acht Farben zum Anklicken, dazu eine eigene und ein Regenbogen. Alles richtet sich danach, auch Himmel, Landschaft und App.
- Stil: im großen Menü unten rechts umschalten zwischen „Method“ (neu), „Cyber“ (Neon) und „Allah“ (die Wüste von früher).

## Server

- 2b2t: alle Module laufen sofort.
- Andere Server: Vor dem Beitritt oder beim Injizieren kommt eine Warnung. Nach dem Bestätigen laufen alle Module. Viele Server bannen dafür.
- HugoSMP, HugoPvP, Realms und die eigene Sperrliste: Cheat-Module bleiben aus.

## MethodAFK

Der rechte Reiter in der App (nur Windows). Er hält ein oder mehrere Konten ohne Minecraft-Fenster auf einem Server, die Version erkennt er selbst. Darin sind keine Cheats:

- Konten einzeln oder alle starten und stoppen, mit Abstand beim Beitreten, neu verbinden nach einem Rauswurf, wiederbeleben nach dem Tod
- Befehl für den Unterserver, `/home` beim Beitreten, von Hand oder alle paar Minuten
- Blick festhalten, Rechtsklick halten, schleichen, Platz in der Leiste
- automatisch verkaufen über ein Menü wie `/sell`, auf Wunsch nur bestimmte Sachen
- Chat lesen und schreiben, auch an alle Konten; Warnung bei Tod oder Ortswechsel
- Einstellungen für alle Konten übernehmen oder als Text kopieren, ohne Kontodaten

Die Anmeldung läuft über einen Code auf der Seite von Microsoft, das Passwort sieht die App nie. Gemerkt wird nur ein Schlüssel, den Windows für den eigenen Benutzer verschlüsselt. Schließt man das Fenster, gehen die Konten offline. Viele Server haben Regeln für AFK-Programme.

Getestet gegen Server aller fünf Versionen mit eigener Kontoprüfung, noch nicht mit einem echten Microsoft-Konto.

## Neu in 2.0.0

- Aus dem Allah Client wird der Method Client, mit neuem Logo und neuem Aussehen: geschliffene Kristalle statt Wüste, im Menü, in allen Anzeigen, im Startbildschirm, am Himmel und in der App
- Farbwechsler: Unten links im großen Menü auf „Farbe“ klicken. Es gibt acht Farben zum Anklicken, dazu eine eigene und einen Regenbogen. Der ganze Client richtet sich sofort danach, auch der Himmel, die Landschaft und die App
- Das alte Aussehen ist noch da: unten rechts im großen Menü durchschalten zwischen „Method“, „Cyber“ und „Allah“
- Neue Animationen: Beim Laden schreibt sich das Logo von selbst, beim Start und beim Beitreten setzt sich METHOD aus Splittern zusammen, Meldungen kommen mit einem Stein, der sich dreht
- „Falkenflug“ heißt jetzt „Flappy Falke“, hat ein größeres Feld und in jedem Stil eine eigene Welt. Behoben: Im Startbildschirm ging das Spiel gar nicht auf, nur der Schalter sprang um. Das betraf alle Minispiele. Jetzt haben sie einen Startknopf und gehen überall sofort auf, mit Esc geht es zurück ins Menü. Der Rekord bleibt
- Die Anzeigen weichen jetzt auch den Trank-Symbolen oben rechts aus, vorher lag die Modul-Liste mitten darauf
- Einstellungen, Favoriten, Freunde und Konten vom Allah Client werden beim ersten Start übernommen

## Neu in 1.9.23

- Neues Minispiel „Falkenflug“ im Tab „Minigames“, nach dem Prinzip von Flappy Bird: Mit Leertaste oder Mausklick flattert ein Falke mit Schal durch die Lücken zwischen alten Säulen, jede Säule gibt einen Punkt. Es wird langsam schneller und enger, und alle zehn Punkte wechselt die Tageszeit. Der Rekord bleibt gespeichert und gilt in jeder Minecraft-Version. In der Suche findet man das Spiel auch unter „Flappy“

## Neu in 1.9.22

- T-Tap nimmt nie mehr als drei Crystals, D-Tap nie mehr als zwei. Als abgelehnt gilt ein Crystal erst, wenn der Server den Klick bestätigt hat und trotzdem keiner da ist. Vorher wurde bei hohem Ping manchmal ein vierter gesetzt
- T-Tap und D-Tap richten sich nach dem, was der Server zurückmeldet: Meldet er einen Treffer, steht genau fest, wann der Gegner losfliegt und ab wann der nächste Treffer voll zählt. Vorher war das nur aus dem Ping geschätzt
- Lehnt der Server einen Crystal ab, merkt der Client das sofort und setzt ihn neu. Vorher zählte der neue Versuch doppelt, und nach zwei Pops war Schluss
- Kommt eine einzelne Antwort vom Server zu spät, rechnet der Client nicht mehr eine Minute lang mit zu viel Verzögerung. Vorher setzte T-Tap danach oft gar nichts mehr. Gemessen wird jetzt bei jedem Schlag, jeder Explosion und jedem Klick auf einen Block
- Wird der Gegner auf einen Schlag ganz geheilt, zum Beispiel durch einen Befehl oder nach jeder Runde beim Üben, glaubt der Client das jetzt. Vorher hielt er ihn für fast tot und nahm zu schwache Crystals
- T-Tap und D-Tap messen jetzt in Millisekunden, wann ein Klick beim Server ankommt und ob der Gegner seinen nächsten Schritt da schon gemacht hat. Vorher zählten sie in ganzen Ticks. Der Gegner war dann oft schon einen Tick weiter als gerechnet, und der erste Crystal war knapp zu schwach
- Solange der Gegner durch deinen Treffer fliegt, bleibt der Client bei seiner Rechnung, statt mitten im Flug umzuschwenken und den Crystal stehen zu lassen
- Der erste Crystal wartet, bis der Server den ersten Schlag gemeldet hat. Bei niedrigem Ping merkt man davon nichts, bei hohem liegt er dafür richtig
- Vor dem Schlag in der Luft hört der Client einen Schritt früher auf zu sprinten, so wie man es selbst auch macht. Vorher kam beides gleichzeitig an, und manche Server haben den Schlag dann nicht gezählt
- T-Tap plant den Schlag in der Luft nur noch ein, wenn die Kamera bis dahin auch beim Gegner sein kann. Vorher blieb deswegen manchmal ein fertiger Crystal stehen
- T-Tap setzt den zweiten Obsidian nicht mehr so früh, dass er den ersten Crystal verdeckt. Vorher flog der Gegner dadurch manchmal zu niedrig, und es fehlte ein Pop
- D-Tap lädt das Schwert erst mit etwas Abstand auf und läuft nur die letzten Schritte. Vorher rannte man bei hohem Ping währenddessen in den Gegner hinein, und der Schlag kam viel zu spät. Liegt ein Loch zwischen euch, sprintet er kurz an und schlägt von der Kante aus
- Auto Fullbox springt für die Blöcke oben, sobald man sie nur aus der Luft sauber anklicken kann, und geht notfalls einen Schritt zur Seite. Nimmt der Server einen Block immer wieder weg, wartet der Client, statt weiter dagegen zu klicken, und sagt Bescheid
- T-Tap macht alle drei Pops in einem Flug: Obsidian und Crystal kommen einen Tick schneller hintereinander, und nach einem Pop rechnet er sofort mit dem neuen Leben. Landet der Gegner, ist Schluss, außer der nächste Crystal poppt ihn auch am Boden noch. Fällt er über eine Kante, reicht es oft nicht für drei Pops in einem Flug, dann fängt T-Tap meistens gar nicht erst an. Klappt ein Triple nicht, ist Schluss: Er läuft nicht noch einmal zum Gegner. Wer das anders will, stellt „Neuer Versuch, wenn es nicht klappt“ auf „Immer“. Bei D-Tap bleibt es beim zweiten Versuch
- T-Tap und D-Tap nehmen nur noch Stellen, an denen der Gegner beim Sprengen nicht zwischen dir und dem Crystal ist. Vorher stand der Crystal manchmal schon da, und bis der Weg frei war, war der Gegner gelandet
- T-Tap und D-Tap fangen erst an zu bauen, wenn der Plan für alle Totems reicht (abschaltbar). Nimmt der Server drei Crystals nicht an, bricht er ab, statt weiter dagegen zu klicken
- Alles, was der Client tut, geht in der Reihenfolge von Minecraft selbst raus: erst der Platz in der Leiste, dann höchstens eine Handlung, dann der Schritt. Gesetzt und abgebaut wird nur, wenn das Fadenkreuz wirklich darauf zeigt, im Inventar geklickt nur im Stehen, und ein Crystal wird nur gesprengt, wenn niemand davor steht
- Unter „Menschliches Timing“ neu: „Kamera dreht nicht immer von selbst“. Manchmal läuft eine Drehung aus, dann schaut man selbst hin. Gilt nicht für D-Tap und T-Tap
- Stun Slam läuft ruhiger auf den Gegner zu, schaut schon im Fallen zu ihm hin und reißt die Kamera nicht mehr weit herum. Axt und Streitkolben schlagen nicht mehr im selben Tick zu, das kann keine Hand. Hält der Gegner den Schild hoch und fällst du mehr als etwa 25 Blöcke, reicht die Zeit darum manchmal nur noch für die Axt
- Die Kamera dreht nur noch in den kleinen Schritten, die auch deine Maus bei deiner Empfindlichkeit macht
- Nach einem Schlag schwang der Blick manchmal erst ein Stück in die falsche Richtung, bevor er dem Gegner folgte. Mit Target Strafe verlor Kill Aura ihn dabei öfter ganz. Das ist behoben
- Crystal-Timing wartet auch dann lange genug, wenn der Gegner noch einmal getroffen wird, während der Crystal schon steht
- Ein Klick und der Schritt aus demselben Tick kommen immer zusammen beim Server an. Die ersten fünf Klicks auf einem Server macht der Client besonders vorsichtig
- Zählt der Server einen Schlag auf einen Crystal nicht, taucht der Crystal wieder auf und wird noch einmal geschlagen. Vorher stand er unsichtbar im Weg, und an dieser Stelle ging kein Crystal mehr
- T-Tap und D-Tap schauen gleich so auf den neuen Obsidian, dass Crystal und Schlag ohne weitere Drehung gehen. Gesprengt wird erst, wenn auch der Server diesen Blick schon kennt
- Alle Module, die Blöcke setzen, anklicken oder abbauen, schauen jetzt wirklich auf die Stelle und klicken erst, wenn auch der Server diesen Blick kennt. Das gilt zum Beispiel für Scaffold, Surround, Auto Web, Auto Farm, Air Place, Auto Fackel und Chest Aura. Hat ein Modul keine eigene Drehung, bleibt dein Bild dabei stehen und nur dein Kopf schaut hin
- Nur bei Crystals zählt jeder Tick: Da schaut der Client erst dann immer vorher hin, wenn der Server etwas verworfen hat oder ein Klick bei ihm zu spät ankam. Nach ein paar sauberen Klicks geht es wieder normal weiter
- Scaffold behält die Kante genau im Blick, auch beim Sprinten und Springen
- Auto Fackel und „Lava zumachen“ nehmen das Item erst in die Hand, wenn sie wirklich klicken
- Litematica Placer schaut wirklich auf die Stelle, an der er klickt, und klickt einen Tick später. So stehen Treppen, Kolben und Stufen auch auf dem Server richtig herum, und Verstärker werden zu Ende eingestellt. Geht ein Block von deinem Platz aus nicht richtig herum, kommt er dran, sobald du besser stehst
- Perlen, Schneebälle, Tränke und Windkugeln fliegen in der Rechnung jetzt genau wie auf dem Server. „Perle hinterher“ übersieht dabei keinen Gegner mehr, der im Weg steht. Pearl Catch nimmt den Blick, der auch dann noch trifft, wenn die Windkugel einen Tick früher oder später ankommt
- KB Replace schlägt erst, wenn der Server deinen Sprint kennt. Sonst fliegt der Gegner nicht weiter
- Spannt ein Modul den Bogen, legt den Speer an oder isst, schwingt die Hand nicht mehr dabei. Das macht Minecraft selbst auch nicht

## Neu in 1.9.21

- T-Tap setzt keinen Obsidian mehr unter den Gegner
- Beim T-Tap springst du nicht mehr auf den Obsidian und damit in den Crystal. Auch die Sprünge zwischendurch sind weg
- T-Tap bricht sofort ab, wenn du das Inventar oder ein anderes Menü öffnest, wenn dich jemand trifft und wenn der Gegner mit dem Schild blockt
- Nach dem letzten Crystal bleibt die Kamera da, wo sie gerade ist
- Nach dem ersten Schlag dreht sich die Kamera erst, wenn der Platz für den Obsidian feststeht. Vorher schwenkte sie oft erst zur einen und dann zur anderen Seite
- T-Tap bewegt sich ruhiger: Die Lauftasten bleiben gedrückt, statt ständig zu wechseln. Die Kamera nutzt die Zeit bis zum nächsten Klick aus und zieht beim Vorbeilaufen gleichmäßig mit, statt in kleinen Rucken. Welche Tasten es gerade hält, weiß T-Tap auch beim Ausrechnen und liegt damit genauer als vorher
- Auch mit wenig FPS kommt der Blick jetzt pünktlich beim Block an, statt kurz über das Ziel hinauszuschwingen
- Einen dritten Obsidian setzt T-Tap frühestens nach dem zweiten Pop, und nur wenn der alte Platz dann nicht mehr reicht
- T-Tap hat beim zweiten Obsidian um einen Tick falsch gerechnet: Der Plan legte ihn schon vor den Schlag in der Luft, gesetzt wird er aber erst danach. Jetzt passt beides zusammen, und kurz vor dem Schlag muss er nicht mehr umplanen
- Mit angelegter Elytra schlägt der Client nicht mehr von selbst mit dem Streitkolben zu und holt ihn auch nicht mehr von selbst heraus. Das gilt für Stun Slam samt Speer, Mace Swap, Shield Drain, Auto Weapon, Kill Aura und TriggerBot. Selbst zuschlagen geht weiter
- Tap Anzeige: Auch nach Speer und Streitkolben steht groß D-TAP da, wenn beide ein Totem gekostet haben

## Neu in 1.9.20

- Gegner-Leiste: Die Totems deines Gegners haben jetzt einen eigenen Slot. „5“ heißt genau gezählt (eigene Welt), „≈5“ aus demselben Kit wie deinem gerechnet, „1+“ mindestens so viele, „?“ noch keins gesehen. Kein Server verrät, was ein anderer Spieler im Inventar hat, deshalb zählt der Client, was er sieht: in der Hand, aufgehoben, geplatzt. Abschalten geht in der Leiste unter „Totems in eigenem Slot“
- T-Tap rechnet jetzt damit, dass der Server mal einen Tick früher oder später dran ist als dein Spiel. Er nimmt nur noch Plätze, die auch dann passen. Mit absichtlich eingebauten Rucklern lief er im Test in 110 statt 102 von 120 Kämpfen genau so: Schlag, Obsidian, Crystal, Pop, Schlag in der Luft, Obsidian, Crystal, Pop, Crystal, Pop. Einen dritten Obsidian brauchte er noch 8-mal statt 13-mal, drei Pops waren es immer
- Nach dem Schlag in der Luft kommt der zweite Crystal etwas schneller. Der dritte wartet weiter, bis der Gegner wieder vollen Schaden nimmt, sonst würde kein Totem poppen
- Speer-Dtap: Der Speer sticht nur noch, wenn sicher beide Totems poppen, erst durch den Speer und gleich danach durch den Streitkolben. Reicht der Speer allein nicht für einen Pop, schlägt nur der Streitkolben. Gegen volle Netherite-Rüstung mit Schutz IV braucht das viel Höhe: etwa 23 Blöcke, wenn er schon angeschlagen ist, über 100, wenn er volles Leben hat

## Neu in 1.9.19

- KI direkt im Spiel, im Menü unter „KI“: Schreib mit ihr, oder halte die Sprechtaste (K), rede und lass los. Sie antwortet auf dem Bildschirm und auf Wunsch auch laut
- Alles läuft auf deinem PC: kein Konto, kein Schlüssel, kein Zusatzprogramm. Beim ersten Mal lädt der Client einmal ein Sprachmodell (rund 3,6 GB, für starke PCs auf Wunsch 5,2 GB). Danach braucht sie kein Internet mehr, und nichts von dem, was du sagst, verlässt deinen PC
- Rezepte schlägt sie in deiner Minecraft-Version nach, statt zu raten. Module schaltet sie, wenn du es sagst: „Mach Fullbright an“. Versteht sie einen Namen nur halb, fragt sie nach
- Unter „So soll sie sein“ gibst du ihr eine Rolle, zum Beispiel „Rede wie ein Pirat“
- Alles, was von selbst zielt, schlägt oder beim Gegner etwas setzt, nimmt nur noch Spieler, die du in den letzten fünf Sekunden wirklich auf deinem Bildschirm gesehen hast: Kill Aura, TriggerBot, Zielhilfen, T-Tap, Dtap, Crystals, Anker, Fullbox und die Makros. Unsichtbare, Spieler hinter Wänden und Fake-Spieler, die nur der Client kennt, werden übersprungen. Ein unsichtbarer Spieler mit Rüstung oder etwas in der Hand zählt weiter, den sieht man ja. Bei Modulen mit „Ziele“, zum Beispiel Kill Aura, lässt sich das mit „Auch Unsichtbare“ abschalten

## Neu in 1.9.18

- T-Tap läuft jetzt so ab: Schlag, Obsidian, Crystal, Pop, Schlag in der Luft, Obsidian, Crystal, Pop, noch ein Crystal auf denselben Obsidian, Pop. Der Client sucht zuerst nur nach Wegen, die mit zwei Obsidian auskommen. Einen dritten nimmt er erst, wenn es anders nicht für alle drei Totems reicht
- Der Schlag in der Luft kommt ohne den Schub vom Sprinten, und das weiß auch der Server rechtzeitig. Bisher flog der Gegner manchmal weiter weg als ausgerechnet, und der nächste Crystal kam nicht mehr hin
- Der Client rechnet jetzt genau mit, wohin dich die eigenen Explosionen schieben. Für die kurze Zeit vom T-Tap steuert er auch W, A, S und D, selbst wenn du sie noch festhältst
- Er sieht auch richtig voraus, wohin der Gegner fliegt, wenn die Explosion ihm gerade Blöcke aus dem Weg sprengt
- Fehlt im Plan gleich nach dem Schlag noch etwas, rechnet er bis zu zwei Ticks weiter, bevor er den ersten Obsidian setzt. So muss er seltener umbauen
- Nach dem Schlag suchen je nach Rechner bis zu drei Kerne gleichzeitig nach dem besten Ablauf
- Nach dem letzten Crystal schaut die Kamera kurz zum Gegner hoch, statt auf dem Boden zu bleiben
- Totem-Geist: Platzt ein Totem, bleibt dort eine durchsichtige lila Figur stehen und verblasst. Farbe und Dauer sind einstellbar, auf Wunsch auch bei dir selbst
- Platzier-Anzeige: Leuchtende Kästen gibt es nur noch bei dem, was der Client setzt. Setzt du selbst Obsidian oder Crystals, sieht alles ganz normal aus
- Selbst-Box: Stehst du genau auf einer Blockkante, geht jetzt auch der letzte Deckel zu

## Neu in 1.9.17

- T-Tap: Der Schlag in der Luft gehört jetzt fest dazu. Nach dem ersten Totem schlägt er den Gegner im ersten Moment, in dem ein Treffer wieder zählt, und nicht früher. Danach kommen die beiden letzten Crystals direkt hintereinander. Ist der Gegner dann weiter als drei Blöcke weg, geht es ohne Schlag genauso schnell weiter. Willst du ihn nur, wenn er keine Zeit kostet, schaltest du „Schlag in der Luft immer, wenn er geht“ aus
- T-Tap ist schneller: Bisher zählte beim Rechnen fast nur, ob alle drei Totems kommen. Jetzt gewinnt der Weg, der auch am schnellsten ist. Im Test platzt das dritte Totem meistens nach 1,15 statt 1,55 Sekunden
- Nach dem Schlag in der Luft wartet er nicht mehr auf eine Schutzzeit, die gar nicht mehr gilt
- Beim Schlag in der Luft zielt die Kamera dahin, wo der Gegner in diesem Moment sein wird, und nicht mehr dahin, wo er gerade war. Der Client rechnet dafür mit, wie weit sein Bild dem Server hinterherhinkt
- Sind zwei Plätze für den nächsten Crystal ähnlich gut, nimmt er den, für den sich die Kamera weniger drehen muss
- Der Client misst mit, wie schnell der Server wirklich läuft. Schafft der nur 18 statt 20 Ticks, lädt deine Waffe dort langsamer und der Gegner ist länger geschützt. T-Tap, Dtap, Stun Slam, Kill Aura, TriggerBot, Auto-Clicker und Crystal-Timing schlagen deshalb erst, wenn es beim Server wirklich zählt
- Schickt der Server nur manchmal ein falsches Leben, merkt der Client jetzt genauer, welcher Wert gelogen war

## Neu in 1.9.16

- Platzier-Anzeige: Leuchtende Kästen zeigen, wo gleich Obsidian und Crystals hinkommen. Bei T-Tap und Dtap steht die Reihenfolge als Zahl darin, bei Auto Fullbox leuchtet die ganze Box um den Gegner, und ist sie zu, steht „FULL BOXED“ darin. Farben für Obsidian, Crystals, andere Blöcke und den Text stellst du einzeln ein, dazu Stil, Linienbreite, Leuchten und Füllung
- Gegner-Leiste oben in der Mitte: alle Items, die dein Gegner schon in der Hand hatte, aufgehoben hat oder trägt, mit Anzahl. Sie erscheint im Kampf und auf Wunsch kurz bei jeder Auto Fullbox. In sein ganzes Inventar kann kein Client schauen, das verrät der Server nicht
- Gegner-Karte neben dem Fadenkreuz: Kopf, Name, Leben, Rüstung mit Haltbarkeit und verbrauchte Totems
- Schickt der Server falsches Leben, zum Beispiel gewürfelt oder immer 20, merkt der Client das und rechnet es aus Treffern, Explosionen, Heilung und Totems selbst aus. Davor steht dann „≈“, und auch T-Tap und Dtap nehmen den gerechneten Wert
- Crystal-Timing: Nach einem Treffer nimmt ein Gegner eine halbe Sekunde lang kaum Schaden. Schlägst du in der Zeit auf einen Crystal, wartet der Client den Rest ab und sprengt ihn im ersten Moment, in dem er voll zählt. Das gilt auch für Crystals, die du selbst gesetzt hast. Poppt der Rest ihn schon, geht es sofort
- Die Schutzzeit stimmt jetzt auch, wenn jemand anders einen Crystal sprengt
- Item-Zähler mit großen Kacheln, unter „Anordnung“
- T-Tap: Hüpft der Gegner nach dem zweiten Totem einfach weiter, kommt jetzt ein neuer Schlag, vorher lief man ihm nur hinterher. An hohen Kanten fliegt keine Perle mehr hinunter, solange er noch oben steht

## Neu in 1.9.15

- Zweiter Stil „Cyber“: Unter Menü und Design, unten rechts im großen Menü oder in der `#`-Übersicht stellst du den ganzen Client um, von der Wüste auf Dunkelblau, Hellblau und Lila. Startbild, Ladebilder, Menüs, Schrift, Anzeigen und Himmel ziehen mit (nachts Polarlicht über einer Neon-Stadt), aus „Allah Client“ wird „Cyber Client“. Die Windows-App sieht dann auch so aus
- Minispiele mit Animationen: Bei Blackjack fliegen die Karten einzeln vom Stapel und drehen sich um. Der Dealer deckt seine verdeckte Karte auf und zieht dann sichtbar eine nach der anderen. Dazu wirbelt die Münze, das Glücksrad bremst Feld für Feld, das Giveaway läuft wie eine Rolle auf den Gewinner zu, und Snake gleitet
- Duell mit `/pay`: Es wird erst nur `/pay Name Betrag` geschickt. Bestätigt wird nur, wenn der Server im Chat danach fragt, und dann genau mit dem Befehl, den er nennt. „10k“ zählt jetzt als 10.000
- Auto T-Tap ist komplett neu gerechnet: Bevor der erste Crystal kommt, sind Schlag, zweiter und dritter schon fest eingeplant, und jeden Tick wird neu geprüft, ob noch einer geht. In den Testkämpfen (Fullnetherit mit Schutz IV, stehend, laufend und springend, an Kanten, Wänden, Löchern und unter Decken) kamen in 3627 von 3678 alle drei Totems, ohne dass du dabei stirbst, mit Enderperlen in der Hotbar. Ohne Perlen waren es 211 von 237, und mit Spinnweben, hohem Ping oder wenig Crystals klappt es etwas seltener. Wo es nicht ging, war meist gar keine Stelle da: zum Beispiel steckt er in einem engen, zwei Blöcke tiefen Loch oder fällt über die Kante
- Liegen Enderperlen in der Hotbar, wirft er eine hinterher, wenn der Gegner nach einem Crystal zu weit wegfliegt, und macht dort mit dem nächsten Crystal weiter. Kommt keiner mehr hin, geht es mit der Perle zu ihm und mit einem neuen Schlag weiter
- An Kanten und Löchern schlägt er den Gegner so, dass der T-Tap weitergeht, und läuft vorher um ihn, um Wände und um Löcher herum auf die beste Seite. An tiefen Kanten duckt er sich kurz, damit du nicht hinunterrutschst
- Steht der Gegner unter einer niedrigen Decke, sprengt er erst Platz frei
- Spinnweben, hohes Gras, Wasser, sanfter Fall, Resistenz und wie viele Crystals noch da sind rechnet er mit. Hat der Gegner sehr viel Leben, schwächen ihn erst ein oder zwei Crystals, dann kommen die, die poppen
- Hüpfende Gegner trifft er, sobald sie landen. Klappt der erste Anlauf nicht, kommt gleich ein zweiter
- Der Schlag in der Luft wird nur noch eingeplant, wenn er wirklich trifft. Ist der Gegner gerade nicht zu treffen, geht es sofort mit dem nächsten Crystal weiter
- Obsidian und Crystal kommen erst so spät, wie es der Ping erlaubt. Bis dahin rechnet der Client weiter, auf einem eigenen Prozessorkern
- Der erste und der letzte Crystal werden mit einem Totem in der Hand gesprengt, danach bleibt sofort eins in der Hand. Einen Crystal, an dem du sterben würdest, sprengt er nie
- Auto Totem legt mitten in der Kombo nach, ohne das Inventar zu öffnen
- Er lernt beim Spielen mit: wie viel Reserve ein Crystal braucht, wie spät der Server antwortet und wie schnell ein Gegner reagiert. Das bleibt auf deinem PC, lässt sich abschalten und mit einem Klick vergessen
- Auto Dtap ist nur noch eine Taste und nutzt dieselbe Rechnung wie der T-Tap, mit zweitem Anlauf und Perlen
- Baritone mit neuer Wegsuche: über Stufen und Lücken, durch Türen und Wasser, Leitern rauf und runter, um Lava herum und auf Wunsch durch Stein. Läuft doch einmal Lava nach, rennt er zuerst weg. „Gehen zu“, Auto Mine, „Suchen“, „Folgen“ und der Area Miner nutzen sie alle
- Weniger kleine Ruckler: Der Wüstenhimmel und der größte Teil der T-Tap-Rechnung laufen auf einem eigenen Prozessorkern, und die Anzeigen werden höchstens 60-mal pro Sekunde neu gemalt statt in jedem Bild. Hole ESP und Licht-Anzeige suchen die Umgebung in kleinen Schritten ab statt alles auf einmal
- Alles bewegt sich mehr wie ein Mensch: Tempo beim Drehen und Laufen schwankt, Pausen sind mal kürzer und mal länger, Treffer und Klicks gehen nicht immer auf dieselbe Stelle
- Auto Fullbox: Die Kamera schwenkt genau auf die Stelle, die man für den Block auch von Hand anklicken würde, und klickt erst dort. Hüpft der Gegner, wartet sie auf den richtigen Moment für die Decke. Stehst du selbst im Weg, geht sie einen Schritt zurück
- Sprint „In alle Richtungen“ geht
- Selbst-Box: Der Deckel wurde in der normalen Einstellung nie fertig. Jetzt springt sie dafür kurz und macht auch auf der Kante zwischen zwei Blöcken zu
- Stun Slam sitzt viel sicherer, lenkt im Fallen neben den Gegner und schlägt auf Wunsch von selbst zu. Auto Smash steckt jetzt mit drin
- Die Module wurden einzeln im Spiel ausprobiert, und was kaputt war, ist repariert:
  - Scaffold baut rückwärts wie von Hand, auch schräg und im Sprint. Dein Bild schaut dabei weiter nach vorne
  - Auto Block hält den Schild wirklich oben und lässt eigene Schläge durch
  - Crystal Aura setzte oft nur Obsidian, jetzt kommen auch die Crystals. Ohne Totem in der Hand bleiben dir mindestens zwei Herzen
  - Enchant Swap, Auto Weapon und die anderen Wechsel beim Klicken: Der Schlag zählt wieder voll, ab 26.3 kam er ohne Ladung an
  - Mace Damage: Ab 26.3 flog man damit vom Server
  - Jump Reset senkt den Rückstoß jetzt wirklich, vorher sprang es einen Tick zu spät
  - Perle hinterher wirft flach statt fast senkrecht nach oben, Shield Drain trifft auch kurz vor der Landung
  - Air Jump, Pearl Catch und Long Jump gehen, Auto Farm und Lava zumachen suchen auch ab 26.3 wieder die ganze Fläche ab
  - X-Ray zeigt wieder die Erze: Ab 26.2 blieb nach dem Einschalten nur der Himmel übrig
  - Modulliste mit Farben „Nach Kategorie“ geht jetzt auch mit Modulen aus den neueren Reitern
  - Der Item Mixer spricht die Sprache vom Spiel
- Neue Module starten mit normalen Minecraft-Werten bei Reichweite und Co. Bei jedem Modul gibt es dafür den Knopf „Vanilla“, unter Menü und Design auch für alle auf einmal, mit „Zurück“
- Aufgeräumt: doppelte Module und Einstellungen sind weg, Feinheiten liegen unter „Mehr Einstellungen“. Was du eingestellt hast, wird übernommen

## Neu in 1.9.14

- Sky Selector im `#`-Menü: zeigt mit Bild alle Himmel aus den Paketen im Texturenpaket-Ordner, dazu den normalen und die eigenen. Ein Klick nimmt nur den Himmel, das Paket muss nicht an sein
- App zu heißt Client raus: Wird die App geschlossen oder beendet, geht der Client von selbst aus dem Spiel
- Totems stehen über den Köpfen der Spieler. Die Ziel-Anzeige ist dafür von Anfang an aus. Wer sie anmacht, wählt zwischen festem Platz und neben dem Spieler (bis 10 Blöcke, einstellbar), und die Zeilen liegen nicht mehr übereinander
- Neues Modul Health Indicator: zählt über Spielern ausgerechneten Schaden, Heilung durch Goldäpfel, Essen und Totems mit
- Auto Fullbox baut schneller und mit leicht wechselnden Pausen. Nimmt der Server Blöcke zurück, wird sie kurz langsamer
- Treffer gehen nicht mehr immer auf die Mitte, sondern irgendwo auf die Hitbox
- Dtap nach einem Speer-Stich wartet, bis der nächste Treffer wieder zählt
- T-Tap: Der zweite und dritte Crystal warten, bis der Gegner wieder nah genug herunterkommt, oder kommen gleich auf einen Platz unter seiner Flugbahn. Würde der erste ihn nicht poppen, wird gar nichts gesetzt, und würde der letzte nichts bringen, wird er weggelassen. Der dritte kommt einen Tick früher
- Neues Modul Tap Anzeige: Nach einem D-Tap oder T-Tap steht groß D-TAP oder T-TAP unter dem Fadenkreuz, auch wenn du ihn selbst gemacht hast
- Neues Modul Crystal Breaker: sprengt liegende Crystals neben dem Gegner, wenn sie dich nicht poppen, oder dich höchstens poppen und den Gegner auch
- Schaden und Heilung werden überall ausgerechnet und nicht vom Leben abgelesen. Lässt sich etwas nicht sicher ausrechnen, steht dort nichts
- Ladebildschirm für Texturenpakete im Stil vom Client
- One-Hit-Smash steht mit der Mace da, sobald die Fallhöhe reicht, auch ohne Gegner in der Nähe und im Sturzflug
- Die Sprüche im Hauptmenü haben Farbe, dazu neue Virus-Sprüche in Grün mit Glitch

## Neu in 1.9.13

- Auto T-Tap: Bricht bei Übungs-Bots, die Totems nachfüllen, nicht mehr nach dem ersten Pop ab. Wer das Abbrechen will, schaltet "Abbrechen, wenn er Totems nachlegt" an.
- Auto T-Tap: Ein Platz, der sicher poppt, wird nicht mehr verworfen, nur weil der dritte Crystal dort schwächer wäre. Findet er nah nichts, sucht er weiter.
- Auto T-Tap: Löst wieder nur nach einem Sprint-Schlag ohne Rückstoß aus. In 1.9.12 kam er versehentlich auch bei normalen Schwert-Schlägen.
- Auto Dtap: Beide Crystals poppen jetzt viel öfter (im Test 15 statt 8 von 16 Totems bei einem angeschlagenen Gegner; mit vollem Leben und voller Schutz-Rüstung bleibt es meist bei einem). Würde das Schwert dem ersten Crystal zu viel Schaden wegnehmen, schlägt er mit etwas Leichterem. Der zweite Crystal kommt auf einen näheren Platz, wenn der alte nicht mehr reicht. Mit dem Speer in der Hand wechselt er vorher.
- Stun Slam: Neue Einstellung "Danach zurück auf den Speer" mit Wartezeit.
- Lunge Swap: Neue Taste "Lunge zum Gegner". Dreht dich hin und macht den Lunge genau zu ihm.
- Neue Übersicht auf der Taste #: Werkzeuge (Item Mixer, Minigames, HUD, Stats Calculator), Favoriten und alle Module als Kacheln, mit Suche über alles. Ein Klick öffnet das Modul im großen Menü. Favoriten sind in jeder Minecraft-Version dieselben.
- One-Hit-Smash-Anzeige: ohne Speer und ohne Weihnachts-Look. "One-Hit" und "Totem-Pop" stehen erst ab der Fallhöhe da, bei der der Schlag seine Rüstung aus vollem Leben plus 2 Absorptions-Herzen besiegt. Darunter zählt der Schaden hoch.
- Menü: Der Sprache-Knopf liegt nicht mehr über den letzten Tabs.
- App: Schaut alle 30 Sekunden nach einer neuen Version statt alle drei Stunden.

## Neu in 1.9.12

- Auto T-Tap: Wird der Gegner hoch in die Luft geschleudert, sucht der Client den Platz für den nächsten Obsidian jetzt auch direkt beim Gegner (auf schon liegenden Obsidianen), statt nur am Boden. So bricht er seltener mit "kein Platz" ab, wenn der Gegner abhebt.

## Neu in 1.9.11

- Auto T-Tap: Der zweite Obsidian wird nicht mehr abgelehnt, nur weil nicht beide letzten Crystals vom selben Platz perfekt treffen. Reicht ein Platz zum Poppen, wird er genommen - kein "kein Platz" mehr, wenn es eigentlich geht.

## Neu in 1.9.10

- Auto T-Tap: Wichtiger Fix - der Schlag in der Luft hat manchmal gesprintet und den Gegner aus der Reichweite geschleudert, dann hörte der Triple nach dem ersten Pop auf. Jetzt sprintet der Luftschlag nie mehr. Gegen einen stehenden Gegner klappt der Triple jetzt in allen Tests (8/8).

## Neu in 1.9.9

- Neuer Tab "Minigames": Coinflip, Glücksrad, Giveaway (zieht einen Gewinner aus Namen, auch von Online-Spielern), Blackjack, Snake und Duell.
- Duell: Gegner eintippen (Tab vervollständigt mit Freunden/Online-Spielern), Spiel und Einsatz/Gewinn wählen, Herausforderung in den Chat senden. Auf Knopfdruck wird der Gewinner automatisch ausgezahlt (/pay Name Betrag und danach dieselbe Nachricht mit confirm).

## Neu in 1.9.8

- Neuer Tab "Baritone" mit eigener Wegfindung (kein echtes Baritone): Gehen zu (Koordinaten), Auto Mine (Blockart wählen, "Wenn mehr" baut weiter solange welche da sind), Suchen (Blockart zählen und als Kästen zeigen, "Wenn mehr") und Folgen (hinter einem Spieler her). Kommt über Stufen, aber nicht über große Lücken.

## Neu in 1.9.7

- Anchor Makro: neue Optionen - "Schnell laden" (so schnell wie möglich, leicht ungleichmäßig), "In die Luft setzen" (Anker ohne Block daneben platzieren, mit "Wiederholen solange gehalten" kommt nach dem Sprengen gleich ein neuer) und "Sicher sprengen" (legt vorher einen Schutzblock und sprengt erst, wenn du kaum Schaden bekommst).
- Auto T-Tap startet nach deinem Schlag nur noch, wenn du mit einem Sprint-Schlag ohne Knockback triffst.

## Neu in 1.9.6

- Neues HUD-Modul "Stats Calculator": Taste drücken, eine Zahl aus dem Scoreboard anklicken, der Client zeigt sie live mit Veränderung, Änderung pro Minute und kleinem Verlaufsgraph. Erkennt Zahlen auch im Text (mit Tausenderpunkten und k/m/b).
- Der Client speichert seine Einstellungen jetzt im Hintergrund statt im Spiel-Takt - das nimmt eine mögliche Ruckel-Quelle weg.

## Neu in 1.9.5

- Auto T-Tap: Der Luftschlag-Boost trifft den zweiten Obsidian jetzt besser, auch wenn der Gegner hüpft. Klappt es doch nicht, geht es sauber auf Dtap.
- Beim Entfernen des Clients werden auch alle Spuren aus der latest.log gelöscht, und solange er drin ist, schreibt er gar nicht erst hinein.
- Hitboxes greift jetzt überall, wo du auch wirklich triffst (an deine echte Reichweite gekoppelt), statt an einer festen Grenze.
- Startbildschirm: "Minecraft Java Edition" wird zu "Allah Client", der gelbe Spruch zu einem zufälligen Cheat-Spruch.

## Neu in 1.9.4

- Auto T-Tap: Der Gegner wird jetzt zuverlässig hoch genug geboostet. Steht er, klappt der Triple in den Tests jedes Mal. Hüpft er wild, geht es oft, sonst wechselt der Client sauber auf Dtap.
- Crits kommen nur noch in einer Crit-Kette (ab dem zweiten Crit hintereinander) perfekt getimt, einzelne Crits bleiben leicht verzögert.
- Trigger Bot und selbst gezielte Schläge kommen nur perfekt, solange dein Fadenkreuz auf dem Gegner bleibt, sonst höchstens einen Tick später.
- Neues Modul „Mobs ausblenden": blendet ausgewählte Mobs aus, Farmen laufen weiter. Sie werden sichtbar, wenn sie dich angreifen oder du die Taste drückst.
- Bestimmte Namen kommen mit injiziertem Client gar nicht erst auf gesperrte Server.

## Neu in 1.9.3

- Auto Fullbox springt für die Decke nur noch, wenn sie von oben auch wirklich geht, und dann meist nur einmal. Vorher sprang es teils dreimal umsonst.
- Bei jedem neuen Gegner fängt Auto Fullbox mit den Sprüngen neu an. Vorher sprang es nach drei Versuchen gar nicht mehr.
- In niedrigen Gängen springt es nicht mehr gegen die Decke.
- Die Windows-App aktualisiert sich selbst. Sie schaut beim Start hier nach, lädt eine neuere Version, prüft sie und startet neu. Laufen gerade AFK-Konten oder eine Injektion, wartet sie bis zum nächsten Start.

## Neu in 1.9.2

- T-Tap: Beide Obsidians kommen auf dieselbe Seite vom Gegner, die Kamera muss nicht mehr erst nach links und dann nach rechts.
- T-Tap mit Taste beginnt jetzt mit dem Schwert (mit Sprint). Ablauf: Schlag, Obsidian, Crystal, Pop, Schlag, Obsidian, Crystal, Pop, Crystal.
- T-Tap sucht den zweiten Platz so aus, dass auch der dritte Crystal noch reicht. Würde der dritte nicht treffen oder nicht reichen, wird er nicht gesetzt.
- T-Tap startet nur mit mindestens 3 Crystals und 2 Obsidian in Hotbar und Nebenhand. Mit weniger macht es einen Dtap (2 Crystals, 1 Obsidian).
- Dtap nimmt jetzt genau 2 Crystals. Vorher kam oft noch ein dritter, der kaum Schaden machte.
- T-Tap und Dtap starten nur, wenn über dem Gegner mindestens 2 Blöcke frei sind. Decken zählen auch in der Flugbahn.
- Kein Modul wechselt mehr auf das vorherige Item zurück, nur Lunge Swap. Die Einstellungen dafür sind weg.

## Neu in 1.9.1

- Stun Slam trifft jetzt aus jeder Höhe, auch aus nur 5 Blöcken: Er rechnet den Fall voraus, nimmt die Axt rechtzeitig und schlägt mit dem Streitkolben direkt danach zu.
- Stun Slam mit Speer in der Hand: Hat der Gegner keinen Schild oben, trifft beim Fallen erst der angelegte Speer, direkt danach der Streitkolben. Der erste Treffer kann so schon ein Totem kosten.
- Kill Aura und Trigger Bot stechen jetzt richtig mit dem Speer und nutzen seine Reichweite von 4,5 Blöcken.
- Kein Modul unterbricht mehr das Essen und Trinken, nur Auto D-Hand darf das noch.
- Mod und App haben jetzt dieselbe Versionsnummer.

## Neu in 1.9.0

- Neuer Reiter AllahAFK in der App. Die Mod selbst ist weiter 1.8.2.

## Neu in 1.8.2

- Alle Kamera-Bewegungen gleiten wie von Hand: erst schneller, dann sanft bremsen, kein Springen mehr.
- T-Tap und Dtap: besseres Timing, Obsidian kommt oft schon einen Tick nach dem Schlag. Hinter dem Gegner nur, wenn das Fadenkreuz an ihm vorbeikommt.
- T-Tap hört nach dem Dtap auf, wenn der letzte Crystal nicht reicht, oder früher, wenn er nach einem Pop noch zwei Totems hat.
- Schadens-Vorschau neu: nur Mace und Speer, mit One-Hit- und Totem-Pop-Anzeige. Mace rechnet den Crit jetzt richtig, der Speer dein Tempo beim Anlauf.
- ESP: neue Arten „Skelett“ und „Körper“ in echter Haltung. Der Lebensbalken neben der Box ist aus.
- Isst jemand einen Goldapfel, steht gelb +8 daneben, beim verzauberten +32.
- Ausschalten wirkt sofort: laufende Abläufe und Drehungen halten direkt an.

## Neu in 1.8.1

- T-Tap und Dtap klicken nur noch, was in Vanilla geht: nichts mehr hinter dem Gegner oder durch ihn durch, und das Fadenkreuz muss wirklich auf Obsidian, Crystal oder Gegner liegen.
- Die Kamera dreht nur noch so schnell, dass sie rechtzeitig ankommt. Die eingestellte Geschwindigkeit ist die Obergrenze.

## Neu in 1.8.0

- KB Replace (statt KB Displace): In die Richtung schauen, in die der Gegner fliegen soll, und normal schlagen. Im Schlag-Tick geht der Blick auf ihn.
- Plugin-Scanner: zeigt Plugins und Anti-Cheat, soweit der Server sie verrät.
- Dtap bleibt immer Dtap und schlägt mit dem Schwert. Dtap und T-Tap brechen ab, wenn der Gegner landet.
- Fullbox: erst hinter dem Gegner, immer mit Decke, verschwundene Blöcke kommen neu, „zu“ erst wenn wirklich alles steht. Geht auch gegen Unsichtbare.
- Nametags immer sichtbar, Spieler markieren mit M. Schadenszahlen rechnet der Client aus Waffe, Explosion und Rüstung.
- Die App hat ein eigenes Fenster und ein Symbol und lässt sich installieren. Zum Löschen den Ordner `%LOCALAPPDATA%\Programs\Allah Client` und die zwei Verknüpfungen entfernen.
- Lunge Swap sticht sofort statt nach einer Sekunde. Der Wüstenhimmel verdeckt keine Schilder mehr.
- Schläge kommen etwas ungleichmäßiger, Animation auch beim Beitreten, „Injizieren rückgängig“ im Menü.

## Bauen

Nötig sind JDK 25, Gradle 9.9 und für den Injector Go 1.24.

```bash
gradle build cp
```

```bash
bash live/build.sh
```

```bash
bash injector/build.sh
```

Alle Versionen kommen aus demselben Quellcode. Unterschiede stehen als `//#if >=26.3` im Code und als Umbenennungen in `renames.txt`. `gradle probeJar -Pprobe` baut die Test-Mod aus `test/`, die alle Module in einer Testwelt einschaltet.

`live/tool` macht aus den Mixins der Mod einfache Haken, die `live/agent` mit einem Java-Agent in die laufenden Klassen einwebt. Der Build prüft jede eingewebte Klasse mit Javas eigener Code-Prüfung.

## Lizenz

All Rights Reserved. Enthält Item Mixer (MIT, von Raphael), ASM und golang.org/x (BSD) sowie die Schriften Chakra Petch, Barlow, Oxanium, El Messiri und Tajawal (OFL).
