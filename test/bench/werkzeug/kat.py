# kat.py <läufe...> : Erfolg nach Bewegung, Gelände, Schwierigkeit; dazu welche stehenden Gegner nicht klappen
import sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
R=[load('@ABLAGE@/bench/'+f+'.log') for f in sys.argv[1:]]
for key in ('art','bewegung','land','schwer','ruest','staerke','meins','ping'):
    c=collections.defaultdict(lambda:[0,0,0,0])
    for r in R:
        for q in r.values():
            k=q.get(key,'?'); c[k][0]+=1
            for j in (1,2,3): c[k][j]+=q['pops']>=j
    print(key+':',' | '.join('%s %d%%/%d%% (%d)'%(k,100*v[3]/v[0],100*v[2]/v[0],v[0]/len(R)) for k,v in sorted(c.items(),key=lambda x:-x[1][3]/x[1][0])))
print('stehende, die nicht immer klappen:')
ids=sorted(R[0])
for i in ids:
    q=R[0][i]
    if q['bewegung'] in('steht','hüpft'):
        p=[r[i]['pops'] if i in r else -1 for r in R]
        if min(p)<3: print('  ',i,q['art'],q['bewegung'],q['land'],q['schwer'],'Leben',q['leben'],q['ruest'],q['staerke'],'mein Ping',q['meins'],'Pops',p)
