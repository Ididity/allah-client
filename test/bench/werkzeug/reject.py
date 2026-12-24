# reject.py <laeufe...> : wie oft der Server einen Crystal oder Obsidian ablehnt und was die Runde dann noch bringt
import re,sys
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
for n in sys.argv[1:]:
    r=load('@ABLAGE@/bench/'+n+'.log')
    put=0;bad=0;rounds=set();ob=0
    for i,q in r.items():
        open_={}
        last=None
        for y in q['log']:
            m=re.match(r't(\d+) (.*)',y)
            if not m: continue
            t=int(m[1]);x=m[2]
            g=re.match(r'Crystal gesetzt bei (.*)',x)
            if g: open_[g[1]]=t;put+=1;continue
            g=re.match(r'Crystal gesprengt bei ([-\d, ]+?), Gegner',x)
            if g:
                open_.pop(g[1],None);open_={}
                continue
            for k,v in list(open_.items()):
                if t-v>8:
                    bad+=1;rounds.add(i);open_.pop(k)
        
    g=[r[i]['pops'] for i in rounds]
    print(n,'gesetzt',put,'nie gesprengt',bad,'Runden',len(rounds),'davon 3+',sum(p>=3 for p in g),'<2',sum(p<2 for p in g),sorted(rounds)[:40])
