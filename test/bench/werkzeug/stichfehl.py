#!/usr/bin/env python3
# stichfehl.py <läufe…> : je Kampf mit zwei möglichen Pops: wie viele waren es in jedem Lauf
import sys
sys.argv_=sys.argv[:]; 
import importlib.util,os,glob
S='@ABLAGE@'
def zeilen(n):
    p=f'{S}/bench/{n}.log'
    fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    for f in fs:
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('BENCH] STICH ')
            if i>=0: yield l[i+13:].strip().split('|')
D={}
runs=sys.argv[1:]
for n in runs:
    for z in zeilen(n):
        if int(z[13])==2: D.setdefault(int(z[0]),{})[n]=(int(z[14]),z)
for i in sorted(D):
    v=D[i]; p=[v[n][0] if n in v else '-' for n in runs]
    if any(x!=2 and x!='-' for x in p):
        z=next(iter(v.values()))[1]
        print(i,p,'|'.join(z[1:5]),z[5],z[7],z[8],z[9],z[10],z[11],z[12])
