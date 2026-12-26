#!/usr/bin/env python3
# such.py <läufe…> : Wie viele Möglichkeiten die Suche pro Tick schafft (im Spiel selbst und nebenher)
import re,sys,glob,os,statistics as st
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
for n in sys.argv[1:]:
    A=[];B=[];M=[];C=[]
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            m=re.search(r'Ziel \d.* ([\d.]+) ms Wert \S+ (\d+) geprüft',l)
            if m: A.append((int(m[2]),float(m[1]))); continue
            m=re.search(r'Nebenher (\d+) geprüft, (\d+) nicht, in ([\d.]+) ms',l)
            if m: B.append((int(m[1]),int(m[2]),float(m[3])))
    if not A or not B: print(n,'nichts'); continue
    q=lambda x:'/'.join(f'{sorted(x)[int(len(x)*p)]:.0f}' for p in (.1,.5,.9))
    print(f'{n}: im Spiel {q([a for a,_ in A])} in {q([b for _,b in A])} ms; nebenher {q([a for a,_,_ in B])} geprüft, {q([b for _,b,_ in B])} nicht, in {q([c for _,_,c in B])} ms; je 10 ms nebenher {10*sum(a+b for a,b,_ in B)/sum(c for _,_,c in B):.0f}')
