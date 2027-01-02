import json,sys,os,re,glob,subprocess,shutil,time,random
v,kind=sys.argv[1:3]
S='@ABLAGE@'; P='/home/user/allah-client'
d=f'{S}/live/{v}-{kind}'+os.environ.get('ZUSATZ',''); shutil.rmtree(d,ignore_errors=True)
for x in('mods','assets/indexes','natives','saves','shots'): os.makedirs(f'{d}/{x}')
j=json.load(open(f'{S}/mc/{v}/version.json')); ai=j['assetIndex']['id']; open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}')
shutil.copytree(f'{S}/run/{v}/saves/New World',d+'/saves/welt'); o=f'{S}/run/{v}/options.txt'
sys.path.insert(0,S+'/tools'); from friedlich import friedlich; os.environ.get('NORMAL') or friedlich(d+'/saves/welt')  # kampf stellt selbst auf schwer
if os.path.exists(o): shutil.copy(o,d)
if os.environ.get('KAMPF') and not os.environ.get('LANGSAM'):
    q=d+'/options.txt'; t=open(q).read() if os.path.exists(q) else ''; neu={'graphicsPreset':'"custom"','renderDistance':'2','simulationDistance':'5','maxFps':'260','enableVsync':'false','particles':'2','mipmapLevels':'0','pauseOnLostFocus':'false','renderClouds':'"false"','ao':'false','entityShadows':'false','inactivityFpsLimit':'"minimized"'}
    t='\n'.join(l for l in t.splitlines() if l.split(':')[0] not in neu)+'\n'+'\n'.join(f'{k}:{w}' for k,w in neu.items())+'\n'; open(q,'w').write(t)
libs=glob.glob(f'{S}/mc/{v}/libs/**/*.jar',recursive=True); cp=[]; main='net.minecraft.client.main.Main'
if kind=='fabric':
    shutil.copy(f'{S}/mc/{v}/fabric-api.jar',d+'/mods/'); main='net.fabricmc.loader.impl.launch.knot.KnotClient'
    lj=json.load(open(S+'/fl/loader.json'))
    for n in [l['name'] for s in('client','common') for l in lj['libraries'].get(s,[])]+['net.fabricmc:fabric-loader:0.20.1']+(['net.fabricmc:intermediary:'+v] if v[0]=='1' else []):
        a,b,c=n.split(':'); cp.append(f'{S}/fl/{b}-{c}.jar')
    libs=[x for x in libs if not re.match(r'asm(-\w+)?-\d',os.path.basename(x))]
