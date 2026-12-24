import sys,re,collections
# slam.py <lauf> : wie oft Axt und Streitkolben sitzen, nach Gruppen
rows=[]
import glob
for n in sys.argv[1:2]:
    for f in glob.glob(f'/tmp/claude-0/s/299574093942/scratchpad/bench/{n}.log')+glob.glob(f'/tmp/claude-0/s/299574093942/scratchpad/run/bench-{n}-*/out.log'):
        for l in open(f,errors='replace'):
            m=re.search(r'\[BENCH\] SLAM (\d+\|.*)',l)
            if m: rows.append(m.group(1).split('|'))
seen={}
for r in rows: seen[int(r[0])]=r
rows=list(seen.values())
print(len(rows),'Runden, ok',sum(r[11]=='ok' for r in rows))
def group(name,f):
    d=collections.defaultdict(list)
    for r in rows: d[f(r)].append(r[11]=='ok')
    print(name+': '+' | '.join(f'{k} {100*sum(v)//len(v)}% ({len(v)})' for k,v in sorted(d.items(),key=lambda x:-sum(x[1])/len(x[1]))))
group('Art',lambda r:r[1]); group('sein Ping',lambda r:r[2]); group('mein Ping',lambda r:r[3]); group('Schild',lambda r:r[4]); group('Bewegung',lambda r:r[5])
group('Hoehe',lambda r:'<6' if float(r[6])<6 else '6-12' if float(r[6])<12 else '12-20' if float(r[6])<20 else '20+'); group('neben ihm',lambda r:'<1' if float(r[7])<1 else '1-2' if float(r[7])<2 else '2+'); group('Hand',lambda r:r[8]); group('Zauber',lambda r:r[9])
group('Ergebnis',lambda r:r[11])
bad=[r for r in rows if r[11]!='ok']
for r in bad[:int(sys.argv[2]) if len(sys.argv)>2 else 15]: print('|'.join(r)[:210])
