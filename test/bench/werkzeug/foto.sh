# foto.sh name teile [version] : startet das fertig gebaute Spiel nur für Bilder. Ergebnis in $S/run/<version><name>/screenshots. Mehrere gleichzeitig gehen mit verschiedenen Namen.
S=@ABLAGE@; V=${3:-26.4.1}
D=$1 GROSS=${GROSS:-1280x720} MODS=$S/bau PROBE=/home/user/allah-client/versions/$V/build/probe X="-Dprobe.look=$2 ${X:-}" T=${T:-110} timeout 120 python3 $S/tools/run.py $V
grep -a "PROBE\|Exception\|Error" $S/run/$V$1/out.log | grep -v "^\s*at" | head -8; ls $S/run/$V$1/screenshots 2>/dev/null | tr '\n' ' '; echo "FOTO-ENDE $1"
