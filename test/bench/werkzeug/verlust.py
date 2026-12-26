#!/usr/bin/env python3
# verlust.py <läufe…> [-v] : wie viele Ticks gehen gegenüber dem schnellsten möglichen Triple verloren
# Pop 1 bis Tick 9: schneller als 22 geht es fast nie. Pop 1 ab Tick 10 (er hält mehr aus): Pop 1 + 22
import re,sys,glob,os
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def lies(n):
    d={}
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ZEITEN ')
            if i<0: continue
            a,z=l[i+7:].strip().split('|'); z=z.split()
            p=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
            d[int(a)]=(p,z)
    return d
def q(x,a): x=sorted(x); return x[min(len(x)-1,int(a*len(x)))] if x else 0
V='-v' in sys.argv; ns=[x for x in sys.argv[1:] if x!='-v']
D={n:lies(n) for n in ns}
gem={i for i in set.intersection(*[set(d) for d in D.values()]) if i>=int(os.environ.get("VON","0"))}
for n in ns:
    v=[]; frueh=0; N=0; hit=0; fk=0
    for i in sorted(gem):
        p,z=D[n][i]; N+=1
        k=next((j for j,x in enumerate(z) if x[-1] in 'PT'),None)
        if k is not None and any(x[0]=='S' for x in z[k+1:]): hit+=1
        if len(p)<3: continue
        b=22 if p[0]<=9 else p[0]+22
        frueh+=p[0]<=9; v.append((max(0,p[2]-b),i,' '.join(z)))
    x=[a for a,_,_ in v]
    print(f'{n:9} {len(v)}/{N} Triple, Pop 1 bis Tick 9: {frueh:3}, Schlag nach Pop 1: {hit:3}, verloren im Schnitt {sum(x)/max(1,len(x)):.1f}, Mitte {q(x,.5)}, bis 3 Ticks: {100*sum(a<=3 for a in x)/max(1,len(x)):.0f} %, über 10: {100*sum(a>10 for a in x)/max(1,len(x)):.0f} %')
    if V and n==ns[-1]:
        for a,i,z in sorted(v,reverse=True)[:45]: print('   ',a,i,z)
