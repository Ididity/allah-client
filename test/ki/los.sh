#!/bin/bash
# los.sh <ausgabe> <wav…|absturz>: AI-Teil mit dem Windows-Java unter Wine
S=@ABLAGE@
A=$1; shift
cd $S/wintest
export WE="WINEDLLOVERRIDES=msvcp140,vcruntime140,vcruntime140_1=n,b"
Z=$(echo "Z:$S" | tr / '\\')
CP="$Z\\wintest\\out;$Z\\wintest\\lib\\gson-2.15.0.jar;$Z\\wintest\\lib\\jna-5.19.1-mojang.jar;$Z\\wintest\\lib\\jna-platform-5.19.1-mojang.jar"
timeout ${ZEIT:-500} bash $S/wine.sh $S/winrt/java/bin/java.exe -Xmx1g -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 "-Dmethodclient.ki=$Z\\${KI:-kirunwin}" -cp "$CP" methodclient.ai.WinTest "$@" > $A 2>&1
echo "ENDE $?" >> $A
