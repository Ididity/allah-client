# fit.py <läufe...> : wie oft klappt ein geplanter Pop wirklich, je nach Vorlauf und Überschuss (gegeben, dass die Pops davor geklappt haben)
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
src=open('@ABLAGE@/tools/loss.py').read().split("r=load(")[0]
exec(src)
H=[1,4,8,13,19,26,99];M=[0.3,0.6,1,2,3,4,6,9,99]
def bi(v,b):
    for i,x in enumerate(b):
        if v<=x: return i
    return len(b)-1
T=collections.defaultdict(lambda:[0,0])
for f in sys.argv[1:]:
    for i,q in load('@ABLAGE@/bench/'+f+'.log').items():
        art=('Mensch' if q['art']=='Mensch' else 'Bot' if q['art']=='Bot' else 'Husk')
        ruhig='steht' if q['bewegung'] in('steht','hüpft') else 'bewegt'
        for x in q['log']:
            m=re.match(r't(\d+) Ziel (\d)',x)
            if not m: continue
            have=3-int(m[2]);n=0
            for s in shots(x):
                if s['hit']: continue
                if s['p']<0.05: continue
                n+=1
                if q['pops']<have+n-1: break
                c=T[(art,ruhig,bi(s['at'],H),bi(s['dmg']-s['need'],M))]
                c[1]+=1;c[0]+=q['pops']>=have+n
for a in ('Bot','Mensch','Husk'):
    for ru in ('steht','bewegt'):
        print(a,ru,'   Überschuss bis:',' '.join('%8s'%x for x in M))
        for h in range(len(H)):
            row=[]
            for m in range(len(M)):
                c=T.get((a,ru,h,m),[0,0]); row.append('%3.0f%%/%-4d'%(100*c[0]/c[1],c[1]) if c[1]>=8 else '    .   ')
            print('  Vorlauf bis %2d Ticks            '%H[h],' '.join(row))
