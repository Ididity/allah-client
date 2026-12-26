#!/usr/bin/env python3
# gelaende.py <läufe…> : Quote der Pops und des gewünschten Ablaufs, zusammen über alle Läufe, nach Gelände und Bewegung
import sys,re,collections,subprocess
S='@ABLAGE@'
E=[]
for n in sys.argv[1:]:
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        if 'ERGEBNIS ' in l:
            f=l.split('ERGEBNIS ')[1].split('|')
            if f[14]=='lief': E.append((f[12],f[11],f[7],int(f[17]),int(f[20])))
for name,k in(('Gelände',0),('Bewegung',1),('Schwierigkeit',2)):
    c=collections.defaultdict(lambda:[0,0])
    for e in E: c[e[k]][0]+=1; c[e[k]][1]+=e[3]>=3
    print(name,'; '.join(f'{a} {b[1]}/{b[0]}' for a,b in sorted(c.items(),key=lambda x:x[1][1]/x[1][0])))
