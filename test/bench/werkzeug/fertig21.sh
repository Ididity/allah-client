# Baut die Freigabe aus dem Stand, der gerade ausgecheckt ist, und legt alles nach fertig1921
S=@ABLAGE@; P=/home/user/allah-client; cd $P
bash $S/b.sh; echo "gebaut $(date +%T)"
bash live/build.sh 2>&1 | grep -iE "error|exception|fehl" | head; echo "live $(date +%T)"
bash $S/livetest21.sh 2>&1 | tail -3
rm -rf $S/fertig1921; mkdir -p $S/fertig1921/{mods,live,probe}
cp -p dist/mods/method-client-1.9.21+*.jar $S/fertig1921/mods/; cp -p live/out/*.jar $S/fertig1921/live/; cp -p versions/*/build/probe/*1.9.21+*-probe.jar $S/fertig1921/probe/
git -C $P rev-parse HEAD > $S/fertig1921/stand.txt; ls $S/fertig1921/* | wc -l; echo "BAU-FERTIG $(date +%T)"
