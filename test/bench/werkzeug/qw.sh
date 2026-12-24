#!/bin/bash
# qw.sh : arbeitet die Warteschlange ab, immer ein Lauf mit sechs Spielen
S=@ABLAGE@; cd $S
while true; do
  while ps -eo args | grep -q "[t]ools/bench.py"; do sleep 1; done
  J=$(ls queue/*.job 2>/dev/null | head -1); [ -z "$J" ] && exit 0
  IFS='|' read -r N A B X O < $J; mv $J queue/$N.laeuft
  export X JAR=$S/jars/$N.jar BENCHJAR=$S/jars/$N-bench.jar
  if [ -n "$O" ]; then bash only.sh $N $O 6 > bench/$N.out 2>&1; else bash benchall.sh $N 6 $A $B > bench/$N.out 2>&1; fi
  rm -f queue/$N.laeuft jars/$N.jar jars/$N-bench.jar
done
