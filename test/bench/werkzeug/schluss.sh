#!/bin/bash
# schluss.sh : erst echte Kämpfe in echter Zeit mit eingespritztem Client, dann die eingespritzten Prüfungen noch einmal
S=/tmp/claude-0/s/299574093942/scratchpad; cd $S; echo "$(date +%T) los" > schluss.txt
bash lkvgl.sh R22 $S/fertig1922/live 16 > /dev/null 2>&1; echo "$(date +%T) echte Zeit fertig" >> schluss.txt
export LO=$S/fertig1922/live; for a in "26.4.1 vanilla" "1.21.11 vanilla" "26.3 fabric"; do set -- $a; (T=400 timeout 430 python3 $S/tools/live.py $1 $2 > $S/rF-$2$1.txt 2>&1) & done; wait; echo "$(date +%T) ENDE" >> schluss.txt
