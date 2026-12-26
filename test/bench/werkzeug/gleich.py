#!/usr/bin/env python3
# gleich.py <alt> <neu> : dieselben Kämpfe, wie oft genau wie gewünscht, und welche sich ändern
import re,sys,glob,os
S='@ABLAGE@'
def lies(n):
    p=f'{S}/bench/{n}.log'; ds=[p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
    E={};Z={}
    for f in ds:
        for l in open(f,encoding='utf-8',errors='replace'):
            i=l.find('ERGEBNIS ')
            if i>=0:
                q=l[i+9:].strip().split('|')
                if len(q)>21 and q[14]=='lief': E[q[0]]=q
            i=l.find('ZEITEN ')
            if i>=0: a,z=l[i+7:].strip().split('|'); Z[a]=z.split()
    r={}
    for a,q in E.items():
        z=Z.get(a,[]); s=[int(re.sub(r'\D','',x)) for x in z if x[0]=='S']; pops=[int(re.sub(r'\D','',x)) for x in z if x[-1] in 'PT']
        luft=[b for b in s if pops and b>pops[0] and (len(pops)<3 or b<pops[2])]
        r[a]=(bool(luft) and len(pops)>=3 and int(q[20])<=2 and int(q[19])==3, pops[2] if len(pops)>=3 else None, int(q[20]), ' '.join(z))
    return r
a,b=lies(sys.argv[1]),lies(sys.argv[2]); k=sorted(set(a)&set(b),key=int)
print(f'{len(k)} gleiche Kämpfe: {sys.argv[1]} {sum(a[x][0] for x in k)}, {sys.argv[2]} {sum(b[x][0] for x in k)}')
print('nur alt gut:',', '.join(x for x in k if a[x][0] and not b[x][0])); print('nur neu gut:',', '.join(x for x in k if b[x][0] and not a[x][0])); print('beide nicht:',', '.join(x for x in k if not b[x][0] and not a[x][0]))
t=[(b[x][1]-a[x][1]) for x in k if a[x][1] and b[x][1]]
if t: print('Pop 3 im Schnitt',round(sum(t)/len(t),2),'Ticks anders, früher',sum(x<0 for x in t),'später',sum(x>0 for x in t))
