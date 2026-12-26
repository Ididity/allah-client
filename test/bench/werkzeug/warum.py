#!/usr/bin/env python3
# warum.py <lauf> : In den Kämpfen, in denen ein Schlag nach dem ersten Totem gegangen wäre, aber nicht kam: Was plante der Client in genau diesen Ticks
import re,sys,glob,os,math
S='@ABLAGE@'
def weit(ich,er):
    x,y,z=ich[0],ich[1]+1.62,ich[2]
    dx=max(0,abs(x-er[0])-0.3); dz=max(0,abs(z-er[2])-0.3)
    dy=max(0,er[1]-y,y-er[1]-1.8)
    return math.sqrt(dx*dx+dy*dy+dz*dz)
n=sys.argv[1]
p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
for f in fs:
    i=None
    for l in open(f,encoding='utf-8',errors='replace'):
        if 'BENCH] START ' in l:
            i=l.split('START ')[1].split('|')[0]; pops=0; sch=False; schutz=99; out=[]; ziel=''; reste=[]; continue
        if 'ERGEBNIS ' in l:
            if i and out and not sch:
                g=l.split('ERGEBNIS ')[1].split('|')
                print(f'== {i} {g[1]} {g[7]} {g[11]} {g[12]} {g[13]} pops {g[17]} ticks {g[21]}')
                for o in out[:7]: print('  ',o)
            i=None; continue
        if i is None: continue
        t=l.split('T-Tap] ')[-1].strip()
        if ' geplatzt' in l and 'Totem ' in l: pops+=1
        if pops!=1: continue
        if 'Schlag in der Luft mit' in l: sch=True; continue
        m=re.search(r'(t\d+) Ziel 2 Leben [\d.]+ Schutz (-?\d+)/',l)
        if m: schutz=int(m.group(2)); ziel=re.sub(r'<[^>]*>','',t.split('Wert ')[-1]); tick=m.group(1); continue
        m=re.search(r'Spur ich (\S+) (\S+) (\S+) .*? er (\S+) (\S+) (\S+) ',l)
        if m and schutz<=1:
            g=[float(x) for x in m.groups()]; d=weit(g[:3],g[3:])
            if d<=2.95: out.append(f'{tick} Abstand {d:.2f} Höhe {g[4]-g[1]:.2f} Schutz {schutz} Wert {ziel[:170]}')
            continue
        if out and ('Schlag geht' in l or 'gesetzt' in l or 'gesprengt' in l): out.append('      '+t[:120])
