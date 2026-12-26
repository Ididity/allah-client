#!/usr/bin/env python3
# eigen.py <lauf…> : Wie gut sagt der Plan voraus, wo ICH in 1, 2, 3, 5, 8 Ticks stehe? Fehler in cm (waagerecht), nur solange nichts gesprengt wird
import re,sys,math
S='@ABLAGE@/bench/'
K=[1,2,3,5,8]
def q(l,p): l=sorted(l); return l[min(len(l)-1,int(len(l)*p))] if l else 0
for n in sys.argv[1:]:
    E={k:[] for k in K}; stand=[0,0]
    pos={};pre={};ev=set()
    def zu():
        for t in pre:
            for k in K:
                if k in pre[t] and t+k in pos and not any(u in ev for u in range(t,t+k)):
                    a=pre[t][k];b=pos[t+k];E[k].append(100*math.hypot(a[0]-b[0],a[1]-b[1]))
                    if k==1:
                        d=math.hypot(a[0]-pos[t][0],a[1]-pos[t][1]); r=math.hypot(b[0]-pos[t][0],b[1]-pos[t][1])
                        if d>0.03 and r<0.005: stand[0]+=1
                        stand[1]+=1
    for l in open(S+n+'.log',errors='replace'):
        m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
        if m:
            t=int(m.group(1));x=m.group(2)
            if x.startswith('Spur ich '):
                p=x[9:].split(' v ')[0].split(); pos[t]=(float(p[0]),float(p[2])); pre[t]={}
                e=x.split(' er ')[0]
                for z in re.finditer(r'\|(\d+) (-?[\d.]+) (-?[\d.]+) (-?[\d.]+)',e): pre[t][int(z.group(1))]=(float(z.group(2)),float(z.group(4)))
            elif 'gesprengt' in x or 'Schlag in der Luft' in x or 'Perle' in x or 'Start nach' in x: ev.add(t)
        if 'ERGEBNIS ' in l:
            zu(); pos={};pre={};ev=set()
    print(n,'| Fehler in cm Mitte/90%%/99%%: %s | wollte gehen, stand aber: %.1f %%'%('  '.join('%d: %.0f/%.0f/%.0f'%(k,q(E[k],.5),q(E[k],.9),q(E[k],.99)) for k in K),100*stand[0]/max(1,stand[1])))
