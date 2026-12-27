#!/usr/bin/env python3
# fern.py <ordner> <runde> : ein Kampf vom echten Server, jeder Schritt kurz. fern.py <ordner> : je Crystal, was gerechnet war und was kam
import re,sys
L=[re.sub(r'<[^>]*>','',l.rstrip()) for l in open(sys.argv[1]+'/aus/ich.log',errors='replace')]
want=sys.argv[2] if len(sys.argv)>2 else None
blk=[]
for l in L:
    m=re.search(r'\[PROBE\] ((?:Triple Sprung|Triple|D-Tap|Fullbox) \d+): (.*)',l)
    blk.append(l)
    if not m: continue
    name=m[1]
    if want is None or name==want:
        if want:
            for x in blk:
                y=re.sub(r'^.*?(Auto T-Tap\] |\[STDOUT\]: |\[FERN\] )','',x)
                if re.search(r' Bild |Rechenzeit|Schlagwert$|Nebenher|Keine Perle|Plugin|Chat: ',x): continue
                print(y[:int(sys.argv[3]) if len(sys.argv)>3 else 230])
        else:
            bild={};ev=[];pops=[]
            for x in blk:
                k=re.search(r'\] t(\d+) Bild (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',x)
                if k: bild[int(k[1])]=tuple(float(v) for v in k.groups()[1:]); continue
                k=re.search(r'\] t(\d+) Totem',x)
                if k: pops.append(int(k[1])); continue
                k=re.search(r'\] t(\d+) Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+), Gegner (-?[\d.]+) (-?[\d.]+) (-?[\d.]+), ich (-?[\d.]+) (-?[\d.]+) (-?[\d.]+): ([\d.]+) von ([\d.]+), roh ([\d.]+)',x)
                if k: ev.append(('C',[float(v) for v in k.groups()])); continue
                k=re.search(r'\] t(\d+) (Schlag in der Luft|Start nach|Crystal gesetzt|Der Crystal kam nicht|Fertig|Abbruch|abgebrochen|Mit der Perle|Noch einmal|Obsidian gesetzt)(.*)',x)
                if k: ev.append((k[2],int(k[1]),k[3][:70]))
            print('==',name,m[2][:90])
            for e in ev:
                if e[0]=='C':
                    g=e[1];t=int(g[0]);p=any(t<x<=t+6 for x in pops)
                    s=' '.join(f'+{k} {bild[t+k][0]:.1f} {bild[t+k][1]:.1f} {bild[t+k][2]:.1f}' for k in (0,2,3,4,5,6) if t+k in bild)
                    print(f"  t{t} Crystal {g[1]:.0f} {g[2]:.0f} {g[3]:.0f} gerechnet er {g[4]:.1f} {g[5]:.1f} {g[6]:.1f}: {g[10]:.0f} von {g[11]:.0f} roh {g[12]:.0f} {'POP' if p else '-- kein Pop'} | gesehen {s}")
                else: print(f"  t{e[1]} {e[0]}{e[2]}")
    blk=[]
