# Baut nur die Prüf-Dateien neu. Die Dateien zum Hochladen bleiben, wie sie sind
bash @ABLAGE@/livetest22.sh 2>&1 | tail -4
cd /home/user/allah-client; for v in 1.21.11 26.2 26.3 26.4 26.4.1; do f=$(ls versions/$v/build/probe/*1.9.22+$v-probe.jar); [ "$f" -nt test/src/methodtest/LiveTest.java ] || echo "ALT $v"; cp -p "$f" @ABLAGE@/fertig1922/probe/; done
for f in @ABLAGE@/fertig1922/mods/*.jar; do cmp -s "$f" "dist/mods/$(basename "$f")" || echo "ANDERS $f"; done
for f in @ABLAGE@/fertig1922/live/*.jar; do cmp -s "$f" "live/out/$(basename "$f")" || echo "ANDERS $f"; done
echo "PROBE-FERTIG $(date +%T)"
