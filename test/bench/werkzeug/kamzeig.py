#!/usr/bin/env python3
# kamzeig.py <lauf> <kampf> : jeder Tick eines Triples: Drehung in diesem Tick, Tempo am Anfang/Mitte/Ende, Tasten und was der Client gerade tut
import sys,math,re
S='@ABLAGE@/bench/'
n,k=sys.argv[1],sys.argv[2]
L=open(S+n+'.log',errors='replace').read().split('\n')
e=next(i for i,l in enumerate(L) if '] ERGEBNIS '+k+'|' in l); a=e
while a>0 and 'ERGEBNIS' not in L[a-1]: a-=1
tat=[];last=None
for l in L[a:e]:
    i=l.find('[BENCH] KAM ')
    m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
    if i<0:
        if m and re.search(r'gesetzt|Gesprengt|Schlag in|Schlag mit|Blick noch|kann noch|Hand noch|Fertig|Abbruch|abgelehnt|Hier geht',m.group(2)): tat.append(m.group(2)[:46])
        continue
    p=l[i+12:].split('|')
    if p[0]!=k: continue
    f=[tuple(map(float,x.split(','))) for x in p[2].split(';')]
    if last is None: last=f[0]
    q=[last]+f; dt=0.05/len(f)
    v=[math.hypot((b[0]-a2[0]+180)%360-180,b[1]-a2[1])/dt for a2,b in zip(q,q[1:])]
    d=(math.hypot((f[-1][0]-last[0]+180)%360-180,f[-1][1]-last[1]))
    print(f"{p[1]} {f[-1][0]%360:6.1f} {f[-1][1]:6.1f}  dreht {d:6.1f}  Tempo "+' '.join(f'{x:5.0f}' for x in v)+f"  {p[3]:5s} "+'; '.join(tat))
    tat=[]; last=f[-1]
