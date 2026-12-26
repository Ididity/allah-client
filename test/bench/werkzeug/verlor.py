#!/usr/bin/env python3
# verlor.py <läufe…> [-v] : Wann geht ein schon fertiger Plan (alle Pops, Schlag in der Luft, höchstens 2 Obsidian) wieder verloren, und warum
import re,sys,glob,os,collections
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
V='-v' in sys.argv
def ganz(l,ziel,ob,luft):
    c=re.findall(r'\[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+)',l); hit=luft or 'Schlag@' in l
    neu=sum(int(o)>=0 for _,o,_,_ in c)
    return len(c)>=ziel and (hit or ziel<2) and ob+neu<=2, (int(c[-1][3]) if c else -1)
for n in sys.argv[1:]:
    if n=='-v': continue
    G=collections.Counter(); A=collections.Counter(); F=0; nie=0; ok=0; det=[]
    for f in dateien(n):
        cur=None
        for l in open(f,encoding='utf-8',errors='replace'):
            m=re.search(r'START (\d+)\|',l)
            if m: cur=m[1]; ob=0; hits=0; da=False; war=False; weg=[]; last=None; pops=0; schlag=False; continue
            if cur is None: continue
            if 'ERGEBNIS '+cur+'|' in l:
                p=l[l.find('ERGEBNIS ')+9:].split('|')
                if p[14]=='lief':
                    F+=1
                    if not war: nie+=1
                    elif weg:
                        for a in weg[-1:]: G[a[2]]+=1
                        det.append((cur,weg))
                    else: ok+=1
                cur=None; continue
            if 'SCHLAG '+cur+'|' in l: hits+=1; continue
            if 'Obsidian gesetzt' in l: ob+=1; continue
            m=re.search(r'\] t(\d+) Ziel (\d).*?geprüft: (.*)',l)
            if m:
                t,z,rest=int(m[1]),int(m[2]),m[3]
                if z>=2:
                    g,e=ganz(rest,z,ob,hits>1)
                    if last and not g: weg.append([t,z,'?',''])
                    if g: war=True
                    last=g
                    akt=(t,g)
                continue
            m=re.search(r'\] t(\d+) Alter Plan: (.*)',l)
            if m and weg and weg[-1][0]==int(m[1]):
                g=re.sub(r'-?\d+, -?\d+, -?\d+','X',m[2]); g=re.sub(r'@\d+','@',g); g=re.sub(r'\([^)]*\)','',g)
                weg[-1][2]=g.split(';')[0].strip(); weg[-1][3]=m[2]
    print(f'{n}: {F} Kämpfe, nie ein ganzer Plan {nie}, einmal ganz und nie verloren {ok}, wieder verloren {sum(G.values())}')
    for k,c in G.most_common(14): print('   ',c,k)
    if V:
        for c,w in det: print('  ',c,' | '.join(f't{t} Ziel {z}: {d or "?"}' for t,z,_,d in w)[:230])
