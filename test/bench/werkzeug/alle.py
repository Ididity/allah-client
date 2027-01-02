# alle.py <Zahl> : Module mit mehr als <Zahl> Einstellungen, nach Datei
import re,sys,glob,os
lim=int(sys.argv[1])
for p in sorted(glob.glob('/home/user/allah-client/src/main/java/methodclient/modules/*.java')):
    s=open(p).read()
    for q in re.split(r'\n   public (?:abstract )?static (?:final )?class ',s)[1:]:
        m=re.search(r'super\("([^"]+)"',q)
        if not m: continue
        t=re.findall(r'(?:this\.)(header|num|bool|mode|list|bind|color|str|pick|action)\("([^"]+)"',q)
        n=[x for x in t if x[0]!='header']
        if len(n)>lim: print(os.path.basename(p)[:-5],re.match(r'\w+',q).group(0),'|',m.group(1),'|',len(n))
