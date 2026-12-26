#!/usr/bin/env python3
# bildlag.py <log…> : Stimmt die Vorhersage, wo er auf dem Bildschirm steht? Vergleicht sie mit dem, was wirklich zu sehen war, auch um einen Tick verschoben
import re,sys,math
for f in sys.argv[1:]:
    P={};V={};runde=0;last=None
    for l in open(f,errors='replace'):
        m=re.search(r'Auto T-Tap\] t(\d+) Bild (.*)',l)
        if not m: continue
        t=int(m[1])
        if last is not None and (t<last or t>last+40): runde+=1
        last=t
        v=[tuple(map(float,x.split()[:3])) for x in m[2].split('|')]
        P[runde,t]=v[0]; V[runde,t]=v
    n=len(next(iter(V.values())))
    print(f.split('/')[-1],len(V),'Ticks,',n-1,'voraus')
    for k in range(1,n):
        e={-1:[],0:[],1:[]}
        for (r,t),v in V.items():
            w=P.get((r,t+k)); 
            if w is None or math.dist(w,v[0])<0.05: continue
            for d in e:
                if 0<=k-d<n: e[d].append(math.dist(v[k-d],w))
        print(f'  +{k}:',' | '.join(f'{ {-1:"einen früher",0:"wie gerechnet",1:"einen später"}[d]} {sum(x)/len(x):.3f} (genau {sum(1 for y in x if y<0.03)}/{len(x)})' for d,x in e.items() if x))
