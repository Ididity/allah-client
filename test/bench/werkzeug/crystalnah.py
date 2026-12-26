#!/usr/bin/env python3
# crystalnah.py <läufe…> : Wie nah bin ich am Crystal, wenn er hochgeht, und wie oft stehe oder springe ich dabei über seinem Obsidian?
import re,sys,math,os
S='@ABLAGE@/'
for n in sys.argv[1:]:
    d=[];h=0;nah=0
    p=n if os.path.exists(n) else S+'bench/'+n+'.log'
    for l in open(p,errors='replace'):
        m=re.search(r'Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+), Gegner \S+ \S+ [^ ,]+, ich (\S+) (\S+) ([^:]+):',l)
        if m:
            x,y,z,a,b,c=map(float,m.groups()); r=math.hypot(a-x-.5,c-z-.5); d.append(r); h+=b-y>0.3 and r<2.5; nah+=r<1.5
    d.sort(); print(f'{n}: {len(d)} Crystals, Abstand kleinster {d[0]:.2f}, 5 % unter {d[len(d)//20]:.2f}, Mitte {d[len(d)//2]:.2f}; näher als 1.5: {nah}; ich nah dran und höher als der Obsidian: {h}')
