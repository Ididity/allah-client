#!/bin/bash
# q.sh <name> <von> <bis> [-D Angaben] : merkt sich die gebauten Dateien und stellt den Lauf hinten an. Mit ONLY=1,2,3 nur diese Varianten, mit GAMES=3 weniger Spiele gleichzeitig
S=@ABLAGE@; P=/home/user/allah-client; N=$1; A=$2; B=$3; shift 3
[ -s $S/bench/$N.log ] && { echo "Den Lauf $N gibt es schon, nimm einen neuen Namen"; exit 1; }
cp ${JAR:-$(ls -t $P/dist/mods/method-client-*+26.4.1.jar | head -1)} $S/jars/$N.jar; cp $P/build/bench/bench.jar $S/jars/$N-bench.jar
echo "$N|$A|$B|-Dmethodclient.ttaptrace=true $*|$ONLY|$GAMES" > $S/queue/$(date +%s%N).job
pgrep -f "[s]cratchpad/qw.sh" > /dev/null || (nohup bash $S/qw.sh > $S/qw.out 2>&1 &)
ls $S/queue | wc -l
