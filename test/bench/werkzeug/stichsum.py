#!/usr/bin/env python3
# stichsum.py <läufe…> : Speer und Streitkolben: Wie oft platzen zwei Totems, wenn zwei möglich sind, und wie oft kommt sonst der Streitkolben allein?
import sys,glob,os,re
from collections import Counter
S='@ABLAGE@'
def zeilen(n):
    p=f'{S}/bench/{n}.log'
    fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    for f in fs:
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('BENCH] STICH ')
            if i>=0: yield l[i+13:].strip().split('|')
mehr='-v' in sys.argv
for n in [a for a in sys.argv[1:] if a!='-v']:
    k=Counter(); art=Counter(); bad=[]
    for z in zeilen(n):
        want,pops,how=int(z[13]),int(z[14]),z[15]
        k[(want,min(pops,3))]+=1; art[(want,how)]+=1
        if pops<want or want<2 and how.startswith('S') and pops<2: bad.append(z)
    print(f'== {n}: {sum(k.values())} Kämpfe')
    for w in (2,1,0):
        g=sum(v for (a,b),v in k.items() if a==w)
        if g: print(f'   möglich {w}: {g:3d} | Pops '+' '.join(f'{b}:{v}' for (a,b),v in sorted(k.items()) if a==w)+' | '+' '.join(f'{b}:{v}' for (a,b),v in sorted(art.items()) if a==w))
    if mehr:
        for z in bad: print('   ',' | '.join(z)[:330])
