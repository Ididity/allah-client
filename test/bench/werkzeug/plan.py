#!/usr/bin/env python3
# plan.py <lauf> <kampf> [von] [bis] : was der Plan Tick für Tick vorhatte
import re,sys,os
S='@ABLAGE@/bench/'
n,k=sys.argv[1:3];von=int(sys.argv[3]) if len(sys.argv)>3 else 0;bis=int(sys.argv[4]) if len(sys.argv)>4 else 40
cur=[]
for l in open(S+n+'.log',errors='replace'):
    m=re.search(r'\[Auto T-Tap\] (t(\d+) [^\n]*)',l)
    if m: cur.append((int(m.group(2)),m.group(1)))
    i=l.find('ERGEBNIS ')
    if i>=0:
        p=l[i+9:].strip().split('|')
        if p[0]==k:
            st=[t for t,x in cur if 'Start nach' in x]
            t0=st[-1] if st else cur[0][0]
            for t,x in cur:
                if not von<=t-t0<=bis: continue
                if re.search('Rechenzeit|Schlagwert|Server-Tempo|Nichts|Spur|Bild |Keine Perle|Neuer Schlag|Blick .* soll',x): continue
                x=re.sub(r'^t\d+ ','',x)
                x=re.sub(r'<[^>]*>','',x)
                print(t-t0,x[:300])
        cur=[]
