#!/usr/bin/env python3
# sprungich.py <läufe…> : Wo springe ich selbst von einem Tick zum nächsten weiter, als die Rechnung sagt (Zeile "Spur ich x y z ... |1 x y z")
import re,sys,math
S='@ABLAGE@'
for n in sys.argv[1:]:
    cur=None; last=None; hits={}; tot=0
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        m=re.search(r'START (\d+)\|',l)
        if m: cur=int(m[1]); last=None; continue
        m=re.search(r't(\d+) Spur ich (\S+) (\S+) (\S+) v .*?\|1 (\S+) (\S+) (\S+)',l)
        if m and cur is not None:
            t=int(m[1]); p=tuple(float(m[i]) for i in (2,3,4)); q=tuple(float(m[i]) for i in (5,6,7))
            if last and last[0]==t-1:
                tot+=1; d=math.dist(last[1],p)
                if d>0.5: hits.setdefault(cur,[]).append((t,round(d,2)))
            last=(t,q)
    print(n,tot,'Ticks,',sum(len(v) for v in hits.values()),'Sprünge in',len(hits),'Kämpfen:',' '.join(f'{k}:{v[0][0]}:{v[0][1]}' for k,v in sorted(hits.items())[:40]))
