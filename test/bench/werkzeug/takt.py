# takt.py <lauf> : Rechenzeit pro Tick im T-Tap, insgesamt und je Tick nach dem Start
import re,glob,sys
S='@ABLAGE@'
for run in sys.argv[1:]:
    v=[];by={};plan=[]
    for path in glob.glob(f'{S}/run/bench-{run}-*/out.log') or glob.glob(f'{S}/bench/{run}.log'):
        last=None;k=0
        for line in open(path,errors='replace'):
            m=re.search(r't(\d+) Rechenzeit ([0-9.]+) ms',line)
            if m:
                t=int(m[1])
                if last is None or t<last or t-last>12: k=0
                last=t; by.setdefault(min(k,14),[]).append(float(m[2])); k+=1; v.append(float(m[2]))
            m=re.search(r'Schutz \S+ ([0-9.]+) ms Wert',line)
            if m: plan.append(float(m[1]))
    v.sort();plan.sort()
    q=lambda l,p:l[min(len(l)-1,int(len(l)*p))]
    if plan: print(run,'Plan allein ',len(plan),'Mitte %.1f 90%% %.1f 99%% %.1f längster %.1f'%(q(plan,.5),q(plan,.9),q(plan,.99),plan[-1]))
    if v:
        print(run,'ganzer Tick ',len(v),'Mitte %.1f 90%% %.1f 99%% %.1f längster %.1f'%(q(v,.5),q(v,.9),q(v,.99),v[-1]))
        print('  '+' | '.join('%d: %.0f/%.0f'%(k,q(sorted(by[k]),.5),q(sorted(by[k]),.9)) for k in sorted(by)))
