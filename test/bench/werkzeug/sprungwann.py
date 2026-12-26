#!/usr/bin/env python3
# sprungwann.py <läufe…> : Wie viele Ticks nach meinem letzten Sprengen/Schlagen springt meine eigene Stelle anders als gerechnet
import re,sys,math,collections
S='@ABLAGE@'
for n in sys.argv[1:]:
    cur=None; last=None; ev=[]; f=collections.defaultdict(list)
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        m=re.search(r'START (\d+)\|',l)
        if m: cur=int(m[1]); last=None; ev=[]; continue
        m=re.search(r'T-Tap\] t(\d+) (Crystal gesprengt|Schlag in der Luft mit|Enderperle hinterher)',l)
        if m: ev.append((int(m[1]),m[2][0]+m[2][1])); continue
        m=re.search(r't(\d+) Spur ich (\S+) (\S+) (\S+) v .*?\|1 (\S+) (\S+) (\S+)',l)
        if m and cur is not None:
            t=int(m[1]); p=tuple(float(m[i]) for i in (2,3,4)); q=tuple(float(m[i]) for i in (5,6,7))
            if last and last[0]==t-1:
                d=math.dist(last[1],p); e=[x for x in ev if x[0]<t]
                k=(e[-1][1],min(9,t-e[-1][0])) if e else ('-',0)
                f[k].append(d)
            last=(t,q)
    print(n)
    for k in sorted(f):
        v=sorted(f[k]); print('  ',k[0],'vor',k[1],'Ticks:',len(v),'Werte, Mitte %.3f, 80%% %.3f, 95%% %.3f, über 0.5: %d'%(v[len(v)//2],v[len(v)*8//10],v[len(v)*95//100],sum(x>0.5 for x in v)))
