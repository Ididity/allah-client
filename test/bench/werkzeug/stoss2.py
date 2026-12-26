#!/usr/bin/env python3
# stoss2.py <läufe…> : Fehler der Vorhersage für meine eigene Bahn genau in dem Tick, in dem mich der Schub trifft
import re,sys,glob,os,math
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
sp=re.compile(r'\[Auto T-Tap\] t(\d+) Spur ich (\S+) (\S+) (\S+) v (\S+) (\S+) (\S+) (\S*).*?\|1 (\S+) (\S+) (\S+) \|2 (\S+) (\S+) (\S+) \|3 (\S+) (\S+) (\S+) \|5 (\S+) (\S+) (\S+)')
for n in sys.argv[1:]:
    E={1:[],2:[],3:[],5:[]}; H={1:[],3:[]}
    for f in dateien(n):
        T={};C=[]
        def fertig():
            for k,t in enumerate(C):
                if t+1 not in T: continue
                for d in E:
                    if t+1+d not in T or (k+1<len(C) and C[k+1]<t+1+d): continue
                    q=T[t+1][1][d]; p=T[t+1+d][0]
                    E[d].append(math.hypot(q[0]-p[0],q[2]-p[2]))
                    if d in H: H[d].append(p[1]-q[1])
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: fertig(); T={};C=[]; continue
            m=sp.search(l)
            if m:
                g=list(m.groups()); v=list(map(float,g[8:]))
                T[int(g[0])]=(tuple(map(float,g[1:4])),{1:v[0:3],2:v[3:6],3:v[6:9],5:v[9:12]}); continue
            m=re.search(r'\[Auto T-Tap\] t(\d+) Crystal gesprengt',l)
            if m: C.append(int(m.group(1)))
        fertig()
    f=lambda s:'-' if not s else f'{sorted(s)[len(s)//2]:.2f}/{sorted(s)[int(.9*len(s))]:.2f}/{max(s):.2f}'
    print(n,len(E[1]),'Schübe, seitlich daneben (Mitte/90 %/max): '+'; '.join(f'+{d}: {f(E[d])}' for d in E),'| zu hoch gerechnet/zu tief +1:',f'{min(H[1],default=0):.2f}..{max(H[1],default=0):.2f}')
