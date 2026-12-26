#!/usr/bin/env python3
# schwenk.py <lk-logs oder läufe…> : Wie weit dreht die Kamera zwischen dem ersten Schlag und dem ersten Obsidian, und wie oft kehrt sie dabei um
import re,sys,os,statistics as st
S='@ABLAGE@/'
for n in sys.argv[1:]:
    p=n if os.path.exists(n) else S+'bench/'+n+'.log'
    K=[];cur=None
    for l in open(p,errors='replace'):
        m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
        if not m: continue
        t=int(m[1]);s=m[2]
        if s.startswith('Start nach'): cur={'t0':t,'b':[],'zu':False}; K.append(cur); continue
        if cur is None or cur['zu']: continue
        k=re.search(r'Blick (-?[\d.]+) (-?[\d.]+) fehlt',s)
        if k: cur['b'].append((float(k[1]),float(k[2])))
        if s.startswith('Obsidian gesetzt') or s.startswith('Crystal gesetzt'): cur['zu']=True
    W=[];U=[];R=[]
    for k in K:
        b=k['b']
        if len(b)<1: continue
        d=[((y-x+180)%360-180,q-p) for (x,p),(y,q) in zip([(0.0,5.0)]+b[:-1],b)]
        w=sum(abs(a) for a,_ in d); net=abs(sum(a for a,_ in d))
        W.append(w); R.append(w-net)
        z=[a for a,_ in d if abs(a)>8]
        U.append(sum(1 for x,y in zip(z,z[1:]) if x*y<0))
    if not W: print(n,'nichts'); continue
    print(f"{os.path.basename(p)}: {len(W)} Kämpfe; Weg der Kamera nach links/rechts Mitte {st.median(W):.0f} Grad, davon umsonst {st.mean(R):.0f} Grad; hin und her in {sum(u>0 for u in U)} Kämpfen")
