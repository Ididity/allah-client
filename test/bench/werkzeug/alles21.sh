#!/bin/bash
# alles21.sh : alle Freigabe-Prüfungen für 1.9.21 ohne Pausen hintereinander. Fortschritt in alles21.txt
export S=@ABLAGE@; cd $S
export LO=$S/fertig1921/live MODS=$S/fertig1921/mods PROBE=$S/fertig1921/probe
sag() { echo "$(date +%T) $*" >> $S/alles21.txt; }
while ! grep -q BAU-FERTIG fertig21.txt; do sleep 0.5; done; sag "gebaut $(ls fertig1921/mods | wc -l) Mods"
while pgrep -f "[r]eden.sh kireden3" > /dev/null; do sleep 0.5; done; sag "Gespräch zu Ende"
bash relF.sh > relF.txt 2>&1; sag "als Mod geprüft"
live() { T=300 timeout 330 python3 $S/tools/live.py $1 $2 > $S/rD-$2$1.txt 2>&1; echo "$2$1: $(grep -oE 'Phase again fertig, Fehler=[0-9]+|TESTFEHLER|FileNotFound|App zu.*' $S/rD-$2$1.txt|sort -u|tr '\n' ' ')"; }
export -f live; printf '%s\n' "26.4.1 vanilla" "1.21.11 vanilla" "26.3 fabric" "1.21.11 fabric" | xargs -P2 -L1 bash -c 'live $0 $1' > relL.txt 2>&1; echo ALLEL-FERTIG >> relL.txt; sag "injiziert geprüft"
JAR=$S/fertig1921/mods/method-client-1.9.21+26.4.1.jar bash q.sh slam21 1560 1680 -Dbench.slam=true; sag "Stun Slam gestartet"
while ! ls bench/slam21.log > /dev/null 2>&1 || ls queue/slam21.laeuft* queue/*.job > /dev/null 2>&1; do sleep 0.5; done; sag "ALLES-FERTIG"
