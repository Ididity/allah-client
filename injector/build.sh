#!/bin/bash
# Baut die Injector-Programme. Vorher: live/build.sh
set -e; cd "$(dirname "$0")"; mkdir -p data/live; rm -f data/live/*.jar; cp ../live/out/*.jar data/live/
export CGO_ENABLED=0; b() { GOOS=$1 GOARCH=$2 go build -trimpath -ldflags "-s -w $4" -o "../dist/$3" .; }
b windows amd64 AllahInjector.exe "-H=windowsgui" & b linux amd64 AllahInjector-linux "" & wait
b darwin arm64 AllahInjector-mac-arm64 "" & b darwin amd64 AllahInjector-mac-intel "" & wait
