# predsum.py <log> : fasst die Vorhersage-Fehler zusammen (nach Gegner-Art und Vorausschau in Ticks)
import sys,re,collections
g=collections.defaultdict(lambda:[0,0,0,0,0])
for z in open(sys.argv[1],errors='replace'):
    m=re.search(r'VORHERSAGE (\S+) Phase (\d+) Ticks (\d+) n (\d+) seitlich mitte ([\d.]+) 90% ([\d.]+) hoehe mitte ([\d.]+) 90% ([\d.]+)',z)
    if m:
        k=(m[1],int(m[3])); n=int(m[4]); a=g[k]; a[0]+=n
        for i in range(4): a[i+1]+=n*float(m[5+i])
for k,a in sorted(g.items()):
    n=a[0]; print(f'{k[0]:7s} {k[1]:3d} Ticks voraus  n {n:6d}  seitlich {a[1]/n:.3f} (90% {a[2]/n:.2f})  hoehe {a[3]/n:.3f} (90% {a[4]/n:.2f})')
