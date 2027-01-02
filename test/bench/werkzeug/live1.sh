# live1.sh <ordner> [jar] : macht aus der gebauten 26.4.1-Jar die zum Einweben, in einen eigenen Ordner (live/out bleibt unberührt)
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
J=/usr/lib/jvm/java-25-openjdk-amd64/bin; G=~/.gradle/caches; O=${1:?Ordner fehlt}; mkdir -p "$O"
g() { find $G/modules-2/files-2.1/$1 -name "$2" | grep -v sources | head -1; }
ASM=(); for m in asm asm-tree asm-commons asm-util asm-analysis; do ASM+=("$(g org.ow2.asm/$m "$m-9.10.1.jar")"); done
CP=$(IFS=:; echo "${ASM[*]}"):$(g net.fabricmc/tiny-remapper 'tiny-remapper-0.15.0.jar'):$(g net.fabricmc/mapping-io 'mapping-io-0.8.0.jar')
T="$CP:live/build/agent:live/build/tool"; v=26.4.1
libs() { tr ':' '\n' < build/cp-$1.txt | grep -vE 'minecraft-|fabric' | paste -sd:; }
B="$G/fabric-loom/$v/minecraft-client.jar:$(libs $v)"; I=${2:-$(ls -t dist/mods/method-client-*+$v.jar | head -1)}
$J/java -Xmx600m -cp "$T" Convert "$I" "$B" "$O/$v.jar" && $J/java -Xmx600m -cp "$T" Verify "$O/$v.jar" "$B" && cp live/out/agent.jar "$O/agent.jar" && echo "fertig: $(ls "$O" | paste -sd' ')"
