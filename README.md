# Allah Client

Client für Minecraft 1.21.11, 26.2, 26.3, 26.4 und 26.4.1. Der Injector findet laufende Spiele und holt den Client live hinein und wieder heraus, ohne Neustart. Geht mit normalem Minecraft und mit Fabric, nicht mit Forge, NeoForge oder Quilt.

## Benutzen (Windows)

1. Minecraft starten wie immer.
2. [`dist/AllahInjector.exe`](dist/AllahInjector.exe) herunterladen und starten. Das laufende Spiel erscheint von selbst, die Version wird erkannt.
3. „Injizieren“ klicken. Im Spiel öffnet die rechte Umschalttaste das Menü.
4. „Entfernen“ stellt den Originalcode von Minecraft wieder her.

Ohne Injizieren ist der Client aus. Nach einem Neustart des Spiels ist er weg. Wird nur das Fenster der App geschlossen, bleibt er im Spiel, bis man ihn entfernt oder das Spiel beendet.

Wer den Client lieber fest installiert: Die einzelnen Fabric-Jars liegen in [`dist/mods`](dist/mods). Nötig sind Fabric Loader ab 0.19.3 und die Fabric API.

Die EXE ist nicht signiert. Getestet ist sie unter Wine mit dem Windows-Minecraft 26.4.1, noch nicht auf einem echten Windows.

## Server

- 2b2t: alle Module laufen sofort.
- Andere Server: Vor dem Beitritt oder beim Injizieren kommt eine Warnung. Nach dem Bestätigen laufen alle Module. Viele Server bannen dafür.
- HugoSMP, HugoPvP, Realms und die eigene Sperrliste: Cheat-Module bleiben aus.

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

All Rights Reserved. Enthält Item Mixer (MIT, von Raphael) und ASM (BSD).
