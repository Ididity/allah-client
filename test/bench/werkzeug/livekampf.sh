# livekampf.sh [versionen] : baut die Prüfklasse neu und lässt den injizierten Client echte Triples machen
S=/tmp/claude-0/s/299574093942/scratchpad; cd $S
V=${1:-26.4.1}; K=${2:-vanilla}
KAMPF=1 WH=${WH:-640x360} LO=${LO:-$S/fertig1919/live} T=300 timeout 280 python3 $S/tools/live.py $V $K > $S/kampf-$V-$K.txt 2>&1
grep -h "Triple\|inject\|ABGEST\|TESTFEHLER\|FAIL\|OK " $S/kampf-$V-$K.txt | cut -c1-220
