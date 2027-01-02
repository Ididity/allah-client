#!/bin/bash
# Baut die Programme. Vorher: live/build.sh. Symbol und Fassung stehen in winres/; nach Änderungen dort:
#   go run ./icon winres/icon.png; go-winres make --arch amd64 --out rsrc   (github.com/tc-hib/go-winres)
set -e; cd "$(dirname "$0")"; mkdir -p data/live; rm -f data/live/*.jar; cp ../live/out/*.jar data/live/
V=$(sed -n 's/^version = "\([0-9.]*\)+.*/\1/p' ../mod.gradle); [ -n "$V" ]
export CGO_ENABLED=0; b() { GOOS=$1 GOARCH=$2 go build -trimpath -ldflags "-s -w -X main.version=$V $4" -o "../dist/$3" .; }
b windows amd64 MethodInjector.exe "-H=windowsgui" & b linux amd64 MethodInjector-linux "" & wait
b darwin arm64 MethodInjector-mac-arm64 "" & b darwin amd64 MethodInjector-mac-intel "" & wait
# Danach fragt die App beim Start. Muss immer zur EXE daneben passen.
printf '{"version":"%s","sha256":"%s"}\n' "$V" "$(sha256sum ../dist/MethodInjector.exe | cut -d" " -f1)" > ../dist/method.json
