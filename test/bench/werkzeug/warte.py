# warte.py <läufe...> : wie lange liegt der Crystal fertig da, während der Plan jeden Tick "gleich" (@1) sagt?
import re,sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
src=open('@ABLAGE@/tools/loss.py').read().split("r=load(")[0]
exec(src)
for f in sys.argv[1:]:
    c=collections.Counter();lang=[]
    for i,q in sorted(load('@ABLAGE@/bench/'+f+'.log').items()):
        run=0;spot=None
        for x in q['log']:
            m=re.match(r't(\d+) Ziel (\d)',x)
            if m:
                s=shots(x)
                if s and not s[0]['hit'] and s[0]['c']<0 and s[0]['at']==1:
                    run=run+1 if spot==s[0]['spot'] else 1; spot=s[0]['spot']
                else:
                    if run>1: c[run]+=1
                    if run>=3: lang.append((i,run,q['pops'],int(m[1])))
                    run=0;spot=None
    print(f,dict(c),'lang:',lang[:14])
