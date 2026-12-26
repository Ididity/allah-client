#!/usr/bin/env python3
# echtzeig.py <log> <kampf> [von] [bis] [-z muster] : ein Kampf in echter Zeit, Ticks bezogen auf den Schlag in der Luft
import re,sys
p=sys.argv[1];nr=int(sys.argv[2]);a=int(sys.argv[3]) if len(sys.argv)>3 else -12;b=int(sys.argv[4]) if len(sys.argv)>4 else 30
z=open(p,errors='replace').read().splitlines()
end=[i for i,l in enumerate(z) if re.search(r'PROBE\] Triple %d\b'%nr,l)][0]
st=[i for i,l in enumerate(z[:end]) if 'Start nach deinem Schlag' in l][-1]
Z=[]
for l in z[st:end]:
    m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
    if m: Z.append((int(m[1]),m[2]))
L=[t for t,s in Z if s.startswith('Schlag in der Luft')]
o=L[0] if L else Z[0][0]
srv=[l for l in z[st:end+1] if '[SRV]' in l]
print(z[end][z[end].index('Triple'):],'| Ticks ab dem Schlag in der Luft')
for t,s in Z:
    if not a<=t-o<=b: continue
    if re.match(r'(Nebenher|Rechenzeit|Schlagwert|Server-Tempo|Spur|Vor dem)',s): continue
    print(f'{t-o:+d} {s[:300]}')
print('--- Server')
for l in srv: 
    print(l[l.index('[SRV]')+6:][:170])
