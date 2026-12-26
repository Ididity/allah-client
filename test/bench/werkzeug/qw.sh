#!/bin/bash
# qw.sh : arbeitet die Warteschlange ab, immer ein Lauf mit sechs Spielen, oder so vielen, wie GAMES beim Anstellen gesagt hat
S=@ABLAGE@; cd $S
# Immer nur ein Arbeiter: Zwei gleichzeitig haben den Rechner einmal überlastet
exec 9>$S/qw.lock; flock -n 9 || exit 0
while true; do
  while ps -eo args | grep -q "[t]ools/bench.py"; do sleep 1; done
  J=$(ls queue/*.job 2>/dev/null | head -1); [ -z "$J" ] && exit 0
  G=; IFS='|' read -r N A B X O G < $J; G=${G:-6}; mv $J queue/$N.laeuft
  export X JAR=$S/jars/$N.jar BENCHJAR=$S/jars/$N-bench.jar
  if [ -n "$O" ]; then bash only.sh $N $O $G > bench/$N.out 2>&1; else bash benchall.sh $N $G $A $B > bench/$N.out 2>&1; fi
  rm -f queue/$N.laeuft jars/$N.jar jars/$N-bench.jar
done
