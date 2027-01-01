#!/bin/bash
# schnell22.sh ["mod 26.3" "live 26.3 fabric" ...] : ohne Angaben alles, sonst nur diese und der Rest bleibt stehen
# dieselben Prüfungen wie relF.sh und der Einspritz-Teil von alles22.sh, aber gemischt und drei zugleich
export S=@ABLAGE@; cd $S
export WH=854x480 LO=$S/fertig1922/live MODS=$S/fertig1922/mods PROBE=$S/fertig1922/probe
if [ $# = 0 ]; then : > relF.txt; : > relL.txt; : > schnell22.txt; set -- "mod 1.21.11" "mod 26.4.1" "mod 26.3" "mod 26.2" "mod 26.4" "live 26.4.1 vanilla" "live 1.21.11 vanilla" "live 1.21.11 fabric" "live 26.3 fabric"; fi
for j in "$@"; do read -r a v k <<< "$j"; if [ $a = mod ]; then sed -i "/^run $v:/d" relF.txt; else sed -i "/^$k$v:/d" relL.txt; fi; done; echo "$(date +%T) los: $*" >> schnell22.txt
job() { t0=$(date +%s)
  if [ $1 = mod ]; then rm -f $S/run/$2/out.log; T=400 timeout 430 python3 $S/tools/run.py $2 > /dev/null 2>&1; echo "run $2: $(grep -oE 'ENDE Fehler=[0-9]+|AssertionError' $S/run/$2/out.log | tail -1)" >> $S/relF.txt
  else while ! grep -q "^run $2:" $S/relF.txt; do sleep 1; done; T=400 timeout 430 python3 $S/tools/live.py $2 $3 > $S/rD-$3$2.txt 2>&1; echo "$3$2: $(grep -oE 'Phase again fertig, Fehler=[0-9]+|TESTFEHLER|FileNotFound|App zu.*' $S/rD-$3$2.txt | sort -u | tr '\n' ' ')" >> $S/relL.txt; fi
  echo "$(date +%T) $* fertig nach $(( $(date +%s)-t0 )) s" >> $S/schnell22.txt; }
export -f job
printf "%s\n" "$@" | xargs -P3 -L1 bash -c 'job $0 $1 $2'
echo "$(date +%T) ENDE" >> $S/schnell22.txt
