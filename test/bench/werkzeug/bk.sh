# bk.sh [version] : baut die Arbeitskopie mit der KI, nur eine Version
S=@ABLAGE@; cd $S/kitree; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
t0=$(date +%s)
$S/gr/gradle-9.9.4/bin/gradle ${1:+:$1:}build -q --continue 2>&1 | grep -A3 "error:\|went wrong\|FAILED" | sed 's/^ *//' | sort -u | head -60
echo "fertig in $(( $(date +%s)-t0 )) s"
