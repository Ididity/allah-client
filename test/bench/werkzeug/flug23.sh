#!/bin/bash
# flug23.sh : spielt Falkenflug mit den fertigen Dateien in den vier Versionen, in denen es noch nicht lief. Hält so lange die Warteschlange von schnell23.sh an
export S=@ABLAGE@; cd $S; : > flug23.txt
X=$(pgrep -f '^xargs -P3 -L1 bash -c job' | head -1); [ -n "$X" ] && kill -STOP $X
while [ $(grep -c '^run' relF.txt) -lt 5 ]; do sleep 1; done; echo "$(date +%T) los" >> flug23.txt
one() { V=$1; D=flug GROSS=1280x720 MODS=$S/fertig1923/mods PROBE=$S/fertig1923/probe X="-Dprobe.flug=true -Dallahclient.favorites=$S/run/${V}flug/fav/favoriten.txt" T=220 timeout 240 python3 $S/tools/run.py $V > $S/flug23-$V.out 2>&1
  echo "flug $V: $(grep -aoE 'ENDE Fehler=[0-9]+|AssertionError' $S/run/${V}flug/out.log | tail -1), Bilder $(ls $S/run/${V}flug/screenshots | wc -l), $(cat $S/flug23-$V.out | tail -1)" >> $S/flug23.txt; }
export -f one
printf "%s\n" 1.21.11 26.2 26.3 26.4 | xargs -P2 -I{} bash -c 'one {}'
[ -n "$X" ] && kill -CONT $X; echo "$(date +%T) FLUG-ENDE" >> flug23.txt
