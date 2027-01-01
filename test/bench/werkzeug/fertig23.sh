# Baut die Freigabe aus dem Stand, der gerade ausgecheckt ist, und legt alles nach fertig1923
S=@ABLAGE@; P=/home/user/allah-client; cd $P
bash $S/b.sh; echo "gebaut $(date +%T)"
bash live/build.sh 2>&1 | grep -iE "error|exception|fehl" | head; echo "live $(date +%T)"
bash $S/livetest23.sh 2>&1 | tail -3
rm -rf $S/fertig1923; mkdir -p $S/fertig1923/{mods,live,probe}
cp -p dist/mods/allah-client-1.9.23+*.jar $S/fertig1923/mods/; cp -p live/out/*.jar $S/fertig1923/live/; cp -p versions/*/build/probe/*1.9.23+*-probe.jar $S/fertig1923/probe/
git -C $P rev-parse HEAD > $S/fertig1923/stand.txt; ls $S/fertig1923/* | wc -l; echo "BAU-FERTIG $(date +%T)"
