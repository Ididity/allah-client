#!/usr/bin/env python3
# form.py <läufe…> [-v] : Wie oft läuft das Triple genau so: Schlag, Obi, Crystal, Pop, Schlag, Obi, Crystal, Pop, Crystal, Pop; und wie viele Obsidian werden verbraucht
import re,sys,glob,os
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def q(x,a): x=sorted(x); return x[min(len(x)-1,int(a*len(x)))] if x else 0
V='-v' in sys.argv
for n in sys.argv[1:]:
    if n=='-v': continue
    E={};Z={}
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                p=l[i+9:].strip().split('|')
                if len(p)>21 and p[14]=='lief': E[p[0]]=p
            i=l.find('ZEITEN ')
            if i>=0:
                id_,z=l[i+7:].strip().split('|'); Z[id_]=z.split()
    ob={};hit=0;schoen=0;N=0;t3=[];th=[];spaet=[];sch=[]
    for id_,p in E.items():
        N+=1
        o=int(p[20]); gibt=int(p[19]); z=Z.get(id_,[])
        ob[min(o,4)]=ob.get(min(o,4),0)+1
        s=[int(re.sub(r'\D','',x)) for x in z if x[0]=='S']
        pops=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
        luft=[a for a in s if pops and a>pops[0] and (len(pops)<3 or a<pops[2])]
        if luft: hit+=1; th.append(luft[0]-s[0])
        gut=bool(luft) and len(pops)>=3 and o<=2 and gibt==3
        if gut: schoen+=1
        if len(pops)>=3: t3.append(pops[2]); 
        if luft and len(pops)>=3: spaet.append(pops[2]-luft[0])
        if V and not gut: print('  ',id_,p[12],p[7],'Pops',p[17],'Crystals',gibt,'Obsidian',o,' '.join(z))
    if not N: print(n,'nichts'); continue
    print(f"{n}: {N} Kämpfe, genau wie gewünscht {schoen} = {100*schoen/N:.0f} %; Schlag in der Luft {hit} = {100*hit/N:.0f} %, Obsidian: "+', '.join(f'{k if k<4 else "4+"}: {ob[k]}' for k in sorted(ob)))
    print(f"    Schlag in der Luft nach {q(th,.1)}/{q(th,.5)}/{q(th,.9)} Ticks, Pop 3 nach {q(t3,.1)}/{q(t3,.5)}/{q(t3,.9)} Ticks, vom Schlag bis Pop 3 {q(spaet,.1)}/{q(spaet,.5)}/{q(spaet,.9)}")
