#!/bin/bash
# Baut live/out: agent.jar und je Version die Jar zum Einweben. Vorher: gradle build (und einmal gradle cp für die Klassenpfade).
set -e; cd "$(dirname "$0")/.."; export -n JAVA_TOOL_OPTIONS _JAVA_OPTIONS; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
J=${JDK25:-/usr/lib/jvm/java-25-openjdk-amd64}/bin; G=~/.gradle/caches; V=$(sed -n 's/^version = "\([0-9.]*\).*/\1/p' mod.gradle); mkdir -p live/build live/out
g() { find $G/modules-2/files-2.1/$1 -name "$2" | grep -v sources | head -1; }
ASM=(); for m in asm asm-tree asm-commons asm-util asm-analysis; do ASM+=("$(g org.ow2.asm/$m "$m-9.10.1.jar")"); done
CP=$(IFS=:; echo "${ASM[*]}"):$(g net.fabricmc/tiny-remapper 'tiny-remapper-0.15.0.jar'):$(g net.fabricmc/mapping-io 'mapping-io-0.8.0.jar')
rm -rf live/build/agent live/build/tool; $J/javac --release 21 -nowarn --add-modules jdk.attach -d live/build/agent -cp "$CP" live/agent/methodlive/*.java 2>/dev/null || $J/javac -source 21 -target 21 -nowarn -d live/build/agent -cp "$CP" live/agent/methodlive/*.java
$J/javac -nowarn -d live/build/tool -cp "$CP:live/build/agent" live/tool/*.java
T="$CP:live/build/agent:live/build/tool"; $J/java -cp "$T" Shade live/out/agent.jar live/build/agent "${ASM[0]}" "${ASM[1]}"
L=$G/fabric-loom; libs() { tr ':' '\n' < build/cp-$1.txt | grep -vE 'minecraft-|fabric' | paste -sd:; }
conv() { $J/java -Xmx600m -cp "$T" Convert "$1" "$2" "$3" && $J/java -Xmx600m -cp "$T" Verify "$3" "$2"; }
P=(); for v in 26.2 26.3 26.4 26.4.1; do conv dist/mods/method-client-$V+$v.jar "$L/$v/minecraft-client.jar:$(libs $v)" live/out/$v.jar & P+=($!); done
v=1.21.11; M=$(ls -d $L/$v/loom.mappings*/mappings.tiny); O=$L/$v/minecraft-client.jar
N=$(tr ':' '\n' < build/cp-$v.txt | paste -sd:)
$J/java -Xmx1g -cp "$T" Remap $M named official versions/$v/build/dev/method-client-$V+$v-dev.jar live/build/$v-official.jar "$N"
conv live/build/$v-official.jar "$O:$(libs $v)" live/out/$v-vanilla.jar & P+=($!)
I=$(find $L/minecraftMaven -name 'minecraft-merged-intermediary-1.21.11*.jar' | head -1)
conv dist/mods/method-client-$V+$v.jar "$I:$(libs $v)" live/out/$v-fabric.jar & P+=($!)
r=0; for p in "${P[@]}"; do wait $p || r=1; done; exit $r
