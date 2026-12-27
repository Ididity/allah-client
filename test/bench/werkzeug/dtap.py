#!/usr/bin/env python3
# dtap.py <name> ... : D-Tap-Läufe: wie oft zwei Pops, wie viele Crystals, wie lange, und die, die nicht klappten
import sys,os
S=os.environ.get('S') or os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
for name in sys.argv[1:]:
    z={}
    try: L=open(f'{S}/bench/{name}.log',errors='replace')
    except OSError: print(name,'nichts'); continue
    for l in L:
        if 'ERGEBNIS ' in l:
            f=l.split('ERGEBNIS ')[1].rstrip().split('|'); z[int(f[0])]=f
    n=len(z); ok=sum(int(f[17])>=2 for f in z.values()); c={}
    for f in z.values(): c[f[19]]=c.get(f[19],0)+1
    print(name,n,'Kämpfe, 2 Pops',ok,f'= {100*ok/max(1,n):.0f} %; Crystals',dict(sorted(c.items())),'; Ticks im Mittel',round(sum(int(f[21]) for f in z.values())/max(1,n),1))
    for i,f in sorted(z.items()):
        if int(f[17])<2: print('  ',i,f[1],f[11],f[12],'Pops',f[17],'Crystals',f[19],f[23][:130])
