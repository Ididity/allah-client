#!/usr/bin/env python3
# start.py : Prüft den fertigen Client auf einem echten Server. Adresse, Namen und Ablauf kommen aus dem Auslöser (client_payload).
# Alles, was etwas über den Server verrät, landet nur im Ordner aus/ und wird verschlüsselt abgelegt.
import glob,json,os,re,shutil,socket,struct,subprocess,sys,time,urllib.request
from concurrent.futures import ThreadPoolExecutor
W=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..')); AUS=W+'/aus'; os.makedirs(AUS,exist_ok=True)
A=json.load(open(os.environ['GITHUB_EVENT_PATH'])).get('client_payload',{})
A.update(A.pop('plan',{})) # GitHub lässt nur zehn Angaben nebeneinander zu
for k in ('server','ich','gegner','wort'):
    if A.get(k): print(f'::add-mask::{A[k]}')
def notiz(*a):
    with open(AUS+'/notiz.txt','a') as f: print(time.strftime('%H:%M:%S'),*a,file=f)
def varint(n):
    n&=0xffffffff; b=b''
    while True:
        x=n&127; n>>=7
        b+=bytes([x|(128 if n else 0)])
        if not n: return b
def ziel(server):
    """Name und Port. Manche Anbieter verraten den Port nur über den SRV-Eintrag."""
    if ':' in server: h,p=server.rsplit(':',1); return h,int(p)
    r=subprocess.run(['dig','+short','SRV','_minecraft._tcp.'+server],capture_output=True,text=True,timeout=20).stdout.split()
    return (r[3].rstrip('.'),int(r[2])) if len(r)>=4 else (server,25565)
def frage(server):
    h,p=ziel(server); t=time.time(); s=socket.create_connection((h,p),timeout=10); s.settimeout(10); weg=time.time()-t
    n=server.split(':')[0].encode(); d=b'\0'+varint(776)+varint(len(n))+n+struct.pack('>H',p)+b'\1'
    s.sendall(varint(len(d))+d+b'\1\0'); f=s.makefile('rb')
    def lies():
        n=i=0
        while True:
            b=f.read(1)[0]; n|=(b&127)<<i; i+=7
            if b<128: return n
    lies(); lies(); j=json.loads(f.read(lies())); s.close(); return h,p,weg*1000,j
V='26.2'; LADER='0.20.1'; API='0.161.2+26.2'; D=os.path.expanduser('~/fern-spiel')
def hole(url,ziel=None):
    if ziel is None:
        with urllib.request.urlopen(url,timeout=60) as r: return r.read()
    if not os.path.exists(ziel):
        os.makedirs(os.path.dirname(ziel),exist_ok=True); b=hole(url); open(ziel+'.teil','wb').write(b); os.replace(ziel+'.teil',ziel)
    return ziel
