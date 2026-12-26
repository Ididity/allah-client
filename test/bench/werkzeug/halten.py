#!/usr/bin/env python3
# halten.py <läufe…> : Wie oft klappt das Triple genau, je nachdem wie lange der Spieler W und Sprint nach dem Schlag noch hält (nur bench.nutzer)
import re,sys,glob,os,collections
S='@ABLAGE@'
def java(seed,n):
    M=(1<<48)-1; s=((seed&((1<<64)-1))^0x5DEECE66D)&M
    while True:
        s=(s*0x5DEECE66D+0xB)&M; r=s>>17
        if n&(n-1)==0: return (n*r)>>31
        v=r%n
        if r-v+(n-1)<(1<<31): return v
H=[0,4,8,15,200]
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def lade(n):
    E={};Z={}
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                p=l[i+9:].strip().split('|')
                if len(p)>21 and p[14]=='lief': E[int(p[0])]=p
            i=l.find('ZEITEN ')
            if i>=0:
                a,z=l[i+7:].strip().split('|'); Z[int(a)]=z.split()
    return E,Z
def gut(p,z):
    s=[int(re.sub(r'\D','',x)) for x in z if x[0]=='S']; pops=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
    luft=[a for a in s if pops and a>pops[0] and (len(pops)<3 or a<pops[2])]
    return bool(luft) and len(pops)>=3 and int(p[20])<=2 and int(p[19])==3
for n in sys.argv[1:]:
    E,Z=lade(n); g=collections.defaultdict(lambda:[0,0])
    for i,p in E.items():
        h=H[java(i*4337+9,5)]; g[h][0]+=gut(p,Z.get(i,[])); g[h][1]+=1
    print(f'{n}: '+', '.join(f'{h} Ticks: {a}/{b} = {100*a/b:.0f} %' for h,(a,b) in sorted(g.items())))
