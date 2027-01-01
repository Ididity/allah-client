#!/bin/bash
# bauen.sh <Server-Ordner> : baut das Mess-Plugin gegen den Paper-Server in diesem Ordner und legt es hinein. Nur für den eigenen Test-Server.
set -e
H=$(cd "$(dirname "$0")"; pwd); O=$(mktemp -d)
javac -nowarn -cp "$(find "$1/libraries" -name '*.jar' | tr '\n' ':')" -d "$O" "$H/Messung.java"
cp "$H/plugin.yml" "$O/"; jar cf "$1/plugins/messung.jar" -C "$O" .; rm -rf "$O"; echo "liegt in $1/plugins/messung.jar, schreibt nach dem Neustart $1/messung.log"