def spiel():
    m=json.loads(hole('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
    j=json.loads(hole(next(v['url'] for v in m['versions'] if v['id']==V))); los=[(j['downloads']['client']['url'],D+'/client.jar')]
    for l in j['libraries']:
        r=l.get('rules'); a=l.get('downloads',{}).get('artifact')
        if a and (not r or any(x['action']=='allow' and x.get('os',{}).get('name','linux')=='linux' for x in r)) and 'arm64' not in a['path'] and 'aarch' not in a['path']: los.append((a['url'],D+'/libs/'+a['path']))
    f=json.loads(hole(f'https://meta.fabricmc.net/v2/versions/loader/{V}/{LADER}/profile/json')); neu=[]
    for l in f['libraries']:
        g,a,b=l['name'].split(':')[:3]; w=f"{g.replace('.','/')}/{a}/{b}/{a}-{b}.jar"; neu.append((l['url'].rstrip('/')+'/'+w,D+'/lader/'+w))
    api=('https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/%s/fabric-api-%s.jar'%(API,API),D+'/fabric-api.jar')
    with ThreadPoolExecutor(12) as p: list(p.map(lambda x:hole(*x),los+neu+[api]))
    libs=[z for _,z in los[1:] if not re.match(r'asm(-\w+)?-\d',os.path.basename(z))]
    return [z for _,z in neu]+libs+[los[0][1]],f['mainClass'],j['assetIndex']['id']
def pruefmod(cp,mod):
    k=D+'/klassen'; shutil.rmtree(k,ignore_errors=True); shutil.copytree(W+'/test/fern/res',k); q=glob.glob(W+'/test/fern/src/**/*.java',recursive=True)
    subprocess.run([JAVA+'javac','-nowarn','-proc:none','-encoding','UTF-8','-d',k,'-cp',':'.join(cp+[mod]),*q],check=True); subprocess.run([JAVA+'jar','cf',D+'/fern.jar','-C',k,'.'],check=True)
JAVA=os.environ.get('JAVA_HOME','')+'/bin/' if os.environ.get('JAVA_HOME') else ''
OPT='skipMultiplayerWarning:true\njoinedFirstServer:true\nonboardAccessibility:false\ntutorialStep:none\nsoundCategory_master:0.0\ngraphicsPreset:"custom"\nrenderDistance:4\nsimulationDistance:5\nmaxFps:%d\nenableVsync:false\nparticles:2\nmipmapLevels:0\npauseOnLostFocus:false\nrenderClouds:"false"\nao:false\nentityShadows:false\ninactivityFpsLimit:"minimized"\nlang:en_us\n'
def start(cp,haupt,ai,wer,gegner,angriff,mod,nr):
    d=f'{D}/{nr}'; shutil.rmtree(d,ignore_errors=True)
    for x in ('mods','assets/indexes','natives'): os.makedirs(f'{d}/{x}')
    open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}'); open(d+'/options.txt','w').write(OPT%(A.get('bilder',260) if angriff else A.get('bilder2',60)))
    for m in [D+'/fabric-api.jar',D+'/fern.jar']+([mod] if angriff else []): shutil.copy(m,d+'/mods/')
    disp=f':{70+nr}'; X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x720x24'],stderr=subprocess.DEVNULL); time.sleep(1)
    e=dict(os.environ,DISPLAY=disp,LIBGL_ALWAYS_SOFTWARE='1',SDL_AUDIODRIVER='dummy',SDL_VIDEO_X11_FORCE_EGL='1',SDL_VIDEO_FORCE_EGL='1'); [e.pop(k,None) for k in ('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS')]
    if not angriff: e['LP_NUM_THREADS']='1'
    p=dict(ich=wer,gegner=gegner,server=A['server'],wort=A.get('wort',''),angriff=str(angriff).lower(),triple=A.get('triple',6),sprung=A.get('sprung',4),zeichen=D+'/huepf',ping=A.get('ping',0),wackeln=A.get('wackeln',0),nein=A.get('nein',0),spaet=A.get('spaet',0) if angriff else 0,leeren=str(A.get('leeren',False)).lower(),dtap=A.get('dtap',4),fullbox=A.get('fullbox',4),kanten=A.get('kanten',0),welt=A.get('welt',0),nur=A.get('nur',''),reste=A.get('reste',''),von=A.get('von',1),mensch=str(bool(A.get('mensch'))).lower(),pakete=str(bool(A.get('pakete'))).lower())
    c=[JAVA+'java','-Xmx2200M' if angriff else '-Xmx1500M',*[f'-Dfern.{k}={w}' for k,w in p.items()],'-Dmethodclient.ttaptrace=true','-Dmethodclient.ttapdebug=true','-Dmethodclient.spur=true',f'-Dorg.lwjgl.system.SharedLibraryExtractPath={d}/natives','--enable-native-access=ALL-UNNAMED','-cp',':'.join(cp),haupt,
       '--username',wer,'--version',V,'--gameDir',d,'--assetsDir',d+'/assets','--assetIndex',ai,'--uuid','0'*32,'--accessToken','0','--width','640' if angriff else '320','--height','360' if angriff else '240']
    return subprocess.Popen(c,cwd=d,env=e,stdout=open(f"{AUS}/{'ich' if angriff else 'gegner'}.log",'w'),stderr=subprocess.STDOUT),X,e
def neuer():
    """Noch nicht veröffentlichter Stand: eine Datei auf dem eigenen Rechner oder auf einem anderen Zweig dieses Projekts."""
    if A.get('datei'): return A['datei']
    if A.get('zweig'): return hole(f"https://raw.githubusercontent.com/{os.environ['GITHUB_REPOSITORY']}/{A['zweig']}/method-client-test+{V}.jar",f"{D}/{A['zweig']}/method-client-test+{V}.jar")
def kampf():
    t=time.time(); cp,haupt,ai=spiel(); mod=neuer() or sorted(glob.glob(f'{W}/dist/mods/method-client-*+{V}.jar'))[-1]; pruefmod(cp,mod); notiz('bereit nach',round(time.time()-t),'s',os.path.basename(mod))
    if os.path.exists(D+'/huepf'): os.remove(D+'/huepf')
    laeuft=[start(cp,haupt,ai,A['ich'],A['gegner'],True,mod,1),*([] if A.get('mensch') and not A.get('beide') else [start(cp,haupt,ai,A['gegner'],A['ich'],False,mod,2)])]; ende=time.time()+int(A.get('zeit',720)); bild=0
    while time.time()<ende and laeuft[0][0].poll() is None:
        time.sleep(1)
        if time.time()-t>30+25*bild and bild<20: bild+=1; [subprocess.run(['import','-window','root',f'{AUS}/bild-{bild}-{i+1}.jpg'],env=l[2],stderr=subprocess.DEVNULL) for i,l in enumerate(laeuft)]
    time.sleep(8)
    for p,X,_ in laeuft:
        p.poll() is None and p.kill(); p.wait(); X.kill()
def main():
    for _ in range(int(A.get('warten',1))):
        try:
            h,p,weg,j=frage(A['server']); j.pop('favicon',None); notiz('Server',h,p,f'{weg:.0f} ms',json.dumps(j,ensure_ascii=False)[:1500])
            # Ist er noch aus, antwortet nur der Warteraum vom Anbieter: abwarten, bis er oben ist
            if j.get('version',{}).get('protocol',0)<0 or 'offline' in json.dumps(j.get('version',{})).lower(): notiz('Der Server ist noch aus'); time.sleep(10); continue
            break
        except Exception as x: notiz('Server antwortet nicht:',repr(x)[:300]); time.sleep(10)
    else: return
    if A.get('was')=='kampf': kampf()
if __name__=='__main__': main(); print('fertig')
