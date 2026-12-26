#!/usr/bin/env python3
# nachhit.py <läufe…> : Was passiert ab dem Schlag in der Luft, in Ticks? Im Client: Obsidian, Crystal, Sprengen; beim Server: Pop 2 und Pop 3
import re,sys,glob,os
from collections import Counter
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def kurz(c):
    n=sum(c.values())
    if not n: return '-'
    s=sorted(c.elements()); mitte=s[len(s)//2]
    return f'Schnitt {sum(s)/n:4.1f} Mitte {mitte:2d} | '+' '.join(f'{k}:{v}' for k,v in sorted(c.items()))
for n in sys.argv[1:]:
    N=pop3=genau=0; K={k:Counter() for k in ('Schlag','Obsidian','Crystal 2','Sprengen 2','Pop 2','Crystal 3','Sprengen 3','Pop 3','Ende','Obi vorher','Crystal vorher')}
    for f in dateien(n):
        ev=[]; start=None; zeit={}; erg=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: ev=[]; start=None; z=None; continue
            if 'Auto T-Tap] t' in l:
                m=re.search(r'Auto T-Tap\] t(\d+) (Start nach|Schlag in der Luft|Obsidian gesetzt|Crystal gesetzt|Crystal gesprengt|Totem \d geplatzt|Schlag im Sprint|Schlag am Boden)',l)
                if m: ev.append((int(m[1]),m[2]))
                continue
            if 'ERGEBNIS ' in l: erg=l.split('ERGEBNIS ')[1].strip().split('|')
            i=l.find('ZEITEN ')
            if i<0: continue
            z=l[i+7:].strip().split('|')[1].split(); N+=1
            se=[(x[0],x[-1] in 'PT',int(re.sub(r'\D','',x))) for x in z]
            pops=[t for a,p,t in se if p]
            if len(pops)>=3: pop3+=1; K['Ende'][pops[2]]+=1
            c=[t for t,a in ev if a=='Schlag in der Luft']
            if not c or len(pops)<3: ev=[]; continue
            s=[t for a,p,t in se if a=='S' and pops[0]<t<=pops[1]]
            if s: K['Pop 2'][pops[1]-s[0]]+=1; K['Pop 3'][pops[2]-s[0]]+=1; K['Schlag'][s[0]]+=1
            h=c[0]; vor=[e for e in ev if e[0]<h]; nach=[e for e in ev if e[0]>=h]
            bum=[t for t,a in vor if a=='Crystal gesprengt']; ab=bum[-1] if bum else -1
            ov=[t for t,a in vor if a=='Obsidian gesetzt' and t>ab]; cv=[t for t,a in vor if a=='Crystal gesetzt' and t>ab]
            o=[t for t,a in nach if a=='Obsidian gesetzt']; cr=[t for t,a in nach if a=='Crystal gesetzt']; sp=[t for t,a in nach if a=='Crystal gesprengt']
            if ov: K['Obi vorher'][ov[0]-h]+=1
            if cv: K['Crystal vorher'][cv[0]-h]+=1
            if o and (not sp or o[0]<sp[0]): K['Obsidian'][o[0]-h]+=1
            if cr and (not sp or cr[0]<sp[0]): K['Crystal 2'][cr[0]-h]+=1
            if sp: K['Sprengen 2'][sp[0]-h]+=1
            c3=[t for t in cr if sp and t>=sp[0]]
            if c3: K['Crystal 3'][c3[0]-h]+=1
            if len(sp)>1: K['Sprengen 3'][sp[1]-h]+=1
            ev=[]
    print(f'== {n}: {N} Kämpfe, {pop3} mit 3 Pops')
    for k,c in K.items():
        if c: print(f'   {k:15s} {kurz(c)}')
