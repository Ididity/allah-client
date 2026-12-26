#!/usr/bin/env python3
# schlagplan.py <läufe…> : War der Schlag in der Luft geplant, als der erste Crystal gesprengt wurde, und kam er dann?
import re,sys,math
S='@ABLAGE@'
for n in sys.argv[1:]:
    fall={}
    cur=None; plan=None; first=False; pops=0; rows=[]; popped=False; hit=False; lost=None; margin=None
    for l in open(f'{S}/bench/{n}.log',encoding='utf-8',errors='replace'):
        m=re.search(r'START (\d+)\|',l)
        if m: cur=int(m[1]); plan=None; first=False; hit=False; pops=0; lost=None; margin=None; planned=None; later=False; continue
        if cur is None: continue
        i=l.find('T-Tap] ')
        if i>=0:
            s=l[i+7:]
            if ' Ziel ' in s:
                plan='Schlag@' in s; mm=re.search(r'Schlag@(-?\d+) <(\S+) (\S+) (\S+)\|(\S+) (\S+) (\S+)>',s)
                if mm:
                    ex,ey,ez,mx,my,mz=[float(mm[k].rstrip('>')) for k in range(2,8)]
                    ey2=my+1.62; dx=max(0,abs(ex-mx)-0.3); dz=max(0,abs(ez-mz)-0.3); dy=0 if ey<=ey2<=ey+1.8 else (ey-ey2 if ey>ey2 else ey2-ey-1.8)
                    marg=3-math.sqrt(dx*dx+dy*dy+dz*dz)
                else: marg=None
                if first and pops<2:
                    if plan: later=True
                    if planned and not plan and lost is None and not hit: lost=s.split()[0]
                if not first: margin=marg
            elif ' Crystal gesprengt' in s and not first: first=True; planned=plan
            elif ' Totem ' in s and ' geplatzt' in s: pops+=1
            elif 'Schlag in der Luft mit' in s and pops<2: hit=True
        k=l.find('ERGEBNIS ')
        if k>=0:
            q=l[k+9:].strip().split('|')
            if q[14]=='lief' and first: rows.append((cur,q[1],planned,later,hit,margin,int(q[17]),int(q[20]),lost))
            cur=None
    print(n,len(rows),'Kämpfe')
    for a in (True,False):
        r=[x for x in rows if x[2]==a]
        print('  beim ersten Sprengen',"Schlag geplant" if a else "kein Schlag geplant",len(r),': Schlag kam',sum(x[4] for x in r),'| kam nicht:',' '.join(f"{x[0]}({x[5]:.2f})" if x[5] is not None else str(x[0]) for x in r if not x[4])[:400])
    import collections
    g=collections.defaultdict(lambda:[0,0,0])
    for x in rows:
        if x[2] and x[5] is not None:
            b=min(6,max(-2,int(math.floor(x[5]/0.25)))); g[b][0]+=1; g[b][1]+=x[4]; g[b][2]+=x[7]<=2
    for b in sorted(g): print(f'     Platz bis zur Grenze {b*0.25:5.2f}..{b*0.25+0.25:.2f}: {g[b][0]:3d} Kämpfe, Schlag kam {g[b][1]:3d}, höchstens 2 Obsidian {g[b][2]:3d}')
