import sys,re,collections
def load(f):
    r={}; cur=None; logs={}
    # Spiele laufen nacheinander im Log, darum passt die Reihenfolge
    for z in open(f,errors='replace'):
        if 'BENCH] START ' in z: cur=int(z.split('START ')[1].split('|')[0]); logs[cur]=[]
        elif 'Auto T-Tap]' in z and cur is not None: logs[cur].append(z.split('] ',1)[1].strip())
        elif 'ERGEBNIS' in z:
            p=z.split('ERGEBNIS ')[1].rstrip('\n').split('|'); q=dict(zip('id art ping meins ruest leben staerke schwer want winkel versatz bewegung land block start schlagtick abstand pops blasts used obs ticks ende treffer notiz'.split(),p)); q['id']=int(q['id']); q['pops']=int(q['pops']); q['used']=int(q['used']); q['blasts']=int(q['blasts']); q['log']=logs.get(q['id'],[]); r[q['id']]=q
    return r
def why(q):
    if q['start']!='lief': return 'nicht gestartet'
    a=[x for x in q['log'] if 'Abbruch' in x]
    if a: return re.sub(r'[\d.,]+','#',re.sub(r'^t\d+ ','',a[-1])).replace('Abbruch bei ','')
    f=[x for x in q['log'] if 'Fertig' in x]
    return 'fertig' if f else 'offen'
def block(name,r,key):
    g=collections.defaultdict(list)
    for q in r: g[key(q)].append(q)
    print(f'\n{name:26s}   n  3 Pops   2+ Pops  1 Pop  0 Pop  kein Start')
    for k,l in sorted(g.items(),key=lambda x:-len(x[1])):
        n=len(l); s=[q for q in l if q['start']=='lief']; c=lambda f:sum(1 for q in l if f(q))
        print(f"{str(k):26s} {n:4d}  {c(lambda q:q['pops']>=3)*100//n:4d}%  {c(lambda q:q['pops']>=2)*100//n:4d}%    {c(lambda q:q['pops']==1)*100//n:3d}%   {c(lambda q:q['pops']==0 and q['start']=='lief')*100//n:3d}%   {c(lambda q:q['start']!='lief')*100//n:3d}%")
if __name__=='__main__':
    r=load(sys.argv[1]); l=list(r.values()); 
    block('Alle',l,lambda q:'alle'); block('Gegner',l,lambda q:q['art']); block('Ping Gegner',[q for q in l if q['art']=='Mensch'],lambda q:q['ping'].rstrip('s')); block('Mein Ping',l,lambda q:q['meins'])
    block('Rüstung',l,lambda q:q['ruest']); block('Bewegung',l,lambda q:q['bewegung']); block('Gelände',l,lambda q:q['land']); block('Stärke',l,lambda q:q['staerke']); block('Schwierigkeit',l,lambda q:q['schwer']); block('Boden',l,lambda q:q['block'])
    c=collections.Counter((q['pops'],why(q)) for q in l if q['pops']<3)
    print('\nWarum nicht 3 Pops:'); 
    for (p,w),n in c.most_common(28): print(f'{n:4d}  Pops {p}: {w[:130]}')
