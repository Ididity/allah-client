#!/usr/bin/env python3
# roh.py <läufe…> [-v] : Wie gut stimmt der vorausgerechnete rohe Schaden von jedem Crystal mit dem vom Server? Getrennt nach dem, was davor war
import re,sys,glob,os
S='@ABLAGE@'
V='-v' in sys.argv
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
for n in sys.argv[1:]:
    if n=='-v': continue
    G={}
    for f in dateien(n):
        ev=[]
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: ev=[]
            elif 'Crystal gesprengt bei' in l:
                m=re.search(r'\[Auto T-Tap\] t(\d+).*Gegner (\S+) (\S+) (\S+), ich (\S+) (\S+) (\S+): .*roh ([\d.]+)',l)
                if m: ev.append(('C',int(m.group(1)),float(m.group(8)),l))
            elif 'Schlag in der Luft' in l or 'Schlag mit' in l or 'Start nach deinem Schlag' in l:
                m=re.search(r'\[Auto T-Tap\] t(\d+)',l)
                if m: ev.append(('L' if 'Schlag in der Luft' in l else 'S',int(m.group(1)),0.0,l))
            elif 'ERGEBNIS ' in l:
                p=l[l.find('ERGEBNIS ')+9:].strip().split('|')
                if len(p)<24 or p[14]!='lief': continue
                real=[float(x) for x in re.findall(r' ?C([\d.]+):',p[23])] if len(p)>23 else []
                if not real: real=[float(x) for x in re.findall(r'\bC([\d.]+):',l)]
                if 'HARD' in p[7].upper() or 'SCHWER' in p[7].upper(): real=[x*1.5 for x in real]
                k=0; last=''; since=None
                for i,e in enumerate(ev):
                    if e[0]!='C': last=e[0]; since=e[1]; continue
                    if k<len(real):
                        art=('nach Luftschlag' if last=='L' else 'nach Bodenschlag' if last=='S' else 'nach Crystal')
                        G.setdefault(art,[]).append((e[2],real[k],p[0],e[1]-(since or e[1])))
                        if V and abs(e[2]-real[k])>8: print('  ',p[0],art,f'gedacht {e[2]:.1f} wirklich {real[k]:.1f}',f'{e[1]-(since or e[1])} Ticks danach')
                    k+=1; last='C'; since=e[1]
    print(n)
    for a,x in sorted(G.items()):
        d=sorted(abs(p-r) for p,r,_,_ in x); m=len(d)
        print(f'   {a}: {m} Crystals, Fehler im rohen Schaden mittel {sum(d)/m:.1f}, Hälfte unter {d[m//2]:.1f}, 90 % unter {d[int(.9*m)]:.1f}, über 8 daneben {sum(1 for y in d if y>8)} ({100*sum(1 for y in d if y>8)/m:.0f} %)')
