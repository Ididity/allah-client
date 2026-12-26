#!/usr/bin/env python3
# versatz.py <läufe…> [-v] : Nach wie vielen Ticks steht er auf meinem Bildschirm da, wo der Plan ihn "jetzt beim Server" rechnet
import re,sys,glob,os,math,collections
S='@ABLAGE@'
V='-v' in sys.argv
def los(i,kopf,bild,foe,erg,det):
    if len(bild)<12: return
    f={}
    for j in range(0,6):
        s=n=0
        for t,p in foe.items():
            a=bild.get(t+j); b=bild.get(t+j-1)
            if a and b and math.dist(a,b)>0.15:
                s+=min(math.dist(a,p),1.0); n+=1
        if n>=8: f[j]=s/n
    if f:
        j=min(f,key=f.get); erg[(kopf,j)]+=1; det.append((i,kopf,j,round(f[j],3)))
for n in [a for a in sys.argv[1:] if a!='-v']:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    erg=collections.Counter(); det=[]
    for f in fs:
        i=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l:
                i=l.split('START ')[1].split('|')[0]; bild={}; foe={}; continue
            if 'ERGEBNIS ' in l and i:
                g=l.split('ERGEBNIS ')[1].split('|'); los(i,(g[2]+' '+g[1] if 'KIND' in os.environ else g[2]),bild,foe,erg,det); i=None; continue
            if i is None: continue
            m=re.search(r't(\d+) Spur ich .*? er (\S+) (\S+) (\S+) \|0 (\S+) (\S+) (\S+) ',l)
            if m:
                g=[float(x) for x in m.groups()]; t=int(g[0]); bild[t]=g[1:4]; foe[t]=g[4:7]
    print(n)
    for k in sorted(set(a for a,_ in erg)): print('  Ping',k,{j:erg[(k,j)] for j in range(6) if erg[(k,j)]})
    if V:
        for d in det: print('   ',d)
