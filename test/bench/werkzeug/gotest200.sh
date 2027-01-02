# gotest200.sh : alle Prüfungen vom Programm
S=@ABLAGE@; cd /home/user/allah-client/injector || exit 1; export PATH=$PATH:/usr/local/go/bin GOTOOLCHAIN=go1.24.7
BILD=$S/app timeout 420 nice -n 10 go test ./... > $S/gotest200.txt 2>&1; tail -15 $S/gotest200.txt; echo GO-FERTIG
