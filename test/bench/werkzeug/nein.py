#!/usr/bin/env python3
# nein.py <lauf> [-v] : Kämpfe, in denen der Server Klicks ablehnt: was abgelehnt wurde und was daraus wurde
import re,sys,collections
S='/tmp/claude-0/s/299574093942/scratchpad/bench/'; V='-v' in sys.argv
for name in [a for a in sys.argv[1:] if a[0]!='-']:
    st=collections.defaultdict(lambda:[0,0]); cur=[]; last=None; pops=0; lines=[]
    for l in open(S+name+'.log',errors='replace'):
        l=re.sub(r'<[^>]*>','',l.rstrip())
        m=re.search(r't(\d+) (Obsidian|Crystal) gesetzt bei',l)
        if m: last=(m[2][0],int(m[1]))
        if 'Server lehnt ab' in l: cur.append(last[0] if last else '?')
        m=re.search(r't\d+ .*(kam nicht|abgelehnt|Kein Plan mehr|Abbruch|neu schlage|schlage neu)',l)
        if m: lines.append(re.sub(r'^.*?(t\d+ )',r'\1',l)[:110])
        m=re.search(r'ZEITEN (\d+)\|(.*)',l)
        if m: pops=m[2].count('P')+m[2].count('T'); vid=m[1]; zeit=m[2]
        if 'ERGEBNIS' in l:
            k=''.join(cur) or 'keiner'; st[k][0]+=1; st[k][1]+=pops>=(2 if "-d" in sys.argv else 3)
            if V and pops<3: print(vid,k,pops,'Pops |',zeit[:60],'|',' ; '.join(lines)[:260])
            cur=[]; lines=[]; pops=0
    print(name,{k:'%d von %d'%(b,a) for k,(a,b) in sorted(st.items())})
