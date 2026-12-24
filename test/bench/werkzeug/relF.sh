S=@ABLAGE@; export S
run() { rm -f $S/run/$1/out.log; T=300 timeout 330 python3 $S/tools/run.py $1 >/dev/null 2>&1; echo "run $1: $(grep -oE 'ENDE Fehler=[0-9]+|AssertionError' $S/run/$1/out.log|tail -1)"; }
export -f run; printf '%s\n' 26.4.1 1.21.11 26.3 26.2 26.4 | xargs -P2 -I{} bash -c 'run {}'; echo ALLEF-FERTIG
