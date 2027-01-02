# flug.sh name stile [version] : spielt Flappy Falke im gebauten Stand im Startbildschirm, mit Bildern
S=@ABLAGE@; V=${3:-26.4.1}
D=$1 GROSS=${GROSS:-1280x720} MODS=$S/bau PROBE=/home/user/allah-client/versions/$V/build/probe X="-Dprobe.flug=true -Dprobe.stil=$2 -Dmethodclient.favorites=$S/run/$V$1/fav/favoriten.txt ${X:-}" T=${T:-110} timeout 120 python3 $S/tools/run.py $V
grep -a "PROBE\|NoSuchMethod\|ClassCast" $S/run/$V$1/out.log | grep -v "^\s*at" | head -8; ls $S/run/$V$1/screenshots 2>/dev/null | tr '\n' ' '; echo "FLUG-ENDE $1"
