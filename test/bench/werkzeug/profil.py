# profil.py <datei.jfr> [zeit|muell] [tiefe] : wo auf dem Zeichen-Thread Zeit bzw. Müll entstehen, nach eigenen Klassen
import subprocess,sys,re,collections,os
f=sys.argv[1]; art=sys.argv[2] if len(sys.argv)>2 else 'zeit'; top=int(sys.argv[3]) if len(sys.argv)>3 else 30
ev='jdk.ExecutionSample' if art=='zeit' else 'jdk.ObjectAllocationSample'
e=dict(os.environ); e.pop('JAVA_TOOL_OPTIONS',None); e.pop('_JAVA_OPTIONS',None)
t=subprocess.run(['/usr/lib/jvm/java-25-openjdk-amd64/bin/jfr','print','--stack-depth','64','--events',ev,f],capture_output=True,text=True,env=e).stdout
tot=0; own=collections.Counter(); mod=collections.Counter(); site=collections.Counter(); kls=collections.Counter(); rest=collections.Counter(); n=0
def num(x):
    m=re.match(r'([\d.,]+)\s*(bytes|kB|MB|GB)',x); return float(m[1].replace(',',''))*{'bytes':1/1024,'kB':1,'MB':1024,'GB':1048576}[m[2]] if m else 0
for b in t.split('\n}\n'):
    if ev not in b: continue
    m=re.search(r'(?:sampledThread|eventThread) = "([^"]*)"',b)
    if not m or m[1] not in ('Render thread','main'): continue
    if os.environ.get('NUR') and os.environ['NUR'] not in b: continue
    w=1.0
    if art!='zeit':
        g=re.search(r'weight = (.*)',b); w=num(g[1]) if g else 0
        if n==0 and not globals().get('los'):
            los=True; continue  # die erste Probe zählt alles seit dem Start des Threads
        k=re.search(r'objectClass = (\S+)',b); 
    fr=[x.strip() for x in re.findall(r'^\s{4,}(\S.*?line:\s*\d+)',b,re.M)]
    fr=[re.sub(r'\(.*?\)','()',x) for x in fr]
    tot+=w; n+=1
    a=[x for x in fr if x.startswith('methodclient.') ]
    if a:
        own[a[0]]+=w
        if art!='zeit' and k: kls[k[1]]+=w
        ms=[x for x in a if '.modules.' in x or '.gui.' in x or '.util.' in x]
        mod[re.sub(r'\.(lambda\$)?[^.]*\(\).*','',(ms or a)[-1] if False else (ms or a)[0])]+=w
        ext=[re.sub(r' line.*','',x) for x in a]
        for x in dict.fromkeys(ext): site[x]+=w
    else: rest[re.sub(r' line.*','',fr[0]) if fr else '?']+=w
s=sum(own.values()); u='Proben' if art=='zeit' else 'KB'
print(f'{art}: {n} Proben, gesamt {tot:.0f} {u}, davon mit eigenem Code {s:.0f} = {100*s/max(1e-9,tot):.1f} %')
for name,c in (('Klasse',mod),('Methode samt allem darunter',site),('genaue Zeile',own))+((('Art des Mülls',kls),) if art!='zeit' else ()):
    print('--',name)
    for k,v in c.most_common(top): print(f'{100*v/tot:6.2f} % {v:9.0f}  {k}')
