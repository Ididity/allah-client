#!/bin/bash
# q.sh <name> <von> <bis> [-D Angaben] : merkt sich die gebauten Dateien und stellt den Lauf hinten an. Mit ONLY=1,2,3 nur diese Varianten
S=@ABLAGE@; P=/home/user/allah-client; N=$1; A=$2; B=$3; shift 3
cp $(ls $P/dist/mods/allah-client-*+26.4.1.jar | tail -1) $S/jars/$N.jar; cp $P/build/bench/bench.jar $S/jars/$N-bench.jar
echo "$N|$A|$B|-Dallahclient.ttaptrace=true $*|$ONLY" > $S/queue/$(date +%s%N).job
pgrep -f "[s]cratchpad/qw.sh" > /dev/null || (nohup bash $S/qw.sh > $S/qw.out 2>&1 &)
ls $S/queue | wc -l
