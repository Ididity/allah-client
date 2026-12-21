#!/bin/bash
# Baut die Injector-Programme. Vorher: gradle build; Fabric API je Version liegt in injector/api/<version>/
set -e; cd "$(dirname "$0")"; rm -rf data/mods
for d in api/*/; do v=$(basename "$d"); mkdir -p "data/mods/$v"; cp "$d"/fabric-api-*.jar "../dist/mods/allah-client-1.6.0+$v.jar" "data/mods/$v/"; done
export CGO_ENABLED=0; b() { GOOS=$1 GOARCH=$2 go build -trimpath -ldflags "-s -w $4" -o "../dist/$3" .; }
b windows amd64 AllahInjector.exe "-H=windowsgui"; b linux amd64 AllahInjector-linux ""; b darwin arm64 AllahInjector-mac-arm64 ""; b darwin amd64 AllahInjector-mac-intel ""
