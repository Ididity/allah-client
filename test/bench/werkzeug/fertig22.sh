# Baut die Freigabe aus dem Stand, der gerade ausgecheckt ist, und legt alles nach fertig1922
S=@ABLAGE@; P=/home/user/allah-client; cd $P
bash $S/b.sh; echo "gebaut $(date +%T)"
bash live/build.sh 2>&1 | grep -iE "error|exception|fehl" | head; echo "live $(date +%T)"
bash $S/livetest22.sh 2>&1 | tail -3
rm -rf $S/fertig1922; mkdir -p $S/fertig1922/{mods,live,probe}
cp -p dist/mods/method-client-1.9.22+*.jar $S/fertig1922/mods/; cp -p live/out/*.jar $S/fertig1922/live/; cp -p versions/*/build/probe/*1.9.22+*-probe.jar $S/fertig1922/probe/
git -C $P rev-parse HEAD > $S/fertig1922/stand.txt; ls $S/fertig1922/* | wc -l; echo "BAU-FERTIG $(date +%T)"
