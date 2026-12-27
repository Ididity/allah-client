#!/usr/bin/env python3
# uhr.py <lk-name> <kampf> [von] [bis] : je Tick: Ping, Schub, Alter, gemessene Zeiten, gesehene Höhe, gerechnete Höhen und was wirklich beim Server war
import re,sys
S='/tmp/claude-0/s/299574093942/scratchpad/'; name,k=sys.argv[1],int(sys.argv[2]); a=int(sys.argv[3]) if len(sys.argv)>3 else -1; b=int(sys.argv[4]) if len(sys.argv)>4 else 12
L=[l.rstrip() for l in open(S+'lk-'+name+'.log',errors='replace')]
e=[i for i,l in enumerate(L) if re.search(r'PROBE\] Triple %d:'%k,l)][0]; p=[i for i,l in enumerate(L) if re.search(r'PROBE\] Triple %d:'%(k-1),l)]
L=L[(p[0]+1 if p else 0):e+1]; T=next(int(m[1]) for m in (re.search(r't(\d+) Start nach deinem Schlag',l) for l in L) if m)
srv={}
for l in L:
    m=re.search(r'\[SRV\] T(\d+) c(\d+) er ([\d.-]+) ([\d.-]+) ([\d.-]+)',l)
    if m: srv.setdefault(int(m[2]),[]).append((int(m[1]),float(m[4])))
for l in L:
    m=re.search(r't(\d+) Spur ich .*? er ([\d.-]+) ([\d.-]+) ([\d.-]+) (.*)',l)
    if not m or not a<=int(m[1])-T<=b: continue
    t=int(m[1]); q=re.findall(r'\|(\d+) [\d.-]+ ([\d.-]+) [\d.-]+',m[5]); u=re.search(r'ping (\d+) schub (-?\d+) alt (-?\d+) antworten (\d+) (.*?)(?=\s*(<|$))',l)
    print('+%d'%(t-T),'ping %s schub %s alt %s n %s %s'%(u[1],u[2],u[3],u[4],u[5][:24]) if u else '','| er %.2f |'%float(m[3]),' '.join('%s:%.2f'%(i,float(y)) for i,y in q[:int(sys.argv[5]) if len(sys.argv)>5 else 6]),'| Server',srv.get(t+1,''))
