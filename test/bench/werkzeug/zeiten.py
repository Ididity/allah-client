#!/usr/bin/env python3
# zeiten.py <läufe…> [-v] : in welchem Server-Tick ab dem ersten Treffer kommen Pop 1, 2, 3 und der Schlag in der Luft
import re,sys,glob,os
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def m(x): return sum(x)/len(x) if x else 0
def q(x,a): x=sorted(x); return x[min(len(x)-1,int(a*len(x)))] if x else 0
V='-v' in sys.argv
for n in sys.argv[1:]:
    if n=='-v': continue
    P=[[],[],[]]; L=[]; form={}; neu=0; N=0
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ZEITEN ')
            if i<0: continue
            id_,z=l[i+7:].strip().split('|'); z=z.split(); N+=1
            pops=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
            if len(pops)<3: continue
            for k in range(3): P[k].append(pops[k])
            k=' '.join(re.sub(r'\d','',x) for x in z); form[k]=form.get(k,0)+1
            a=next(k for k,x in enumerate(z) if x[-1] in 'PT')
            L+= [int(re.sub(r'\D','',x)) for x in z[a+1:] if x[0]=='S'][:1]
            if V: print('  ',id_,' '.join(z))
    print(f'{n}: {len(P[0])} Triple von {N}; Pop 1/2/3 im Schnitt nach {m(P[0]):.1f}/{m(P[1]):.1f}/{m(P[2]):.1f} Ticks, Mitte {q(P[0],.5)}/{q(P[1],.5)}/{q(P[2],.5)}, 90% bis {q(P[2],.9)}; bis 21 Ticks {sum(x<=21 for x in P[2])}, bis 25 {sum(x<=25 for x in P[2])}')
    for k,v in sorted(form.items(),key=lambda x:-x[1])[:6]: print('    ',v,k)
