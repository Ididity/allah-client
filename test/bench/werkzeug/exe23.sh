# Baut die Programme aus genau den geprüften Dateien
S=@ABLAGE@; cd /home/user/allah-client || exit 1; export PATH=$PATH:/usr/local/go/bin GOTOOLCHAIN=go1.24.7
for f in $S/fertig1923/live/*.jar; do cmp -s "$f" "live/out/$(basename "$f")" || { echo "ANDERS $(basename "$f")"; exit 1; }; done
bash injector/build.sh && echo "EXE-FERTIG $(cat dist/version.json)"
