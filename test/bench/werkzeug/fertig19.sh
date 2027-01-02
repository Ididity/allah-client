# Baut die Freigabe aus dem Stand, der gerade ausgecheckt ist, und legt alles nach fertig1919
S=@ABLAGE@; P=/home/user/allah-client; cd $P
bash $S/b.sh; echo "gebaut $(date +%T)"
bash live/build.sh 2>&1 | grep -iE "error|exception|fehl" | head; echo "live $(date +%T)"
bash $S/livetest19.sh 2>&1 | tail -3
rm -rf $S/fertig1919; mkdir -p $S/fertig1919/{mods,live,probe}
cp -p dist/mods/method-client-1.9.19+*.jar $S/fertig1919/mods/; cp -p live/out/*.jar $S/fertig1919/live/; cp -p versions/*/build/probe/*1.9.19+*-probe.jar $S/fertig1919/probe/
git -C $P rev-parse HEAD > $S/fertig1919/stand.txt; ls $S/fertig1919/* | wc -l; echo "BAU-FERTIG $(date +%T)"
