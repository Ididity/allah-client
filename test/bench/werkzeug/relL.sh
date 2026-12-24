S=@ABLAGE@; export S
live() { T=300 timeout 330 python3 $S/tools/live.py $1 vanilla > $S/rD-live$1.txt 2>&1; echo "live$1: $(grep -oE 'Phase again fertig, Fehler=[0-9]+|TESTFEHLER|FileNotFound|App zu.*' $S/rD-live$1.txt|sort -u|tr '\n' ' ')"; }
export -f live; printf '%s\n' 26.4.1 1.21.11 | xargs -P2 -I{} bash -c 'live {}'; echo ALLEL-FERTIG
