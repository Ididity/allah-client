# bau.sh [Version] : baut eine oder alle Versionen samt Prüf-Mod, die Mods landen nur im Arbeitsordner und nicht in dist
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
P=${HTTPS_PROXY##*:}; P=${P%/}; [ -n "$P" ] && sed -i "s/proxyPort=.*/proxyPort=$P/" ~/.gradle/gradle.properties
t0=$(date +%s); V=${1:+:$1:}; mkdir -p $S/bau
$S/gr/gradle-9.9.4/bin/gradle ${V}build ${V}probeJar -Pprobe -q --continue > $S/bau/log.txt 2>&1; grep -A3 "error:\|went wrong\|FAILED" $S/bau/log.txt | sed 's/^ *//' | sort -u | head -${ZEILEN:-40}
mv -f dist/mods/method-client-2*.jar $S/bau/ 2>/dev/null; ls $S/bau/*.jar 2>/dev/null | wc -l; echo "BAU-ENDE nach $(( $(date +%s)-t0 )) s"
