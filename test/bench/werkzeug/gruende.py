#!/usr/bin/env python3
# gruende.py <läufe…> : nur schwer: warum läuft das Triple nicht genau wie gewünscht? kein Schlag in der Luft, zu viel Obsidian, zu viele Crystals, zu wenig Pops
import re,sys,glob,os,collections
S='@ABLAGE@'
def lies(n):
    p=f'{S}/bench/{n}.log'; ds=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    E={};Z={}
    for f in ds:
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                q=l[i+9:].strip().split('|')
                if len(q)>21 and q[14]=='lief' and q[1] in ('Mensch','Bot'): E[q[0]]=q
            i=l.find('ZEITEN ')
            if i>=0: a,z=l[i+7:].strip().split('|'); Z[a]=z.split()
    return E,Z
for n in sys.argv[1:]:
    E,Z=lies(n); c=collections.Counter(); ids=collections.defaultdict(list); bew=collections.defaultdict(collections.Counter)
    for a,q in E.items():
        if q[7]!='schwer': continue
        z=Z.get(a,[]); s=[int(re.sub(r'\D','',x)) for x in z if x[0]=='S']; p=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
        luft=[b for b in s if p and b>p[0] and (len(p)<3 or b<p[2])]
        w=[]
        if len(p)<3: w.append('weniger als 3 Pops')
        else:
            if not luft: w.append('kein Schlag in der Luft')
            if int(q[20])>2: w.append(f'{q[20]} Obsidian')
            if int(q[19])>3: w.append(f'{q[19]} Crystals')
        k=', '.join(w) or 'wie gewünscht'; c[k]+=1; ids[k].append(a); bew[q[11]][k=='wie gewünscht']+=1
    N=sum(c.values()); print(f'{n}: {N} schwere Kämpfe')
    for k,v in c.most_common(12): print(f'   {v:3d} = {100*v/N:4.1f} %  {k:45s} {" ".join(ids[k][:14])}')