cp+=libs+[f'{S}/mc/{v}/client.jar']
java='/usr/lib/jvm/java-'+('21' if v[0]=='1' else '25')+'-openjdk-amd64/bin/java'; J25='/usr/lib/jvm/java-25-openjdk-amd64/bin/java'
disp=':'+str(random.randint(200,900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x720x24'],stderr=subprocess.DEVNULL); time.sleep(1)
e=dict(os.environ,DISPLAY=disp,LIBGL_ALWAYS_SOFTWARE='1',SDL_AUDIODRIVER='dummy',SDL_VIDEO_X11_FORCE_EGL='1',SDL_VIDEO_FORCE_EGL='1'); e.pop('JAVA_TOOL_OPTIONS',None); e.pop('_JAVA_OPTIONS',None)
TD=os.environ.get('XD','').split()
cmd=[java,'-Xmx2200M',*TD,f'-Dorg.lwjgl.system.SharedLibraryExtractPath={d}/natives','--enable-native-access=ALL-UNNAMED','-cp',':'.join(cp),main,'--username','Test','--version',v,'--gameDir',d,'--assetsDir',d+'/assets','--assetIndex',ai,'--uuid','00000000000000000000000000000000','--accessToken','0','--width',os.environ.get('WH','1280x720').split('x')[0],'--height',os.environ.get('WH','1280x720').split('x')[1],'--quickPlaySingleplayer','welt']
log=f'{d}/out.log'; T0=time.time(); g=subprocess.Popen(cmd,cwd=d,stdout=open(log,'w'),stderr=subprocess.STDOUT,env=e)
n=0
def shot(s):
    global n; n+=1; subprocess.run(['import','-window','root',f'{d}/shots/{n}-{s}.png'],env=e)
def say(*a): print(f'{v}-{kind} {time.time()-T0:5.1f}s',*a,flush=True)
LO=os.environ.get('LO',P+'/live/out')
AG=f'{LO}/agent.jar'
def att(op): 
    t=time.time(); r=subprocess.run([java,'-cp',AG,'methodlive.Attach',op,str(g.pid),AG,f'{LO}'],env=e,capture_output=True,text=True,timeout=60); say(op,'->',r.stdout.strip(),r.stderr.strip()[-400:],f'({time.time()-t:.1f}s)'); return r.stdout
class Genug(Exception): pass
cls=f'{S}/livetest/{v}-{kind}/methodtest/LiveTest.class'
def test(ph): subprocess.run([J25,'-cp',f'{S}/livetest/ta.jar','TA',str(g.pid),f'{S}/livetest/ta.jar',f'{ph}|{cls}'],env=e,timeout=int(os.environ.get('KAMPFZEIT','90')))
try:
    while time.time()-T0<100 and 'joined the game' not in open(log).read() and g.poll() is None: time.sleep(.5)
    say('in der Welt' if 'joined the game' in open(log).read() else 'KEINE WELT'); time.sleep(8); shot('vorher')
    'was slain by' in open(log).read() and say('FIGUR TOT vor der ersten Prüfung, der Lauf zählt nicht')
    att('status'); 
    if os.environ.get('KAMPF'):
        att('inject'); time.sleep(4); test('kampf'); shot('kampf'); att('eject'); time.sleep(3); test('off'); raise Genug
    if att('inject').startswith('on'):
        time.sleep(4); shot('injiziert'); (test('on') if not os.environ.get('KURZ') else 0); time.sleep(3); shot('module'); test('haken'); test('menu'); time.sleep(3); shot('menue'); test('cyber'); time.sleep(3); shot('cyber-menue'); test('karten'); time.sleep(4); shot('cyber-karten'); test('zu'); time.sleep(2); shot('cyber-welt'); test('rein'); att('status')
        att('eject'); time.sleep(3); test('off'); test('rein'); shot('entfernt')
        att('inject'); time.sleep(3); test('again')
        if os.environ.get('NUR')=='again': raise Genug
        test('pause'); time.sleep(3); shot('pause'); att('eject'); time.sleep(2); shot('pause-entfernt'); test('rein'); att('status')
        att('inject'); time.sleep(3); test('leave'); test('off'); test('rein'); att('status'); say('Merkdatei', os.path.exists(f'{LO}/off-{g.pid}')); att('inject'); time.sleep(3); test('again'); att('eject')
        os.path.exists(f'{LO}/off-{g.pid}') and os.remove(f'{LO}/off-{g.pid}')
    ow=subprocess.Popen(['sleep','300']); af=f'{os.path.dirname(LO)}/app-{g.pid}'; open(af,'w').write(str(ow.pid)); att('inject'); time.sleep(3); att('status'); ow.kill(); ow.wait(); tt=time.time()
    while time.time()-tt<15 and not os.path.exists(f'{LO}/off-{g.pid}'): time.sleep(.1)
    say('App zu -> Client raus:', 'OK' if os.path.exists(f'{LO}/off-{g.pid}') else 'FEHLER', f'nach {time.time()-tt:.1f}s'); att('status'); test('off')
    for q in (af,f'{LO}/off-{g.pid}'): os.path.exists(q) and os.remove(q)
    say('Spiel läuft noch' if g.poll() is None else f'ABGESTÜRZT {g.poll()}')
except Genug: say('Kampf fertig')
except Exception as x: say('TESTFEHLER',repr(x)[:300])
finally:
    g.poll() is None and g.kill(); g.wait(); X.kill()
t=open(log).read()
for l in t.splitlines():
    if 'PROBE' in l: print('   ',l[l.index('[PROBE]'):])
