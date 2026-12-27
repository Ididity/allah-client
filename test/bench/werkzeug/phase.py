#!/usr/bin/env python3
# phase.py <lk-name…> : wie liegt der Server-Tick zum Client-Tick (ms nach dem Client-Tick), und wie viele Kämpfe klappten da
import re,sys,statistics as st
S='/tmp/claude-0/s/299574093942/scratchpad/'
for name in sys.argv[1:]:
    c=[];s=[];n=g=0;rows=[];ab=[]
    for l in open(S+'lk-'+name+'.log',errors='replace'):
        m=re.search(r't(\d+) Spur ich.* uhr ([\d.]+) ping',l)
        if m: c.append(float(m[2]))
        m=re.search(r'\[SRV\] T(\d+) .* uhr ([\d.]+)',l)
        if m: s.append(float(m[2]))
        m=re.search(r'antworten (\d+) \[([\d, ]*)\]',l)
        if m: ab.append(m[2])
        m=re.search(r'PROBE\] Triple (\d+): (\d) Pops',l)
        if m:
            n+=1; g+=m[2]=='3'; d=[]
            for x in s:
                y=[q for q in c if q<=x]
                if y and x-y[-1]<50: d.append(x-y[-1])
            rows.append('%s:%s%s'%(m[1],'%d'%st.median(d) if d else '?','' if m[2]=='3' else '(%s)'%m[2])); c=[];s=[]
    print(name,g,'von',n,'| ms nach dem Client-Tick je Kampf:',' '.join(rows))
