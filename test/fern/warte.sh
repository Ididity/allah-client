#!/bin/bash
# warte.sh <ordner> : wartet auf den letzten Lauf, holt das Ergebnis und zeigt das Wichtigste
S=@ABLAGE@; sleep 15
for i in $(seq 1 90); do st=$(bash $S/fern/stand.sh 2>/dev/null); echo "$st" | grep -q completed && break; sleep 10; done
echo "$st"; mkdir -p $1; bash $S/fern/holen.sh $1 > /dev/null 2>&1; cd $1/aus && grep -a "NICHT DRAUF\|bin drauf\|OP \|Platz [0-9]\|\[PROBE\]\|ABBRUCH\|INVENTAR\|nah\b\|nicht bereit\|RAUS\|aufger\|kommt nicht\|Schwierigkeit jetzt\|fällt aus" ich.log | grep -v "Auto T-Tap" | cut -c1-230
