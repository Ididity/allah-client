# weg_methoden.py <Datei> <Klasse> [-n] name name(... : entfernt Methoden samt Kommentar aus einer Klasse. Ohne Namen: zeigt private Dinge, die niemand mehr benutzt.
import re,sys
p,cls=sys.argv[1:3]; names=sys.argv[3:]
L=open(p).read().split('\n')
def klasse():
    a=next(i for i,l in enumerate(L) if re.search(r'\bclass '+cls+r'\b',l)); ind=len(L[a])-len(L[a].lstrip())
    b=next(i for i in range(a+1,len(L)) if L[i]==' '*ind+'}')
    return a,b,ind
def ende(i,ind):
    if L[i].rstrip().endswith(';') : return i
    j=i
    while not L[j].rstrip().endswith('{') and not L[j].rstrip().endswith(';'): j+=1
    if L[j].rstrip().endswith(';'): return j
    k=j+1
    while L[k]!=' '*ind+'}' and L[k]!=' '*ind+'};': k+=1
    return k
def raus(name):
    a,b,ind=klasse(); q=ind+3; n=0
    i=a+1
    while i<b:
        l=L[i]
        if len(l)-len(l.lstrip())==q and re.match(r'(private|public|protected|static|final|record)\b',l.strip()) and re.search(r'(?<![\w.])'+re.escape(name)+r'(\(| =|;)',l) and not re.match(r'.*\b'+re.escape(name)+r'\b.*',l.split('=')[1] if '=' in l and name+' =' not in l else ''):
            e=ende(i,q); s=i
            while L[s-1].strip().startswith(('/**','*','//','@')) : s-=1
            if L[e+1].strip()=='' : e+=1
            del L[s:e+1]; b-=e+1-s; n+=1; continue
        i+=1
    print(name,n,'entfernt')
for x in names: raus(x)
open(p,'w').write('\n'.join(L))
a,b,ind=klasse(); q=ind+3
body='\n'.join(L[a:b+1]); all_='\n'.join(L)
for i in range(a+1,b):
    l=L[i]
    if len(l)-len(l.lstrip())==q:
        m=re.match(r'\s*private (?:static )?(?:final )?(?:record )?[\w.<>\[\], ]*?\b(\w+)(\(| =|;)',l)
        if m:
            c=len(re.findall(r'\b'+m[1]+r'\b',body))
            if c<2: print('unbenutzt',i+1,l.strip()[:110])
            elif m[2]!='(' and not re.search(r'(?<!\w)'+m[1]+r'\b(?!\s*=[^=])(?!\s*=$)',re.sub(re.escape(l),'',body)): print('nur gesetzt',i+1,l.strip()[:110])
