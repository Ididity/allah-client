#!/usr/bin/env python3
# echtweg.py <lk-name…> : Ablauf jedes Kampfes in echter Zeit (Ticks nach dem Schlag) und woran es bei den nicht genauen lag
import re,sys
S='@ABLAGE@/'
ges=gut=0
for n in sys.argv[1:]:
    cur=[]
    for l in open(S+'lk-'+n+'.log',errors='replace'):
        m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
        if m: cur.append((int(m.group(1)),re.sub(r'<[^>]*>','',m.group(2))))
        m=re.search(r'\[PROBE\] Triple (\d+): (\d) Pops nach \[(.*?)\] Ticks, (\d+) Obsidian, (\d+) Crystals',l)
        if m:
            st=[t for t,x in cur if 'Start nach' in x]
            t0=st[0] if st else (cur[0][0] if cur else 0)
            e=[]
            for t,x in cur:
                k='S' if 'Schlag in der Luft' in x else 'O' if x.startswith('Obsidian gesetzt') else 'c' if x.startswith('Crystal gesetzt') else 'X' if x.startswith('Crystal gesprengt') else 'P' if re.match(r'Totem \d geplatzt',x) else None
                if k: e.append(k+str(t-t0))
            f=''.join(re.sub(r'\d','',x) for x in e if x[0]!='P')
            ok=m.group(2)=='3' and re.fullmatch(r'O?cXS(O?cX)(cX)',f) is not None
            ges+=1; gut+=ok
            if not ok: print(n,m.group(1),'Pops',m.group(2),'['+m.group(3)+']',' '.join(e))
            cur=[]
print('genau',gut,'von',ges)
