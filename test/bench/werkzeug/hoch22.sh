#!/bin/bash
# hoch22.sh : nimmt alles für die Veröffentlichung ins Projekt auf. Bricht ab, wenn eine Prüfung nicht sauber war
S=@ABLAGE@; cd /home/user/allah-client || exit 1
for v in 26.4.1 1.21.11 26.3 26.2 26.4; do grep -q "^run $v: ENDE Fehler=0$" $S/relF.txt || { echo "FEHLT: Mod $v"; exit 1; }; done
for v in vanilla26.4.1 vanilla1.21.11 fabric26.3 fabric1.21.11; do grep -q "^$v: App zu -> Client raus: OK.*Phase again fertig, Fehler=0 *$" $S/relL.txt || { echo "FEHLT: injiziert $v"; exit 1; }; grep -E "FAIL|FEHLER|KEINE WELT|ABGEST|Fehler=[1-9]" $S/rD-$v.txt && { echo "FEHLER: injiziert $v"; exit 1; }; done
python3 $S/tools/exepruef.py dist/MethodInjector.exe $S/fertig1922/live | grep -q "ALLES GUT" || { echo "FEHLT: Programm"; exit 1; }
grep -q "^ok" $S/gotest22.txt || { echo "FEHLT: Tests vom Programm"; exit 1; }
[ "$(git diff --name-only 74c69918913d3a8c81e5bce8302419317dce640e -- src live injector mod.gradle | wc -l)" = 0 ] || { echo "Quellcode ist neuer als der geprüfte Bau"; exit 1; }
for f in $S/fertig1922/mods/method-client-1.9.22+*.jar; do cmp -s "$f" "dist/mods/$(basename "$f")" || { echo "ANDERS $(basename "$f")"; exit 1; }; done
git rm -q --cached dist/mods/method-client-1.9.21+*.jar && git add -f dist/mods/method-client-1.9.22+*.jar && git add dist/MethodInjector.exe dist/version.json && git status --short
echo BEREIT
