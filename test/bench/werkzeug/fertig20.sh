# Baut die Freigabe aus dem Stand, der gerade ausgecheckt ist, und legt alles nach fertig1920
S=@ABLAGE@; P=/home/user/allah-client; cd $P
bash $S/b.sh; echo "gebaut $(date +%T)"
bash live/build.sh 2>&1 | grep -iE "error|exception|fehl" | head; echo "live $(date +%T)"
bash $S/livetest20.sh 2>&1 | tail -3
rm -rf $S/fertig1920; mkdir -p $S/fertig1920/{mods,live,probe}
cp -p dist/mods/method-client-1.9.20+*.jar $S/fertig1920/mods/; cp -p live/out/*.jar $S/fertig1920/live/; cp -p versions/*/build/probe/*1.9.20+*-probe.jar $S/fertig1920/probe/
git -C $P rev-parse HEAD > $S/fertig1920/stand.txt; ls $S/fertig1920/* | wc -l; echo "BAU-FERTIG $(date +%T)"
