#!/usr/bin/env python3
# stoss3.py <lauf> [anzahl] : Die größten Fehler bei meiner eigenen Bahn nach dem Schub, mit Umfeld
import re,sys,glob,os,math
sys.path.insert(0,'@ABLAGE@/tools')
pass
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
sp=re.compile(r'\[Auto T-Tap\] t(\d+) Spur ich (\S+) (\S+) (\S+) v (\S+) (\S+) (\S+) (\S*) ?w (\S+) a (\S+) .*?\|1 (\S+) (\S+) (\S+) \|2 (\S+) (\S+) (\S+) \|3 (\S+) (\S+) (\S+)')
n=sys.argv[1]; most=int(sys.argv[2]) if len(sys.argv)>2 else 20
R=[]
for f in dateien(n):
    T={};C=[];cur=None;P={}
    def fertig():
        for k,t in enumerate(C):
            if t+1 not in T or t+2 not in T: continue
            a=T[t+1]; b=T[t+2]; d=(b[0][0]-a[4][0][0],b[0][2]-a[4][0][2]); e=math.hypot(*d)
            R.append((e,cur,t,k+1,a[3],a[1],[round(b[0][i]-a[0][i],2) for i in (0,2)],[round(a[4][0][i]-a[0][i],2) for i in (0,2)],[round(x,2) for x in d],'Blick',a[2],b[2],'geplant',a[5],b[5]))
    for l in open(f,encoding='utf-8',errors='replace'):
        if 'BENCH] START ' in l: fertig(); T={};C=[]; cur=int(l.split('START ')[1].split('|')[0]); continue
        m=sp.search(l)
        if m:
            g=list(m.groups()); v=list(map(float,g[10:]))
            T[int(g[0])]=(tuple(map(float,g[1:4])),[float(x) for x in g[4:7]],float(g[8]),g[7],[v[0:3],v[3:6],v[6:9]],float(g[9])); continue
        m=re.search(r'\[Auto T-Tap\] t(\d+) Crystal gesprengt',l)
        if m: C.append(int(m.group(1)))
    fertig()
R.sort(reverse=True)
import collections
def halt(i): return halten.H[halten.java(i*0+0,1)] if False else ''
print(n,len(R),'Schübe; über 0.05:',sum(r[0]>.05 for r in R),'über 0.1:',sum(r[0]>.1 for r in R))
for r in R[:most]: print('  %.2f'%r[0],*r[1:])
