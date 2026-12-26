#!/usr/bin/env python3
# warum.py <lauf...> : warum der Obsidian nach dem Schlag in der Luft nicht gleich im nächsten Tick kommt
import re,sys
from collections import Counter
S='@ABLAGE@/bench/'
for n in sys.argv[1:]:
    cur=[];C=Counter();W=Counter();ex={}
    for l in open(S+n+'.log',errors='replace'):
        m=re.search(r'\[Auto T-Tap\] (t(\d+) [^\n]*)',l)
        if m: cur.append((int(m.group(2)),m.group(1)))
        i=l.find('ERGEBNIS ')
        if i>=0:
            p=l[i+9:].strip().split('|')
            if len(p)>21 and p[14]=='lief':
                h=[t for t,x in cur if 'Schlag in der Luft' in x][:1]
                o=[t for t,x in cur if 'Obsidian gesetzt' in x and h and t>h[0]][:1]
                if h and o:
                    d=o[0]-h[0]; C[min(d,5)]+=1
                    if d>=2:
                        w=[re.search(r' wegen (\w+)',x).group(1) for t,x in cur if t==h[0]+1 and ' wegen ' in x][:1] or ['?']
                        # was hatte der Plan beim Schlag vor?
                        pl=[re.search(r'Schlag@0[^\[]*\[[^\]]*? o(-?\d+)',x) for t,x in cur if t==h[0] and x.split(' ',1)[1].startswith('Ziel')]
                        v=pl[0].group(1) if pl and pl[0] else '?'
                        W[(w[0],'geplant +'+v,'wurde +'+str(d) if d<5 else 'wurde 5+')]+=1
                        ex.setdefault((w[0],v),[]).append(p[0])
            cur=[]
    print(n,dict(sorted(C.items())))
    for k,v in W.most_common(12): print('   ',v,*k)
    print('   ',{k:v[:6] for k,v in list(ex.items())[:8]})
