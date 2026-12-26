#!/usr/bin/env python3
# immer.py <alt,alt> <neu,neu> : Kämpfe, die in allen alten Läufen genau waren und in allen neuen nicht (und umgekehrt)
import re,sys,subprocess
S='@ABLAGE@/'
def bad(n):
    o=subprocess.run(['python3',S+'tools/form.py',n,'-v'],capture_output=True,text=True).stdout
    return {l.split()[0]:' '.join(l.split()[1:]) for l in o.splitlines() if re.match(r'   \d',l)}
A=[bad(n) for n in sys.argv[1].split(',')]; B=[bad(n) for n in sys.argv[2].split(',')]
def nur(x,y,t):
    k=set.intersection(*[set(b) for b in y])-set.union(*[set(a) for a in x])
    print(t,len(k))
    for i in sorted(k,key=int): print('  ',i,'|',' || '.join(b[i][-75:] for b in y))
nur(A,B,'nur neu nicht genau'); nur(B,A,'nur alt nicht genau')
