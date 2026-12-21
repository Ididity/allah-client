# Allah Client

Fabric-Client für Minecraft 1.21.11, 26.2, 26.3, 26.4 und 26.4.1, dazu ein Injector, der die Version erkennt und alles einrichtet.

## Benutzen (Windows)

1. Minecraft und den Launcher beenden.
2. [`dist/AllahInjector.exe`](dist/AllahInjector.exe) herunterladen und starten. Die Jars und die Fabric API sind enthalten.
3. „Einrichten“ klicken und im Launcher das Profil „Allah Client …“ starten.

Wer lieber selbst einrichtet: Die einzelnen Jars liegen in [`dist/mods`](dist/mods). Nötig sind Fabric Loader ab 0.19.3 und die Fabric API.

Die EXE ist nicht signiert und wurde noch nicht auf einem echten Windows getestet.

## Server

- 2b2t: alle Module laufen sofort.
- Andere Server: Vor dem Beitritt kommt eine Warnung. Nach dem Bestätigen laufen alle Module. Viele Server bannen dafür.
- HugoSMP, HugoPvP, Realms und die eigene Sperrliste: Cheat-Module bleiben aus.

## Bauen

Nötig sind JDK 25, Gradle 9.9 und für den Injector Go 1.24.

```bash
gradle build
```

```bash
bash injector/build.sh
```

Alle Versionen kommen aus demselben Quellcode. Unterschiede stehen als `//#if >=26.3` im Code und als Umbenennungen in `renames.txt`. `gradle probeJar -Pprobe` baut die Test-Mod aus `test/`, die alle Module in einer Testwelt einschaltet.

## Lizenz

All Rights Reserved. Enthält Item Mixer (MIT, von Raphael) und die Fabric API (Apache 2.0).
