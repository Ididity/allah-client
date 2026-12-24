# calib.py <logs...> : wie stark ändert sich der Überschuss (Schaden minus Leben) vom Plan bis zum Knall?
import re,sys,collections,statistics as st
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
src=open('@ABLAGE@/tools/loss.py').read().split("r=load(")[0]
exec(src)
D=collections.defaultdict(list);K=collections.defaultdict(lambda:[0,0])
for f in sys.argv[1:]:
    for i,q in load('@ABLAGE@/bench/'+f+'.log').items():
        L=q['log'];ex=[];pl=[]
        for x in L:
            m=re.match(r't(\d+) Crystal gesprengt bei (-?\d+), (-?\d+), (-?\d+),.*: (\S+) von (\S+), roh',x)
            if m: ex.append((int(m[1]),'%s %s %s'%(m[2],m[3],m[4]),float(m[5])-float(m[6])))
            m=re.match(r't(\d+) Ziel (\d)',x)
            if m: pl.append((int(m[1]),shots(x)))
        art='Husk' if q['art']=='Husk' else q['art']
        for t,sh in pl:
            blasts=0
            for s in sh:
                if s['hit']: continue
                h=s['at'];k=[e for e in ex if e[1]==s['spot'] and abs(e[0]-t-h)<=2 and e[0]>=t]
                b=0 if h<=1 else 1 if h<=4 else 2 if h<=8 else 3 if h<=13 else 4 if h<=19 else 5 if h<=26 else 6
                K[(art,b)][1]+=1
                if k:
                    K[(art,b)][0]+=1
                    D[(art,b,blasts)].append((s['dmg']-s['need'])-k[0][2])
                blasts+=1
B=['0-1','2-4','5-8','9-13','14-19','20-26','27+']
for k in sorted(D):
    v=sorted(D[k]);n=len(v)
    if n<25: continue
    print('%-7s Ticks %-6s nach %d Crystals n=%5d Mitte %+.1f  Streuung (16-84%%) %.1f  schlechteste 10%% %+.1f'%(k[0],B[k[1]],k[2],n,v[n//2],(v[int(n*.84)]-v[int(n*.16)])/2,v[int(n*.9)]))
print('so oft blieb die Stelle im Plan bis zum Knall:',{(a,B[b]):'%.0f%%'%(100*c[0]/c[1]) for (a,b),c in sorted(K.items())})
