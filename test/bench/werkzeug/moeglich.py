#!/usr/bin/env python3
# moeglich.py <läufe…> [-v] : Wäre nach dem ersten Totem ein Schlag gegangen, sobald er wieder zählt, und kam er
import re,sys,glob,os,math
S='@ABLAGE@'
V='-v' in sys.argv
def weit(ich,er):
    x,y,z=ich[0],ich[1]+1.62,ich[2]
    dx=max(0,abs(x-er[0])-0.3); dz=max(0,abs(z-er[2])-0.3)
    dy=max(0,er[1]-y,y-er[1]-1.8)
    return math.sqrt(dx*dx+dy*dy+dz*dz)
for n in [a for a in sys.argv[1:] if a!='-v']:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    N=ging=kam=beides=0; nie=[]
    for f in fs:
        i=None; pops=0; schutz=99; mog=0; sch=False; near=9
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l:
                i=l.split('START ')[1].split('|')[0]; pops=0; mog=0; sch=False; schutz=99; near=9; continue
            if 'ERGEBNIS ' in l:
                if pops:
                    N+=1; ging+=mog>0; kam+=sch; beides+=sch and mog>0
                    if mog and not sch: nie.append((i,mog,round(near,2)))
                i=None; continue
            if i is None: continue
            if ' geplatzt' in l and 'Totem ' in l: pops+=1; continue
            if pops!=1: continue
            if 'Schlag in der Luft mit' in l: sch=True; continue
            m=re.search(r'Ziel 2 Leben [\d.]+ Schutz (-?\d+)/',l)
            if m: schutz=int(m.group(1)); continue
            m=re.search(r'Spur ich (\S+) (\S+) (\S+) .*? er (\S+) (\S+) (\S+) ',l)
            if m and schutz<=1 and not sch:
                g=[float(x) for x in m.groups()]; d=weit(g[:3],g[3:]); near=min(near,d)
                if d<=2.95: mog+=1
    print(f'{n:9} {N} Kämpfe mit Pop: Schlag kam in {kam}, wäre gegangen in {ging}, davon gemacht {beides}, ausgelassen {ging-beides}')
    if V: print('   ',nie[:60])
