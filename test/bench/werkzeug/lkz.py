#!/usr/bin/env python3
# lkz.py <lk-name…> : Triples in echter Zeit: Pops, Crystals, und ob das Abheben einen Tick zu spät geschätzt war
import re,sys
S='/tmp/claude-0/s/299574093942/scratchpad/'
for name in sys.argv[1:]:
    start=None; spät=n=gut=0; ab=[]; aus=[]; ping=set()
    for l in open(S+'lk-'+name+'.log',errors='replace'):
        m=re.search(r't(\d+) Start nach deinem Schlag',l)
        if m: start=int(m[1]); ab=[]; ping=set()
        m=re.search(r' ping (\d+) schub (-?\d+)',l)
        if m: ping.add((int(m[1]),int(m[2])))
        m=re.search(r't(\d+) Spur ich .*? er ([\d.-]+) ([\d.-]+) ([\d.-]+) (.*)',l)
        if m and start is not None and int(m[1])-start<=1:
            t=int(m[1])-start; k=re.findall(r'\|(\d+) [\d.-]+ ([\d.-]+) [\d.-]+',m[5]); b=float(m[3])
            h=next((int(a) for a,y in k if float(y)>b+0.05),None); ab.append(None if h is None or b>200.05 else t+h)
        m=re.search(r'PROBE\] Triple (\d+): (\d) Pops(.*)',l)
        if m:
            n+=1; gut+=m[2]=='3'; s=len(ab)>1 and ab[1]==2; spät+=s
            if m[2]!='3': aus.append('%s: %s Pops %s ping/schub %s%s'%(m[1],m[2],ab[:2],sorted(ping),m[3][:90]))
            start=None; ab=[]; ping=set()
    print(name,'3 Pops',gut,'von',n,'| einen Tick zu spät geschätzt',spät); [print('  ',a) for a in aus]
