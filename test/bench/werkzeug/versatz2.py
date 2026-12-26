#!/usr/bin/env python3
# versatz2.py <läufe…> : Wie versatz.py, aber je Tick und nur, wenn eine Stelle ganz genau passt
import re,sys,glob,os,math,collections
S='@ABLAGE@'
def kampf(i,g,bild,foe,ges,proK):
    c=collections.Counter()
    for t,p in foe.items():
        d=[]
        for j in range(0,7):
            a=bild.get(t+j)
            if a: d.append((math.dist(a,p),j))
        if len(d)<6: continue
        d.sort()
        if d[0][0]<0.03 and d[1][0]>0.1: c[d[0][1]]+=1
    if sum(c.values())>=5:
        j,n=c.most_common(1)[0]
        proK[(g[1],g[2],'ich '+g[3])][(j, 'rein' if n>=0.85*sum(c.values()) else 'gemischt')]+=1
        ges.append((i,g[1],g[2],'ich '+g[3],dict(c)))
for n in [a for a in sys.argv[1:] if a!='-v']:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    ges=[]; proK=collections.defaultdict(collections.Counter)
    for f in fs:
        i=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l:
                i=l.split('START ')[1].split('|')[0]; bild={}; foe={}; continue
            if 'ERGEBNIS ' in l and i:
                g=l.split('ERGEBNIS ')[1].split('|'); kampf(i,g,bild,foe,ges,proK); i=None; continue
            if i is None: continue
            m=re.search(r't(\d+) Spur ich .*? er (\S+) (\S+) (\S+) \|0 (\S+) (\S+) (\S+) ',l)
            if m:
                g=[float(x) for x in m.groups()]; t=int(g[0]); bild[t]=g[1:4]; foe[t]=g[4:7]
    print(n,len(ges),'Kämpfe')
    for k in sorted(proK): print('  ',k,dict(sorted(proK[k].items())))
    if '-v' in sys.argv:
        for x in ges[:70]: print('    ',x)
