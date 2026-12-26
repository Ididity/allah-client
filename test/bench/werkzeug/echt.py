#!/usr/bin/env python3
# echt.py <lk-log…> [-v] : Triples in echter Zeit: was wann nach dem ersten Schlag und nach dem Schlag in der Luft kam
import re,sys
V='-v' in sys.argv
for p in [a for a in sys.argv[1:] if a!='-v']:
    ev=[];alle=[]
    for z in open(p,errors='replace'):
        m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',z)
        if m:
            t=int(m[1]);s=m[2]
            k=None
            if s.startswith('Schlag in der Luft'): k='L'
            elif s.startswith('Obsidian gesetzt'): k='O'
            elif re.match(r'Crystal gesetzt',s): k='C'
            elif s.startswith('Crystal gesprengt'): k='B'
            elif re.search(r'^(Erster Schlag|Schlag|Los|Start)',s) and not ev: k='H'
            if k: ev.append((k,t))
            continue
        m=re.search(r'\[PROBE\] Triple (\d+)[^:]*: .*?(\d+) Pops nach \[([^\]]*)\] Ticks, (\d+) Obsidian, (\d+) Crystals, (\d+) FPS',z)
        if m:
            alle.append((int(m[1]),[int(x) for x in m[3].split(',') if x.strip()],int(m[4]),int(m[5]),int(m[6]),ev));ev=[]
    n=len(alle)
    if not n: print(p,'nichts');continue
    drei=sum(len(a[1])>=3 for a in alle);zwei=sum(a[2]<=2 and len(a[1])>=3 for a in alle)
    lb=[];lb3=[];l3=[]
    for nr,pops,o,c,f,e in alle:
        L=[t for k,t in e if k=='L']
        B=[t for k,t in e if k=='B']
        if L:
            nach=[t-L[0] for t in B if t>L[0]]
            if nach: lb.append(nach[0])
            if len(nach)>1: lb3.append(nach[1])
        if len(pops)>=3: l3.append(pops[2])
        if V: print('  ',nr,'Pops',pops,'Obsidian',o,'Crystals',c,f,'FPS |',' '.join(f'{k}{t-(L[0] if L else e[0][1] if e else 0):+d}' for k,t in e))
    med=lambda x: sorted(x)[len(x)//2] if x else '-'
    mit=lambda x: round(sum(x)/len(x),1) if x else '-'
    print(f'{p.split("/")[-1]}: {n} Kämpfe, 3 Pops {drei}, höchstens 2 Obsidian {zwei}, mit Schlag in der Luft {sum(any(k=="L" for k,_ in a[5]) for a in alle)}; Schlag bis Crystal 2 gesprengt {mit(lb)} {sorted(lb)}, bis Crystal 3 {mit(lb3)} {sorted(lb3)}, Pop 3 nach {mit(l3)} Ticks')
