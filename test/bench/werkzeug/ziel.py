# ziel.py <laeufe...>: Wie weit bin ich vom Ziel weg? stehend/bewegt auf normalem Boden und an Kanten, Ecken, Loechern
import sys,collections
sys.path.insert(0,'@ABLAGE@/tools')
from benchsum import load
D='@ABLAGE@/bench/'
NORMAL={'flach','Obsidian liegt da','Decke','Stufe hoch','Wand','Hügel und Dellen','er höher oder tiefer'}
q={}
for f in sys.argv[1:]:
    if f!='-v': 
        for i,r in load(D+f+'.log').items():
            if r['start']=='lief': q[(f,i)]=r
def z(l):
    n=len(l) or 1; c=lambda k:sum(r['pops']>=k for r in l)
    return 'n=%4d  3 Pops %5.1f %%  2+ %5.1f %%  1+ %5.1f %%'%(len(l),100*c(3)/n,100*c(2)/n,100*c(1)/n)
a=list(q.values())
print('alles                        ',z(a))
for name,w in (('normaler Boden',lambda r:r['land'] in NORMAL),('Kanten, Ecken, Löcher',lambda r:r['land'] not in NORMAL)):
    b=[r for r in a if w(r)]
    print('%-29s %s'%(name,z(b)))
    print('   %-26s %s'%('steht',z([r for r in b if r['bewegung']=='steht'])))
    print('   %-26s %s'%('bewegt sich',z([r for r in b if r['bewegung']!='steht'])))
    g=collections.defaultdict(list)
    for r in b: g[r['bewegung']].append(r)
    for k,l in sorted(g.items(),key=lambda x:-len(x[1])):
        if k!='steht': print('      %-23s %s'%(k,z(l)))
if '-v' in sys.argv:
    print('Fehlt auf normalem Boden, bewegt:',[ (i,r['bewegung'],r['land'],r['pops'],r['art'],r['schwer']) for (f,i),r in sorted(q.items(),key=lambda x:x[0][1]) if r['pops']<3 and r['land'] in NORMAL and r['bewegung']!='steht'])
