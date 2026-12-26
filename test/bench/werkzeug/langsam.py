#!/usr/bin/env python3
# langsam.py <grenze> <lauf> [vergleichsläufe…] : Kämpfe, in denen Pop 3 später als grenze kommt, daneben dieselben Kämpfe aus den anderen Läufen
import re,sys,glob,os
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
def lade(n):
    E={};Z={}
    for f in dateien(n):
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                p=l[i+9:].strip().split('|')
                if len(p)>21 and p[14]=='lief': E[int(p[0])]=p
            i=l.find('ZEITEN ')
            if i>=0:
                a,z=l[i+7:].strip().split('|'); Z[int(a)]=z.split()
    return E,Z
def pop(z,k):
    q=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
    return q[k] if len(q)>k else 999
g=int(sys.argv[1]); L=[(n,)+lade(n) for n in sys.argv[2:]]
for n,E,Z in L:
    d=[sorted(pop(Z.get(i,[]),k) for i in E) for k in range(3)]
    m=len(E)
    print(f'{n}: '+', '.join(f'Pop {k+1}: '+'/'.join(str(d[k][int(q*(m-1))]) for q in (.1,.25,.5,.75,.9,1)) for k in range(3))+f'  | Pop 3 über {g}: {sum(1 for x in d[2] if x>g)}')
n,E,Z=L[0]
for i in sorted(E):
    if pop(Z.get(i,[]),2)>g:
        print(i,E[i][12],'Abstand',E[i][8],'Leben',E[i][5] if len(E[i][5])<6 else '')
        for m,F,Y in L: print('    ',m.ljust(8),'Obi',F[i][20] if i in F else '-','|',' '.join(Y.get(i,['?'])))
