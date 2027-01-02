# win200.py : startet das Windows-Minecraft 26.4.1 mit dem Java vom Launcher unter Wine, öffnet die neue App und klickt dort auf Injizieren und Entfernen, wie ein Spieler. Vorher winjava.py
import json,os,subprocess,time,shutil,sys,glob,random
from concurrent.futures import ThreadPoolExecutor
S='@ABLAGE@'; v='26.4.1'; j=json.load(open(f'{S}/mc/{v}/version.json')); W=S+'/wine.sh'
cp=[];todo=[]
def ok(l):
    r=l.get('rules'); 
    if not r: return True
    a=False
    for x in r:
        if 'os' not in x or x['os'].get('name')=='windows': a=x['action']=='allow'
    return a
for l in j['libraries']:
    a=l.get('downloads',{}).get('artifact')
    if ok(l) and a and 'arm64' not in a['path'] and 'x86' not in a['path'].split('natives')[-1]:
        p=f'{S}/winlibs/{a["path"]}'; cp.append(p)
        if not os.path.exists(p): os.makedirs(os.path.dirname(p),exist_ok=True); todo.append((p,a['url']))
with ThreadPoolExecutor(12) as e: list(e.map(lambda t: subprocess.check_call(['curl','-sSfo',*t]),todo))
z=lambda p:'Z:'+p.replace('/','\\')
# Wine stürzt hier beim Abfragen der Netzwerkkarten ab, das macht Javas eigener Zufallsgenerator. Darum zuerst der von Windows
open('/root/wtest/sec','w').write(''.join(f'security.provider.{i+1}={x}\n' for i,x in enumerate('SunMSCAPI SUN SunRsaSign SunEC SunJSSE SunJCE SunJGSS SunSASL XMLDSig JdkLDAP JdkSASL SunPCSC SunPKCS11'.split()))+'securerandom.strongAlgorithms=Windows-PRNG:SunMSCAPI\n')
d='/root/wtest/game'; shutil.rmtree(d,ignore_errors=True); os.makedirs(d+'/assets/indexes'); os.makedirs(d+'/natives'); ai=j['assetIndex']['id']
open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}'); shutil.copytree(f'{S}/run/{v}/saves/New World',d+'/saves/welt'); shutil.copy(f'{S}/run/{v}/options.txt',d); sys.path.insert(0,S+'/tools'); from friedlich import friedlich; friedlich(d+'/saves/welt')
cp.append(f'{S}/mc/{v}/client.jar')
disp=':'+str(random.randint(1000,1900)); 
if os.environ.get('NUR')=='laden': print(len(cp),'Teile, neu geladen',len(todo)); sys.exit()
X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x720x24','+extension','GLX'],stderr=subprocess.DEVNULL); time.sleep(1)
e=dict(os.environ,DISPLAY=disp)
log=open(d+'/out.log','w')
g=subprocess.Popen([W,f'{S}/winrt/java/bin/javaw.exe','-Xmx2200M','-Djava.security.properties='+z('/root/wtest/sec'),'-Dio.netty.machineId=00:11:22:33:44:55:66:77','-Dio.netty.processId=77','--enable-native-access=ALL-UNNAMED','-cp',';'.join(z(p) for p in cp),'net.minecraft.client.main.Main','--username','Test','--version',v,'--gameDir',z(d),'--assetsDir',z(d+'/assets'),'--assetIndex',ai,'--uuid','0'*32,'--accessToken','0','--quickPlaySingleplayer','welt'],env=e,stdout=log,stderr=subprocess.STDOUT,cwd=d)
t=time.time(); say=lambda *a: print(f'{time.time()-t:5.1f}s',*a,flush=True)
def exe(*a):
    r=subprocess.run([W,'/home/user/allah-client/dist/MethodInjector.exe',*a],env=e,capture_output=True,text=True,timeout=90); say(a,'->',(r.stdout+r.stderr).strip()[-700:]); return r.stdout
try:
    while time.time()-t<float(os.environ.get('W','90')) and g.poll() is None and 'joined the game' not in open(d+'/out.log',errors='replace').read(): time.sleep(1)
    say('Welt' if 'joined the game' in open(d+'/out.log',errors='replace').read() else 'keine Welt', g.poll()); time.sleep(6)
    subprocess.run(['import','-window','root',S+'/win1.png'],env=e)
    def x(*a): subprocess.run(['xdotool',*map(str,a)],env=e)
    def shot(n): subprocess.run(['import','-window','root',f'{S}/ui/w-{n}.png'],env=e)
    shutil.rmtree('/root/wtest/p/drive_c/users/root/.method-client',ignore_errors=True)
    a=subprocess.Popen([W,'/home/user/allah-client/dist/MethodInjector.exe'],env=e); time.sleep(float(os.environ.get('A','12'))); shot(1)
    def click():
        x('mousemove',os.environ.get('XK','900'),os.environ.get('YK','341')); time.sleep(.5); x('mousedown',1); time.sleep(.15); x('mouseup',1)
    click(); time.sleep(1); shot(2); time.sleep(14); shot(3); exe('-list'); click(); time.sleep(8); shot(4); exe('-list'); a.kill()
    say('läuft noch' if g.poll() is None else 'WEG')
finally:
    subprocess.run([W,'wineboot','-k'],env=e,timeout=20); X.kill()
