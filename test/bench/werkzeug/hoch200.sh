#!/bin/bash
# hoch200.sh : legt alles für die Veröffentlichung vom Method Client 2.0.0 an seinen Platz. Nur wenn der Nutzer das gesagt hat. Bricht ab, wenn eine Prüfung nicht sauber war
# hoch200.sh nur-pruefen : schaut nur nach und ändert nichts
S=@ABLAGE@; cd /home/user/allah-client || exit 1; weg() { echo "ABBRUCH: $*"; exit 1; }
for v in 26.4.1 1.21.11 26.3 26.2 26.4; do grep -q "^run $v: ENDE Fehler=0$" $S/relF20.txt || weg "Mod $v nicht sauber geprüft"; done
for v in vanilla26.4.1 vanilla1.21.11 fabric26.3 fabric1.21.11; do grep -q "^$v: App zu -> Client raus: OK.*Phase again fertig, Fehler=0 *$" $S/relL20.txt || weg "injiziert $v nicht sauber geprüft"; grep -E "FAIL|TESTFEHLER|KEINE WELT|ABGEST|FIGUR TOT|Fehler=[1-9]" $S/rD-$v.txt && weg "injiziert $v hat Fehler"; done
python3 $S/tools/exepruef.py dist/MethodInjector.exe $S/fertig200/live method.json | grep -q "ALLES GUT" || weg "im Programm stecken andere Dateien als die geprüften"
grep -q "^ok" $S/gotest200.txt && ! grep -qE "FAIL|panic" $S/gotest200.txt || weg "Tests vom Programm nicht sauber"
[ -z "$(git diff --name-only "$(cat $S/fertig200/stand.txt)" -- src live injector mod.gradle renames.txt build.gradle settings.gradle)" ] || weg "Quellcode ist neuer als der geprüfte Bau"
[ "$(ls $S/fertig200/mods/method-client-2.0.0+*.jar | wc -l)" = 5 ] || weg "nicht alle fünf Mods da"
echo "ALLES GEPRÜFT"; [ "$1" = nur-pruefen ] && exit 0
git rm -q --cached dist/mods/allah-client-1.9.23+*.jar && rm -f dist/mods/allah-client-1.9.23+*.jar; cp $S/fertig200/mods/method-client-2.0.0+*.jar dist/mods/
# Die alte App fragt version.json und lädt AllahInjector.exe. Beide müssen dasselbe sein wie die neuen
cp dist/MethodInjector.exe dist/AllahInjector.exe; cp dist/method.json dist/version.json; git mv -f test/README-2.0.0.md README.md
python3 - <<'P'
p='.gitignore'; L=open(p).read().split('\n'); i=next(k for k,l in enumerate(L) if l.startswith('# Der Method Client ist noch nicht')); assert L[i+1:i+4]==['dist/MethodInjector.exe','dist/method.json','dist/mods/method-client-*.jar']
L[i:i+4]=['!dist/MethodInjector.exe','!dist/method.json']; open(p,'w').write('\n'.join(L))
P
git add -A; git status --short; echo "BEREIT, jetzt commit und push, danach online200.sh"
