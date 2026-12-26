#!/usr/bin/env python3
# abbruch.py <läufe…> [-v] : Wie oft ist ein guter Plan einen Tick später ganz weg, und nach welchem Handgriff
import re,sys,glob,os,collections
S='@ABLAGE@'
v='-v' in sys.argv
for n in [a for a in sys.argv[1:] if a!='-v']:
    p=f'{S}/bench/{n}.log'; fs=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    N=0; art=collections.Counter(); bsp=collections.defaultdict(list)
    for f in fs:
        i=None; last=None; did=''; plan=''
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l:
                i=l.split('START ')[1].split('|')[0]; last=None; did=''; continue
            if 'ERGEBNIS ' in l: N+=1; continue
            m=re.search(r'\] t(\d+) (.*)',l) or re.search(r'(?:^|\s)t(\d+) (.*)',l)
            if not m: continue
            t=int(m.group(1)); x=m.group(2)
            if x.startswith('Ziel '):
                w=re.search(r'Wert (-?[\d.]+), (\d+) geprüft: ?(.*)',x)
                if not w: continue
                val=float(w.group(1)); z=int(x.split()[1])
                if last and last[0]==t-1 and last[2]==z and last[1]>0.6 and val<0.05:
                    art[did or 'nichts']+=1; bsp[did or 'nichts'].append((i,t,last[1],plan[:60]))
                last=(t,val,z); plan=w.group(3); did=''
            elif 'Obsidian gesetzt' in x: did='Obsidian'
            elif 'Crystal gesetzt' in x: did='Crystal'
            elif 'gesprengt' in x: did='gesprengt'
            elif 'Perle gelandet' in x: did=did or 'Perle gelandet'
            elif 'Schlag in der Luft' in x: did='Schlag'
    print(f'{n:9} {N} Kämpfe, Plan plötzlich weg:',dict(art))
    if v:
        for k,b in bsp.items():
            print('  ',k)
            for e in b[:12]: print('      ',*e)
