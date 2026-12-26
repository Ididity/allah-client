# zusammen.sh <läufe…> : Triple-Quote, Tode, Schläge und Zeiten auf einen Blick
S=@ABLAGE@; cd $S
for f in "$@"; do
  L=$(cat bench/$f.log 2>/dev/null || cat run/bench-$f-*/out.log 2>/dev/null)
  echo "$L" | grep "ERGEBNIS" | sed 's/.*ERGEBNIS //' | awk -F'|' -v f=$f '$15!="lief"{x++; next} {n++; if($18>=3)k++; if($18>=2)z++; if($18>=1)e++; if($0 ~ /Tode [1-9]/)t++} END{printf "%s: %d Kämpfe (%d ungültig), 3 Pops %d = %.1f %%, 2: %.1f %%, 1: %.1f %%\n", f, n, x, k, 100*k/n, 100*z/n, 100*e/n}'
  python3 tools/moeglich.py $f; python3 tools/zeiten.py $f 2>/dev/null | grep Triple
done
