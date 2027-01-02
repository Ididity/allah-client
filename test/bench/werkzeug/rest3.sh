#!/bin/bash
# rest3.sh : wiederholt die Prüfungen, die durch zu viel Last umgefallen sind (nie mehr als drei zugleich), danach Spear und Stun Slam auf ruhigem Rechner
export S=/tmp/claude-0/s/299574093942/scratchpad; cd $S
export LO=$S/fertig1922/live MODS=$S/fertig1922/mods PROBE=$S/fertig1922/probe
eval "$(sed -n '/^job()/,/^  echo .*schnell22.txt; }/p' schnell22.sh)"
frei() { while [ $(pgrep -fc "^python3 .*tools/(run|live).py") -ge 3 ]; do sleep 2; done; }
for a in "mod 1.21.11" "live 26.3 fabric" "live 1.21.11 vanilla"; do frei; job $a & sleep 6; done; wait
while ! grep -q ENDE schnell22.txt; do sleep 2; done; echo "$(date +%T) Bench" >> schnell22.txt
J=$S/fertig1922/mods/method-client-1.9.22+26.4.1.jar
JAR=$J bash q.sh st22 0 60 -Dbench.stich=true -Dmethodclient.slamtrace=true -Dmethodclient.fair=true
JAR=$J bash q.sh slam22 1560 1680 -Dbench.slam=true
sleep 5; while ls queue | grep -q .; do sleep 1; done; echo "$(date +%T) ALLES" >> schnell22.txt
