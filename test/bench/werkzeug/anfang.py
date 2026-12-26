#!/usr/bin/env python3
# anfang.py <läufe…> : wie lange hält der Client den Gegner direkt nach dem Start-Schlag für geschützt? 10 oder 11 ist richtig
import re,sys,glob,os
S='@ABLAGE@'
for n in sys.argv[1:]:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    d={}; cur=None
    for f in fs:
        st=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: cur=int(l.split('START ')[1].split('|')[0]); st=None
            m=re.search(r'\] t(\d+) (Start nach deinem Schlag|Ziel \d Leben [\d.]+ Schutz (\d+)/)',l)
            if m and cur is not None:
                if m.group(2).startswith('Start'): st=int(m.group(1))
                elif st is not None and int(m.group(1))-st<=1 and cur not in d: d[cur]=int(m.group(3))+int(m.group(1))-st
    c={}
    for v in d.values(): c[v]=c.get(v,0)+1
    print(n,'Schutz nach dem Schlag laut Client:',dict(sorted(c.items())),'| zu lang bei',sorted(k for k,v in d.items() if v>12)[:40])
