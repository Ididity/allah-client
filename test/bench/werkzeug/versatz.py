# Aus einer Aufzeichnung mit bench.trace: um wie viele Ticks liegt "erwartet" daneben?
import sys,re
rows=[];cur=None
for l in open(sys.argv[1]):
    m=re.search(r'\[BENCH\] START (\S+?)\|(\S+?)\|',l)
    if m: cur=(m[1],m[2]); g={};s={};rows.append((cur,g,s,l))
    m=re.search(r'\[BENCH\] ich t(-?\d+) erwartet (\S+) (\S+) (\S+)',l)
    if m and cur: g[int(m[1])]=tuple(map(float,m.groups()[1:]))
    m=re.search(r'\[BENCH\] server t(-?\d+) (\S+) (\S+) (\S+)',l)
    if m and cur: s[int(m[1])]=tuple(map(float,m.groups()[1:]))
for cur,g,s,l in rows:
    if not g: continue
    out=[]
    for d in (-2,-1,0,1,2):
        e=[((g[t][0]-s[t+d][0])**2+(g[t][2]-s[t+d][2])**2)**.5 for t in g if t+d in s and t-1 in s and abs(s[t][0]-s[t-1][0])+abs(s[t][2]-s[t-1][2])>.05]
        e.sort()
        out.append('%+d: %.3f'%(d,e[len(e)//2]) if e else '%+d: -'%d)
    print(cur,'n',len(g),' '.join(out),l[l.index('START')+6:].strip()[:110])
