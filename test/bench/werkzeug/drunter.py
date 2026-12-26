#!/usr/bin/env python3
# drunter.py <läufe…> : Wie oft lag der Obsidian unter dem Gegner, als der Crystal darauf hochging oder als er gesetzt wurde?
import re,sys,glob,os
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [n] if os.path.exists(n) else [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def ueber(b,g,r=0.8): return abs(g[0]-b[0]-.5)<r and abs(g[2]-b[2]-.5)<r and g[1]>b[1]
for n in sys.argv[1:]:
    knall=[0,0]; setz=[0,0]; sprung=0; ticks=0
    for f in dateien(n):
        er=None
        for l in open(f,encoding='utf-8',errors='replace'):
            m=re.search(r'\] t\d+ Bild (\S+) (\S+) (\S+)',l)
            if m: er=tuple(map(float,m.groups()))
            m=re.search(r'Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+), Gegner (\S+) (\S+) ([^ ,]+)',l)
            if m: knall[1]+=1; knall[0]+=ueber(tuple(map(int,m.groups()[:3])),tuple(map(float,m.groups()[3:])))
            m=re.search(r'Obsidian gesetzt bei (-?\d+), (-?\d+), (-?\d+)',l)
            if m and er: setz[1]+=1; setz[0]+=ueber(tuple(map(int,m.groups())),er)
    print(f'{n}: Knall unter ihm {knall[0]} von {knall[1]}, Obsidian unter ihm gesetzt {setz[0]} von {setz[1]}')
