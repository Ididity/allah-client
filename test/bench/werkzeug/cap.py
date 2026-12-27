#!/usr/bin/env python3
# cap.py <läufe…> [-v] : Wie viele Crystals braucht ein Kampf wirklich, und wie oft gibt es drei Pops mit höchstens drei Crystals
import re,sys,glob,os
S='/tmp/claude-0/s/299574093942/scratchpad'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
V='-v' in sys.argv
for n in sys.argv[1:]:
    if n=='-v': continue
    E={};Z={}
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                p=l[i+9:].strip().split('|')
                if len(p)>21 and p[14]=='lief': E[p[0]]=p
            i=l.find('ZEITEN ')
            if i>=0:
                q=l[i+7:].strip().split('|'); Z[q[0]]=q[1]
    N=len(E)
    if not N: print(n,'nichts'); continue
    P=[(int(p[17]),int(p[19]),int(p[20]),p) for p in E.values()]
    c={}
    for a,b,o,_ in P: c[min(b,6)]=c.get(min(b,6),0)+1
    d=sum(a>=3 for a,b,o,_ in P); dd=sum(a>=3 and b<=3 for a,b,o,_ in P)
    leer=sum(b-a for a,b,o,_ in P)
    print(f"{n:8} {N} Kämpfe, 3 Pops {d} = {100*d/N:.0f} %, davon mit höchstens 3 Crystals {dd} = {100*dd/N:.0f} %; Pops je Kampf {sum(a for a,*_ in P)/N:.2f}; Crystals ohne Pop {leer} = {leer/N:.2f} je Kampf; Crystals: "+', '.join(f'{k if k<6 else "6+"}: {c[k]}' for k in sorted(c)))
    if V:
        for a,b,o,p in P:
            if a<3 or b>3: print('   ',p[0],p[1],p[7],p[11],p[12],'Pops',a,'Crystals',b,'Obsidian',o,Z.get(p[0],''),'|',p[23][:230] if len(p)>23 else '')
