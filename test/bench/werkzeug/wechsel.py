#!/usr/bin/env python3
# wechsel.py <läufe oder lk-log…> : Wie oft wechselt der Client vor dem ersten gesetzten Obsidian den Platz, und wann sitzt der erste
import re,sys,os
from collections import Counter
S='@ABLAGE@/'
V='-v' in sys.argv
for n in [a for a in sys.argv[1:] if a!='-v']:
    p=n if os.path.exists(n) else S+'bench/'+n+'.log'
    K=[];cur=None;ps=None
    for l in open(p,errors='replace'):
        m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
        if m:
            t=int(m[1]);s=m[2]
            if s.startswith('Start nach'): cur={'t0':t,'orte':[],'erst':None,'nicht':0,'spaet':[]}; K.append(cur); continue
            if cur is None or cur['erst'] is not None: continue
            g=re.match(r'Ziel .*? geprüft: \[(-?\d+ -?\d+ -?\d+) o(-?\d+) c(-?\d+) @(\d+)',s)
            if g:
                if not cur['orte'] or cur['orte'][-1]!=g[1]: cur['orte'].append(g[1])
            elif s.startswith('Ziel '): cur['nicht']+=1
            if 'noch nicht da' in s: cur['spaet'].append(t-cur['t0'])
            if s.startswith('Obsidian gesetzt') or s.startswith('Crystal gesetzt'): cur['erst']=t-cur['t0']
    K=[k for k in K]
    N=len(K)
    if not N: print(n,'nichts'); continue
    w=Counter(min(5,max(0,len(k['orte'])-1)) for k in K)
    print(f"{os.path.basename(p)}: {N} Starts; Wechsel vor dem ersten Block: "+', '.join(f'{a}: {w[a]}' for a in sorted(w))+f"; erster Block nach Ticks: {dict(sorted(Counter(k['erst'] for k in K if k['erst'] is not None).items()))}; nie: {sum(k['erst'] is None for k in K)}; Blick/Hand zu spät in {sum(bool(k['spaet']) for k in K)}")
    if V:
        for k in K:
            if len(k['orte'])>2 or k['erst'] is None: print('   ',k)
