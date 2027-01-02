# offen.py version name live-ordner agent-klasse : startet ein echtes Vanilla-Spiel, injiziert und lässt es offen. Bildschirm steht in $S/live/offen-<name>/disp, zum Beenden die Datei "ende" dort anlegen.
import json,sys,os,re,glob,subprocess,shutil,time,random
v,name,LO,CL=sys.argv[1:5]
S='@ABLAGE@'
d=f'{S}/live/offen-{name}'; shutil.rmtree(d,ignore_errors=True)
for x in('mods','assets/indexes','natives','saves','shots','home'): os.makedirs(f'{d}/{x}')
j=json.load(open(f'{S}/mc/{v}/version.json')); ai=j['assetIndex']['id']; open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}')
w=f'{S}/run/{v}/saves/New World'
if os.path.isdir(w): shutil.copytree(w,d+'/saves/welt')
else:
    w=glob.glob(f'{S}/run/{v}*/saves/New World')[0]; shutil.copytree(w,d+'/saves/welt')
for o in [f'{S}/run/{v}/options.txt']+glob.glob(f'{S}/run/{v}*/options.txt'):
    if os.path.exists(o): shutil.copy(o,d); break
sys.path.insert(0,S+'/tools'); from friedlich import friedlich; friedlich(d+'/saves/welt')
q=d+'/options.txt'; t=open(q).read() if os.path.exists(q) else ''; neu={'graphicsPreset':'"custom"','renderDistance':'2','simulationDistance':'5','maxFps':'260','enableVsync':'false','particles':'2','mipmapLevels':'0','pauseOnLostFocus':'false','renderClouds':'"false"','ao':'false','entityShadows':'false','inactivityFpsLimit':'"minimized"','tutorialStep':'none','onboardAccessibility':'false'}
t='\n'.join(l for l in t.splitlines() if l.split(':')[0] not in neu)+'\n'+'\n'.join(f'{k}:{w}' for k,w in neu.items())+'\n'; open(q,'w').write(t)
libs=glob.glob(f'{S}/mc/{v}/libs/**/*.jar',recursive=True)+[f'{S}/mc/{v}/client.jar']
java='/usr/lib/jvm/java-'+('21' if v[0]=='1' else '25')+'-openjdk-amd64/bin/java'
WH=os.environ.get('WH','1280x720'); disp=':'+str(random.randint(200,900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0',WH+'x24'],stderr=subprocess.DEVNULL); time.sleep(1); open(d+'/disp','w').write(disp)
e=dict(os.environ,DISPLAY=disp,LIBGL_ALWAYS_SOFTWARE='1',SDL_AUDIODRIVER='dummy',SDL_VIDEO_X11_FORCE_EGL='1',SDL_VIDEO_FORCE_EGL='1'); e.pop('JAVA_TOOL_OPTIONS',None); e.pop('_JAVA_OPTIONS',None)
cmd=[java,'-Xmx2200M',f'-Duser.home={d}/home',f'-Dorg.lwjgl.system.SharedLibraryExtractPath={d}/natives','--enable-native-access=ALL-UNNAMED','-cp',':'.join(libs),'net.minecraft.client.main.Main','--username','Test','--version',v,'--gameDir',d,'--assetsDir',d+'/assets','--assetIndex',ai,'--uuid','00000000000000000000000000000000','--accessToken','0','--width',WH.split('x')[0],'--height',WH.split('x')[1]]+([] if os.environ.get('TITEL') else ['--quickPlaySingleplayer','welt'])
log=f'{d}/out.log'; T0=time.time(); g=subprocess.Popen(cmd,cwd=d,stdout=open(log,'w'),stderr=subprocess.STDOUT,env=e); open(d+'/pid','w').write(str(g.pid))
def say(*a): print(f'{time.time()-T0:5.1f}s',*a,flush=True)
AG=f'{LO}/agent.jar'
def att(op):
    t=time.time(); r=subprocess.run([java,'-cp',AG,CL,op,str(g.pid),AG,LO],env=e,capture_output=True,text=True,timeout=60); say(op,'->',r.stdout.strip(),r.stderr.strip()[-400:],f'({time.time()-t:.1f}s)')
try:
    da='atlas/gui.png-atlas' if os.environ.get('TITEL') else 'joined the game'
    while time.time()-T0<100 and da not in open(log).read() and g.poll() is None: time.sleep(.3)
    say('da' if da in open(log).read() else 'NICHT DA'); time.sleep(9 if os.environ.get('TITEL') else 4); att('inject'); open(d+'/bereit','w').write('ja')
    while g.poll() is None and not os.path.exists(d+'/ende') and time.time()-T0<float(os.environ.get('MAX','1500')): time.sleep(.3)
finally:
    g.poll() is None and g.kill(); g.wait(); X.kill(); say('zu')
