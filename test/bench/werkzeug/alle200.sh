# alle20.sh : baut alle fünf Versionen, die Klassenpfade und die Dateien zum Einweben. Die Mods liegen nur kurz in dist/mods und danach wieder in $S/bau
S=@ABLAGE@; cd /home/user/allah-client; t0=$(date +%s)
bash $S/bau.sh | tail -3
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64; env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS $S/gr/gradle-9.9.4/bin/gradle cp -q 2>&1 | head -5
cp -p $S/bau/method-client-2*.jar dist/mods/; bash live/build.sh 2>&1 | grep -iE "fehler|error|exception" | head -20; rm -f dist/mods/method-client-2*.jar
ls -la live/out | tail -8; git status --short | head -5; echo "ALLE-ENDE nach $(( $(date +%s)-t0 )) s"
