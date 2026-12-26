#!/usr/bin/env python3
# bruch.py <lauf> [kampf...] : wo der Plan in den nicht ganz genauen Kämpfen gerissen ist, mit Grund
import re,sys,subprocess
from collections import Counter
S='@ABLAGE@/'
n=sys.argv[1]
o=subprocess.run(['python3',S+'tools/form.py',n,'-v'],capture_output=True,text=True).stdout
B=set(sys.argv[2:]) or {l.split()[0] for l in o.splitlines() if re.match(r'   \d',l)}
cur=[];G=Counter()
for l in open(S+'bench/'+n+'.log',errors='replace'):
    m=re.search(r'\[Auto T-Tap\] (t(\d+) [^\n]*)',l)
    if m: cur.append((int(m.group(2)),re.sub(r'^t\d+ ','',m.group(1))))
    i=l.find('ERGEBNIS ')
    if i>=0:
        p=l[i+9:].strip().split('|')
        if p[0] in B and len(p)>21 and p[14]=='lief':
            st=[t for t,x in cur if 'Start nach' in x]
            t0=st[-1] if st else cur[0][0]
            last=None
            print('---',p[0],p[12],p[7])
            for t,x in cur:
                m=re.match(r'Ziel (\d) .*?Wert (-?[\d.]+), \d+ geprüft: ?(.*)',x)
                if m:
                    z,w,pl=int(m.group(1)),float(m.group(2)),re.sub(r'<[^>]*>','',m.group(3))
                    if last and z==last[1] and w<last[2]-0.25 and not ('Schlag@0' in last[3] and w>last[2]-0.75) and t-t0<26:
                        r=[y for u,y in cur if u==t and y.startswith('Alter Plan')]
                        k=re.search(r': (kein Blick zum Sprengen|zu wenig Schaden|noch nicht so weit|Crystal zu weit|[^;(]*)[;(]',r[-1]) if r else None
                        G[(k.group(1).strip() if k else '?')]+=1
                        print('  ',t-t0,'%.2f -> %.2f'%(last[2],w),'|',last[3][:150]); print('        jetzt',pl[:150]); print('        ',(r[-1][:230] if r else 'ohne Grund'))
                    last=(t,z,w,pl)
        cur=[]
print(G.most_common())
