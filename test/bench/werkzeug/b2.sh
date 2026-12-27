# b2.sh : baut 26.4.1 (für die Testanlage) und 26.2 (für den Server)
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
t0=$(date +%s)
$S/gr/gradle-9.9.4/bin/gradle :26.4.1:build :26.2:build -q --continue 2>&1 | grep -A3 "error:" | sed 's/^ *//' | sort -u | head -40
bash test/bench/build.sh 2>&1 | grep -A2 "error:\|fertig" | head -20
echo "in $(( $(date +%s)-t0 )) s"
