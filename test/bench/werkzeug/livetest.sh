VER=$(sed -n 's/^version = "\([0-9.]*\).*/\1/p' /home/user/allah-client/mod.gradle)
S=@ABLAGE@; cd /home/user/allah-client; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; mkdir -p $S/livetest/ta; L=$S/livetest
cat > $L/TA.java <<'X'
public class TA { public static void main(String[] a) throws Exception { var v=com.sun.tools.attach.VirtualMachine.attach(a[0]); v.loadAgent(a[1],a[2]); v.detach(); } }
X
$J/javac --release 21 --add-modules jdk.attach -cp live/out/agent.jar -d $L/ta $L/TA.java live/test/livetest/TestAgent.java 2>&1 | grep error ; ls $L/ta
printf 'Agent-Class: livetest.TestAgent\nCan-Retransform-Classes: true\n' > $L/m; $J/jar cfm $L/ta.jar $L/m -C $L/ta .
JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64 $S/gr/gradle-9.9.4/bin/gradle probeJar -Pprobe -q 2>&1 | grep -A3 "error:"
for v in 26.2 26.3 26.4 26.4.1; do for k in vanilla fabric; do mkdir -p $L/$v-$k; unzip -oq versions/$v/build/probe/*$VER+$v-probe.jar 'allahtest/LiveTest.class' -d $L/$v-$k || unzip -oq versions/$v/build/dev/*$VER+$v-probe-dev.jar 'allahtest/LiveTest.class' -d $L/$v-$k; done; done
v=1.21.11; mkdir -p $L/$v-fabric $L/$v-vanilla; unzip -oq versions/$v/build/probe/*$VER+$v-probe.jar 'allahtest/LiveTest.class' -d $L/$v-fabric
C=~/.gradle/caches; g() { find $C/modules-2/files-2.1/$1 -name "$2" | grep -v sources | head -1; }; T=live/build/tool:$(g net.fabricmc/tiny-remapper 'tiny-remapper-0.15.0.jar'):$(g net.fabricmc/mapping-io 'mapping-io-0.8.0.jar'); for m in asm asm-tree asm-commons asm-util asm-analysis; do T=$T:$(g org.ow2.asm/$m "$m-9.10.1.jar"); done
$J/java -cp $T Remap $(ls -d $C/fabric-loom/$v/loom.mappings*/mappings.tiny) named official versions/$v/build/dev/*$VER+$v-probe-dev.jar $L/o.jar $(cat build/cp-$v.txt) && unzip -oq $L/o.jar 'allahtest/LiveTest.class' -d $L/$v-vanilla
find $L -name LiveTest.class | wc -l
