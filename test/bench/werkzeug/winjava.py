# winjava.py : holt das Windows-Java, das der Minecraft Launcher selbst benutzt, nach winrt/java und prüft jede Datei gegen Mojangs Prüfsumme
import json,os,subprocess,hashlib,sys
from concurrent.futures import ThreadPoolExecutor
S='@ABLAGE@'; get=lambda u: subprocess.check_output(['curl','-sSf','-m','60',u])
teil=sys.argv[1] if len(sys.argv)>1 else 'java-runtime-epsilon'; ziel=f'{S}/winrt/'+(sys.argv[2] if len(sys.argv)>2 else 'java')
a=json.loads(get('https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json'))['windows-x64']
print({k:(v[0]['version']['name'] if v else None) for k,v in a.items()}); m=json.loads(get(a[teil][0]['manifest']['url']))['files']; n=[]
def hol(x):
    p,f=x; q=f'{ziel}/{p}'; r=f['downloads']['raw']; os.makedirs(os.path.dirname(q),exist_ok=True)
    if not(os.path.exists(q) and hashlib.sha1(open(q,'rb').read()).hexdigest()==r['sha1']):
        subprocess.check_call(['curl','-sSf','--retry','3','-m','120','-o',q,r['url']]); assert hashlib.sha1(open(q,'rb').read()).hexdigest()==r['sha1'],p
    return r['size']
d=[x for x in m.items() if x[1]['type']=='file']
with ThreadPoolExecutor(12) as e: print(len(d),'Dateien',sum(e.map(hol,d))//1000000,'MB')
