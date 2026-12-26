#!/bin/bash
# benchall.sh <name> <spiele> <von> <bis> : verteilt die Varianten auf mehrere Spiele, sammelt alles in bench/<name>.log
S=@ABLAGE@; N=$1; G=$2; A=$3; B=$4; mkdir -p $S/bench $S/run; cd $S
t0=$(date +%s)
for k in $(seq 0 $((G-1))); do python3 tools/bench.py $N-$k $((A+k)) $B $G > run/bench-$N-$k.txt 2>&1 & sleep 1.5; done; wait
grep -h "BENCH\]\|Auto T-Tap\]\|\[SLAM\]" $(seq -f "run/bench-$N-%g/out.log" 0 $((G-1))) | sed -E 's/^\[[0-9:]+\] \[[^]]*\]: (\[STDOUT\]: )?//' > bench/$N.log
echo "$N: $(grep -c ERGEBNIS bench/$N.log) Ergebnisse in $(( $(date +%s)-t0 )) s; $(grep -h "ENDE\|KAPUTT\|HÄNGT" bench/$N.log | cut -c1-120 | tr '\n' ';')" | tee bench/$N.sum
for k in $(seq 0 $((G-1))); do grep -q "KAPUTT" run/bench-$N-$k/out.log 2>/dev/null && cp run/bench-$N-$k/out.log bench/$N-kaputt-$k.log; done
rm -rf $(seq -f "run/bench-$N-%g" 0 $((G-1)))
