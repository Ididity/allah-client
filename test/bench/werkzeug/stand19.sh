# Stand der Endprüfung. Zählt nur Protokolle, die NACH dem Start dieser Prüfung geschrieben wurden.
S=@ABLAGE@; M=$S/fertig1919/stand.txt
echo "relF: $(cat $S/relF.txt 2>/dev/null | tr '\n' ';')"; echo "relL: $(cat $S/relL.txt 2>/dev/null | tr '\n' ';')"
for v in 26.4.1 1.21.11 26.3 26.2 26.4; do
  f=$S/run/$v/out.log
  if [ -f $f ] && [ $f -nt $M ]; then echo "mod  $v: $(grep -h PROBE $f | sed 's/.*\[PROBE\]//' | tail -1 | cut -c1-100) | falsch: $(grep -h PROBE $f | grep FAIL | sed 's/.*\[PROBE\]//' | tr '\n' ';')"
  else echo "mod  $v: noch nicht mit 1.9.19 gelaufen"; fi
done
for v in 26.4.1 1.21.11; do
  f=$S/live/$v-vanilla/out.log
  if [ -f $f ] && [ $f -nt $S/relF.txt ] && grep -q ALLEF-FERTIG $S/relF.txt; then echo "live $v: $(grep -h PROBE $f | grep -c ' OK ') ok, $(grep -h PROBE $f | sed 's/.*\[PROBE\]//' | tail -1 | cut -c1-90) | falsch: $(grep -h PROBE $f | grep FAIL | sed 's/.*\[PROBE\]//' | sort | uniq -c | tr '\n' ';')"
  else echo "live $v: noch nicht mit der neuen Prüfung gelaufen"; fi
done
