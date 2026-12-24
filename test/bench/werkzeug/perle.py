"""perle.py <lauf...> [-v]: was die Enderperlen gebracht haben, und bei nicht geschafften Kämpfen, warum keine flog"""
import sys,glob,collections,re,os
B='@ABLAGE@/'
sys.path.insert(0,B+'tools')
from benchsum import load
v='-v' in sys.argv
for lauf in [a for a in sys.argv[1:] if a!='-v']:
    fs=[B+'bench/'+lauf+'.log'] if os.path.exists(B+'bench/'+lauf+'.log') else glob.glob(B+'run/bench-'+lauf+'-*/out.log')
    r={}
    for f in fs: r.update(load(f))
    c=collections.Counter(); n=collections.Counter()
    for i,q in sorted(r.items()):
        if q['start']!='lief': continue
        w=sum('Enderperle hinterher' in x for x in q['log']); n[q['pops']]+=1; c['Kämpfe mit Perle' if w else 'ohne Perle']+=1
        if w and q['pops']>=3: c['mit Perle voll']+=1
        c['Perlen']+=w; c['nicht angekommen']+=sum('Perle kam nicht' in x for x in q['log'])
        if v and q['pops']<3:
            print('==',i,'Pops',q['pops'],q['art'],q['ping'],'ich',q['meins'],q['schwer'],q['bewegung'],q['land'],q['treffer'][:90])
            k0=''; m=0
            for x in q['log']:
                if 'erle' in x or 'Totem' in x or 'Abbruch' in x or 'schlage neu' in x:
                    if re.match(r't\d+ Perle \d+ bei',x): continue
                    k=re.sub(r'[\d.-]+','#',x)[:45]; m=m+1 if k==k0 else 0; k0=k
                    if m<3: print('  ',x[:230])
    print(lauf,'Pops',sorted(n.items()),dict(c))
