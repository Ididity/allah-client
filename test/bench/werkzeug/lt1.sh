# lt1.sh <version> : baut nur die Prüfklasse für eine Version neu
VER=$(sed -n 's/^version = "\([0-9.]*\).*/\1/p' /home/user/allah-client/mod.gradle)
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; L=$S/livetest; v=$1; J=/usr/lib/jvm/java-25-openjdk-amd64/bin
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 timeout 240 $S/gr/gradle-9.9.4/bin/gradle :$v:probeJar -Pprobe -q 2>&1 | grep -A3 "error:"
if [ $v = 1.21.11 ]; then
  mkdir -p $L/$v-fabric $L/$v-vanilla; unzip -oq versions/$v/build/probe/*$VER+$v-probe.jar 'methodtest/LiveTest.class' -d $L/$v-fabric
  C=~/.gradle/caches; g() { find $C/modules-2/files-2.1/$1 -name "$2" | grep -v sources | head -1; }
  T=live/build/tool:$(g net.fabricmc/tiny-remapper 'tiny-remapper-0.15.0.jar'):$(g net.fabricmc/mapping-io 'mapping-io-0.8.0.jar'); for m in asm asm-commons asm-tree asm-util asm-analysis; do T=$T:$(g org.ow2.asm/$m "$m-9.*.jar"); done
  $J/java -cp $T Remap $(ls -d $C/fabric-loom/$v/loom.mappings*/mappings.tiny) named official versions/$v/build/dev/*$VER+$v-probe-dev.jar $L/o.jar $(cat build/cp-$v.txt) && unzip -oq $L/o.jar 'methodtest/LiveTest.class' -d $L/$v-vanilla
else
  for k in vanilla fabric; do mkdir -p $L/$v-$k; unzip -oq versions/$v/build/probe/*$VER+$v-probe.jar 'methodtest/LiveTest.class' -d $L/$v-$k; done
fi
ls -la --time-style=+%T $L/$v-*/methodtest/LiveTest.class | cut -c25-; echo ende
