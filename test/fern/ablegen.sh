#!/bin/bash
# Packt den Ordner aus/ ein, verschlüsselt ihn und legt ihn auf den Zweig servertest-ergebnis. Lesen kann ihn nur, wer den Schlüssel hat.
set -e
cd "$(dirname "$0")/../.."; mkdir -p aus; w=$(mktemp -d)
tar czf $w/aus.tgz aus
openssl rand -hex 32 > $w/wort
openssl enc -aes-256-cbc -pbkdf2 -in $w/aus.tgz -out $w/aus.bin -pass file:$w/wort
openssl pkeyutl -encrypt -pubin -inkey test/fern/offen.pem -pkeyopt rsa_padding_mode:oaep -in $w/wort -out $w/wort.bin
url=$(git remote get-url origin); kopf=$(git config --get http.https://github.com/.extraheader || true)
mkdir $w/zweig; cp $w/aus.bin $w/wort.bin $w/zweig/; cd $w/zweig
git init -q -b servertest-ergebnis; [ -n "$kopf" ] && git config http.https://github.com/.extraheader "$kopf"
git add . && git -c user.name=Servertest -c user.email=noreply@github.com commit -q -m "Ergebnis $GITHUB_RUN_ID"
git push -q -f "$url" servertest-ergebnis
echo abgelegt
