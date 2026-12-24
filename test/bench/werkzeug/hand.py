# hand.py <läufe...> : Pops 1/2/3 und ob am Ende ein Totem in der Hand ist
import sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
for f in sys.argv[1:]:
    r=load('@ABLAGE@/bench/'+f+'.log'); n=len(r)
    p=[sum(q['pops']>=k for q in r.values()) for k in(1,2,3)]
    h=[q for q in r.values() if 'Hand' in q.get('notiz','')]
    t=[q for q in h if 'totem' in q['notiz']]
    w=[q for q in h if q['pops']>=2]
    print(f,n,'Pops 1+ %d%% 2+ %d%% 3+ %d%%'%tuple(100*x/n for x in p),'Totem in der Hand',len(t),'von',len(h),'| bei 2+ Pops',sum('totem' in q['notiz'] for q in w),'von',len(w))
    print('   ohne Totem am Ende:',[(q['id'],q['pops'],q['notiz'].split(':')[-1]) for q in w if 'totem' not in q['notiz']][:20])
    print('   unter 2 Pops:',[(q['id'],q['pops'],q['art'],q['bewegung'],q['land']) for q in r.values() if q['pops']<2][:50])
