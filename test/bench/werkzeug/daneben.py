#!/usr/bin/env python3
# daneben.py <lauf> [cm] [ticks voraus] : In welchem Tick nach dem Start liegt die Voraussage um mehr als cm daneben, und was war da?
import re,sys,math
from collections import Counter
S='@ABLAGE@/bench/'
n=sys.argv[1]; lim=float(sys.argv[2]) if len(sys.argv)>2 else 6; H=int(sys.argv[3]) if len(sys.argv)>3 else 1
C=Counter();T=Counter();bsp=[]
pos={};pre={};zus={};ev={};st=None
def zu(name):
    if st is None: return
    for t in sorted(pre):
        if t+H in pos and H in pre[t] and not any('gesprengt' in e or 'Schlag in' in e or 'Perle' in e or 'Start' in e for u in range(t-2,t+H) for e in ev.get(u,[])):
            a=pre[t][H];b=pos[t+H];e=100*math.hypot(a[0]-b[0],a[1]-b[1]); T[t-st]+=1
            if e>lim: C[t-st]+=1; bsp.append((e,name,t-st,zus.get(t),' -> '.join(re.sub(r'-0.078 ','',str(zus.get(u))) for u in range(t+1,t+H+1)),[y for u in range(t,t+H) for y in ev.get(u,[]) if not y.startswith(('Ziel','Server','Alter'))][:4]))
for l in open(S+n+'.log',errors='replace'):
    m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
    if m:
        t=int(m.group(1));x=m.group(2)
        if x.startswith('Spur ich '):
            p=x[9:].split(' v ')[0].split(); pos[t]=(float(p[0]),float(p[2])); pre[t]={}
            zus[t]=re.search(r' v (.*?) s ',x).group(1)
            for z in re.finditer(r'\|(\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',x.split(' er ')[0]): pre[t][int(z.group(1))]=(float(z.group(2)),float(z.group(4)))
        elif not x.startswith(('Bild','Rechenzeit','Schlagwert')):
            if 'Start nach' in x: st=t
            ev.setdefault(t,[]).append(re.sub(r'<[^>]*>','',x)[:110])
    i=l.find('ERGEBNIS ')
    if i>=0:
        zu(l[i+9:].split('|')[0]); pos={};pre={};zus={};ev={};st=None
print('Tick nach dem Start: daneben/alle ',' '.join('%d:%d/%d'%(k,C[k],T[k]) for k in sorted(T) if C[k]))
import random; random.seed(3)
for b in random.sample(bsp,min(14,len(bsp))): print('%.0f cm Kampf %s t%d | %s -> %s | %s'%b)
