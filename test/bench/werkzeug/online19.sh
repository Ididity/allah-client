# Lädt das hochgeladene Programm wie ein Nutzer herunter und vergleicht es Byte für Byte mit dem geprüften
S=@ABLAGE@; D=$(mktemp -d $S/online-XXXX); P=/home/user/allah-client
curl -sSL -m 90 -o $D/a.exe "https://github.com/Ididity/allah-client/raw/main/dist/MethodInjector.exe" & curl -sSL -m 60 -o $D/v.json "https://github.com/Ididity/allah-client/raw/main/dist/version.json" & wait
cat $D/v.json; echo; ls -l $D/a.exe | awk '{print $5" Bytes"}'; sha256sum $D/a.exe | cut -c1-64
cmp $D/a.exe $P/dist/MethodInjector.exe && cmp $D/v.json $P/dist/version.json && echo "ONLINE GLEICH"
rm -rf $D
