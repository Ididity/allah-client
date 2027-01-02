#!/bin/bash
# reden.sh <name> <jar> <wav,wav,...> : redet im echten Spiel über die Sprechtaste mit der KI, mit nachgebautem Mikrofon und Lautsprecher
S=@ABLAGE@; cd $S; N=$1; export XDG_RUNTIME_DIR=$S/pulse
parec -d laut.monitor --latency-msec=50 --format=s16le --rate=16000 --channels=1 --raw > mictest/$N-laut.raw 2>/dev/null & P=$!
T=420 JAR=$2 X="-Dbench.bild=true -Dbench.ki=true -Dbench.only=4 -Dbench.mikro=$S/pulse -Dbench.ton=$3 -Dbench.bilder=$S/kibild -Dmethodclient.ki=$S/kirun -Dorg.lwjgl.openal.libname=/usr/lib/x86_64-linux-gnu/libopenal.so.1" python3 tools/bench.py $N 0 1
kill $P
grep -h "KI REDEN\|KI Bild\|KAPUTT\|KI fertig" run/bench-$N/out.log | sed 's/.*\[BENCH\] //' > bench/$N.log
python3 - mictest/$N-laut.raw <<'P' >> bench/$N.log
import sys,array
d=array.array('h'); f=open(sys.argv[1],'rb').read(); d.frombytes(f[:len(f)//2*2]); r=16000; z=[max(abs(x) for x in d[i:i+r]) if d[i:i+r] else 0 for i in range(0,len(d),r)]
print('Lautsprecher, lauteste Stelle je Sekunde (in Tausend):',' '.join(str(x//1000) for x in z))
P
echo REDEN-FERTIG >> bench/$N.log
