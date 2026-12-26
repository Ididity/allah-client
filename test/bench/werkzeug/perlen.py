#!/usr/bin/env python3
# perlen.py <läufe…> : wie oft braucht es eine Perle oder einen neuen Anlauf
import re,sys,glob,os
S='@ABLAGE@'
for n in sys.argv[1:]:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    N=per=neu=hin=0
    for f in fs:
        a=b=c=False
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: a=b=c=False
            elif 'Enderperle hinterher' in l: a=True
            elif 'Mit der Perle zu ihm' in l: b=True
            elif 'schlage neu' in l: c=True
            elif 'ERGEBNIS ' in l: N+=1; per+=a; hin+=b; neu+=c
    print(f'{n:9} {N} Kämpfe: Perle hinterher {100*per/max(1,N):.0f} %, neuer Anlauf {100*neu/max(1,N):.0f} %, davon mit Perle {100*hin/max(1,N):.0f} %')
