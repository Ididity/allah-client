# Vergleicht Menschen, deren Meldung vor (früh) oder nach (spät, "s") meinen Paketen ankommt
import sys,re,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
g=collections.defaultdict(list)
for n in sys.argv[1:]:
    r=load('@ABLAGE@/bench/'+n+'.log')
    for z in open('@ABLAGE@/bench/'+n+'.log',errors='replace'):
        m=re.search(r'START (\d+)\|Mensch\|(\d)\+(\d)(s?)\|',z)
        if m and int(m[1]) in r:
            q=r[int(m[1])]
            g[('spät' if m[4] else 'früh', 'steht' if q['bewegung']=='steht' else 'bewegt')].append(q['pops'])
for k,v in sorted(g.items()):
    print(k,len(v),'3+ %.0f%% 2+ %.0f%% 1+ %.0f%%'%tuple(100*sum(p>=x for p in v)/len(v) for x in (3,2,1)))
