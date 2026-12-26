#!/bin/bash
# only.sh <name> <ids,mit,komma> [spiele] : nur diese Varianten, auf mehrere Spiele verteilt -> bench/<name>.log
S=@ABLAGE@; N=$1; G=${3:-3}; mkdir -p $S/bench $S/run; cd $S; t0=$(date +%s)
# Läufe, die mit ki- anfangen, sind Tests vom Sprachmodell: die brauchen den ganzen Rechner
if [ "${N#ki-}" != "$N" ]; then timeout 900 bash $S/kitest.sh $N > bench/$N.log 2>&1; exit 0; fi
for k in $(seq 0 $((G-1))); do I=$(echo $2 | tr , '\n' | awk -v g=$G -v k=$k 'NR%g==k' | paste -sd,); [ -n "$I" ] && (X="$X -Dbench.only=$I" python3 tools/bench.py $N-$k 0 1 > run/bench-$N-$k.txt 2>&1 &) ; sleep 1.5; done
while ps -eo args | grep -q "[t]ools/bench.py $N-"; do sleep 1; done
grep -h "BENCH\]\|Auto T-Tap\]\|\[SLAM\]" $(seq -f "run/bench-$N-%g/out.log" 0 $((G-1))) 2>/dev/null | sed -E 's/^\[[0-9:]+\] \[[^]]*\]: (\[STDOUT\]: )?//' > bench/$N.log
echo "$N: $(grep -c ERGEBNIS bench/$N.log) Ergebnisse in $(( $(date +%s)-t0 )) s; $(grep -h "ENDE\|KAPUTT\|HÄNGT" bench/$N.log | cut -c1-120 | tr '\n' ';')" | tee bench/$N.sum
for k in $(seq 0 $((G-1))); do grep -q "KAPUTT" run/bench-$N-$k/out.log 2>/dev/null && cp run/bench-$N-$k/out.log bench/$N-kaputt-$k.log; done
rm -rf $(seq -f "run/bench-$N-%g" 0 $((G-1)))
