#!/bin/bash
# holen.sh <ordner> : holt das Ergebnis vom Zweig servertest-ergebnis und entschlüsselt es
S=@ABLAGE@; Z=${1:?Ordner}; mkdir -p "$Z"; cd /home/user/allah-client || exit 1
git fetch -q --depth 1 origin +servertest-ergebnis:refs/remotes/origin/servertest-ergebnis || exit 1
git show origin/servertest-ergebnis:wort.bin > "$Z/wort.bin"; git show origin/servertest-ergebnis:aus.bin > "$Z/aus.bin"
openssl pkeyutl -decrypt -inkey $S/fern/privat.pem -pkeyopt rsa_padding_mode:oaep -in "$Z/wort.bin" -out "$Z/wort" && openssl enc -d -aes-256-cbc -pbkdf2 -in "$Z/aus.bin" -pass file:"$Z/wort" | tar xz -C "$Z" && ls "$Z/aus"
