S=@ABLAGE@; cd /home/user/allah-client/injector || exit 1; export PATH=$PATH:/usr/local/go/bin GOTOOLCHAIN=go1.24.7
BILD=$S/app timeout 280 go test ./... 2>&1 | tail -15; echo GO-FERTIG
