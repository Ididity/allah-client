# exe20.sh : baut die Programme vom Method Client aus live/out (Go 1.24.7) und prüft, ob alles wirklich drinsteckt
S=@ABLAGE@; cd /home/user/allah-client || exit 1; export PATH=$PATH:/usr/local/go/bin GOTOOLCHAIN=go1.24.7
bash injector/build.sh && python3 $S/tools/exepruef.py dist/MethodInjector.exe live/out method.json; cat dist/method.json; ls -la dist/Method*; echo EXE-ENDE
