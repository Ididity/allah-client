#!/bin/bash
# bau.sh : übersetzt den KI-Teil samt Prüfprogramm für den Windows-Test
S=@ABLAGE@
cd $S/wintest
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
G=$(ls lib/*.jar | paste -sd:)
A=/home/user/allah-client/src/main/java/methodclient/ai
/usr/lib/jvm/java-25-openjdk-amd64/bin/javac -encoding UTF-8 --release 21 -cp "$G" -d out $A/Engine.java $A/Talk.java $A/Jobs.java $A/Wish.java stub/methodclient/ai/Facts.java WinTest.java 2>&1 | grep -v "^Note\|warning" | head -8
echo gebaut
