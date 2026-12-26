#!/usr/bin/env python3
# stichzeig.py <lauf> <id> [ab] [bis] : die Zeilen eines Speer-Kampfs, ab/bis = Ticks vor dem ersten Treffer
import sys,glob,os,re
S='@ABLAGE@'
n,k=sys.argv[1],sys.argv[2]; ab=int(sys.argv[3]) if len(sys.argv)>3 else 16; bis=int(sys.argv[4]) if len(sys.argv)>4 else 3
p=f'{S}/bench/{n}.log'
fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
for f in fs:
    b=[]
    for l in open(f,encoding='utf-8',errors='replace'):
        l=re.sub(r'^\[[0-9:]*\] \[[^]]*\]: (\[STDOUT\]: )?','',l.rstrip()).replace('[BENCH] ','')
        if l.startswith('STICH '):
            if l[6:].split('|')[0]==k:
                # Tick des ersten Treffers
                m=re.search(r'@(\d+):',l); t0=int(m.group(1)) if m else None
                out=[];t=None
                for x in b:
                    m=re.match(r'STICHSPUR t(\d+)',x)
                    if m: t=int(m.group(1))
                    out.append((t,x))
                # SLAM-Zeilen gehören zum folgenden Tick
                last=None
                for i in range(len(out)-1,-1,-1):
                    if out[i][1].startswith('STICHSPUR'): last=out[i][0]
                    else: out[i]=(last,out[i][1])
                e=t0 if t0 is not None else max((x[0] or 0) for x in out)
                for t,x in out:
                    if t is not None and e-ab<=t<=e+bis:
                        x=x.replace('Streitkolben','MK').replace('angelegt seit','seit').replace('minecraft:','')
                        print(('   ' if x.startswith('[SLAM]') else '')+x[:235])
                print(l)
            b=[]
        elif l.startswith('[SLAM]') or l.startswith('STICHSPUR') or l.startswith('STICHSERVER'): b.append(l)
