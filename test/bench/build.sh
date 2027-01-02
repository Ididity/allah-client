#!/bin/bash
# Baut die Testanlage für 26.4.1. Braucht vorher: ./gradlew :26.4.1:cp und den fertigen Client in dist/mods.
cd "$(dirname "$0")" || exit 1
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
J=${JAVA25:-/usr/lib/jvm/java-25-openjdk-amd64}/bin
P=$(cd ../.. && pwd)
CP=$(cat "$P/build/cp-26.4.1.txt"):${CLIENTJAR:-$(ls -t "$P"/dist/mods/method-client-*+26.4.1.jar | head -1)}:$(ls ~/.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/fabric-client-gametest-api-v1/6.0.27*/*/*.jar | grep -v sources | head -1)
rm -rf "$P/build/bench"; mkdir -p "$P/build/bench/c"
"$J/javac" --release 25 -nowarn -proc:none -encoding UTF-8 -cp "$CP" -d "$P/build/bench/c" $(find src -name '*.java') || exit 1
cp res/* "$P/build/bench/c/"
"$J/jar" --create --file "$P/build/bench/bench.jar" -C "$P/build/bench/c" . && echo fertig
