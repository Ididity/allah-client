# online200.sh : lädt alles Veröffentlichte wie ein Nutzer herunter und vergleicht es Byte für Byte mit dem Geprüften
S=@ABLAGE@; D=$(mktemp -d $S/online-XXXX); P=/home/user/allah-client; U=https://github.com/Ididity/allah-client/raw/main/dist; g=0
for f in MethodInjector.exe AllahInjector.exe method.json version.json mods/method-client-2.0.0+1.21.11.jar mods/method-client-2.0.0+26.2.jar mods/method-client-2.0.0+26.3.jar mods/method-client-2.0.0+26.4.jar mods/method-client-2.0.0+26.4.1.jar; do curl -sSL -m 90 --create-dirs -o "$D/$f" "$U/${f//+/%2B}" & done; wait
for f in $(cd $D && find . -type f | sed 's#^\./##' | sort); do if cmp -s "$D/$f" "$P/dist/$f"; then g=$((g+1)); echo "GLEICH $f"; else echo "ANDERS $f"; fi; done
cat $D/version.json; sha256sum $D/AllahInjector.exe | cut -c1-64; [ $g = 9 ] && echo "ONLINE GLEICH" || echo "NICHT FERTIG ($g von 9)"; rm -rf $D
