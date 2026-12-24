# b1.sh : baut nur 26.4.1 und die Testanlage (schnell), danach alle Versionen im Hintergrund -> b.out
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
t0=$(date +%s)
$S/gr/gradle-9.9.4/bin/gradle :26.4.1:build -q 2>&1 | grep -A3 "error:" | sed 's/^ *//' | sort -u | head -40
bash test/bench/build.sh 2>&1 | grep -A2 "error:\|fertig" | head -20
echo "in $(( $(date +%s)-t0 )) s"
[ -n "$1" ] || (nohup bash $S/b.sh > $S/b.out 2>&1; echo "alle: fertig" >> $S/b.out) > /dev/null 2>&1 &
