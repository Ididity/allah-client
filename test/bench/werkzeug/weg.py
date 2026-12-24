import sys,re,collections
# weg.py <lauf> : Ergebnis vom Lauftest je Landschaft
S='/tmp/claude-0/s/299574093942/scratchpad/bench/'
for n in sys.argv[1:]:
    k=collections.defaultdict(list); bad=[]
    for l in open(S+n+'.log',errors='replace'):
        if '[BENCH] WEG ' not in l: continue
        p=l.split('[BENCH] WEG ')[1].strip().split('|')
        t,luft,way,miss,turn,life=int(p[4]),*map(float,p[5:10]); ok=p[10]=='ok'
        k[p[1]].append((ok,t,luft,way,life,turn))
        if not ok or life<20: bad.append(p)
    a=sum(len(v) for v in k.values()); g=sum(q[0] for v in k.values() for q in v)
    print(n,'angekommen %d von %d'%(g,a))
    for x,v in k.items():
        o=[q for q in v if q[0]]
        print('  %-8s %3d/%-3d'%(x,len(o),len(v)),'Tempo %.2f Blöcke/s'%(sum(q[2] for q in o)*20/max(1,sum(q[1] for q in o))) if o else '','Umweg %.2f'%(sum(q[3] for q in o)/max(1,sum(q[2] for q in o))) if o else '','Leben verloren bei %d'%sum(q[4]<20 for q in v))
    for p in bad: print('   ',' '.join(p)[:150])
