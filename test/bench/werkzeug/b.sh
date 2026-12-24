cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
G=@ABLAGE@/gr/gradle-9.9.4/bin/gradle
$G build probeJar -Pprobe -q --continue 2>&1 | grep -A3 "error:" | sed 's/^ *//' | sort -u | head -60
