#!/usr/bin/env python3
# dritter.py <läufe…> : Stand drei Ticks nach dem Schlag schon ein ganzer Plan? Und wie viele Pops wurden es im ersten Anlauf, je nachdem wie viele Crystals der Plan da hatte
import re,sys,glob,os,collections
S='@ABLAGE@'
def dateien(n):
    p=f'{S}/bench/{n}.log'
    return [p] if os.path.exists(p) and os.path.getsize(p)>0 else sorted(glob.glob(f'{S}/run/bench-{n}-*/out.log'))
for n in sys.argv[1:]:
    R=collections.defaultdict(collections.Counter); neu=collections.Counter(); wie=collections.Counter()
    for f in dateien(n):
        cur=None
        for l in open(f,encoding='utf-8',errors='replace'):
            if 'BENCH] START ' in l: cur={'t0':None,'k':None,'pops':0,'neu':False,'hit':False}; continue
            if cur is None: continue
            m=re.search(r'\[Auto T-Tap\] t(\d+) (.*)',l)
            if m:
                t=int(m.group(1)); x=m.group(2)
                if cur['t0'] is None and (x.startswith('Start nach') or x.startswith('Schlag mit')): cur['t0']=t
                elif cur['t0'] is not None and not cur['neu']:
                    if x.startswith('Schlag mit') or 'laufe noch einmal ran' in x or 'schlage noch einmal mit Sprint' in x:
                        cur['neu']=True; cur['warum']=x[:28]
                    if t==cur['t0']+3 and x.startswith('Ziel 3'):
                        cur['k']=len(re.findall(r' c-?\d+ @',x)); cur['hit']='Schlag@' in x
                    if x.startswith('Totem ') and 'geplatzt' in x: cur['pops']+=1
            if 'BENCH] ERGEBNIS ' in l:
                if cur['k'] is not None:
                    a=(cur['k'],cur['hit'])
                    if cur['neu'] and cur['pops']==0: neu[a]+=1; wie[(a,cur.get('warum'))]+=1
                    else: R[a][min(3,cur['pops'])]+=1
                cur=None
    print(n)
    for a in sorted(set(R)|set(neu),reverse=True):
        c=R[a]; m=sum(c.values())
        print(f'   Plan mit {a[0]} Crystals {"und Schlag" if a[1] else "ohne Schlag"}: {m} Kämpfe weitergemacht, davon 3 Pops {c[3]}, 2 {c[2]}, 1 {c[1]}, 0 {c[0]}; neu angesetzt {neu[a]}')
