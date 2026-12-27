#!/usr/bin/env python3
# verbrauch.py <läufe…> : wie viele Obsidian und Crystals gehen pro Kampf drauf, und wie weit dreht die Kamera hin und her
import re,sys,glob,os,math
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def lies(n):
    d={}; cur=None; o=c=b=0; sides=[]
    for f in dateien(n):
        cur=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: cur=int(l.split('START ')[1].split('|')[0]); o=c=b=0; sides=[]; me=him=None
            elif cur is not None and 'Auto T-Tap]' in l:
                m=re.search(r'\] t\d+ (Obsidian|Crystal) (gesetzt|gesprengt) bei (-?\d+), (-?\d+), (-?\d+)(?:, Gegner (-?[\d.]+) \S+ (-?[\d.]+), ich (-?[\d.]+) \S+ (-?[\d.]+))?',l)
                if m:
                    if m.group(1)=='Obsidian': o+=1
                    elif m.group(2)=='gesetzt': c+=1
                    else:
                        b+=1
                        ex,ez,ix,iz=[float(x) for x in m.groups()[5:9]]; x=int(m.group(3))+.5; z=int(m.group(5))+.5
                        # links oder rechts von der Linie ich -> er
                        s=(ex-ix)*(z-iz)-(ez-iz)*(x-ix); sides.append(1 if s>0 else -1)
            elif 'ERGEBNIS ' in l and cur is not None:
                d[cur]=(o,c,b,sum(1 for i in range(1,len(sides)) if sides[i]!=sides[i-1]),len(sides)); cur=None
    return d
ns=sys.argv[1:]; D={n:lies(n) for n in ns}; gem=sorted(set.intersection(*[set(d) for d in D.values()]))
for n in ns:
    v=[D[n][i] for i in gem]; k=max(1,len(v))
    print(f'{n:9} {len(v)} Kämpfe: Obsidian {sum(x[0] for x in v)/k:.2f}, Crystals gesetzt {sum(x[1] for x in v)/k:.2f}, gesprengt {sum(x[2] for x in v)/k:.2f}, Seite gewechselt {sum(x[3] for x in v)/max(1,sum(max(0,x[4]-1) for x in v))*100:.0f} %')
