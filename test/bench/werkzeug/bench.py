# bench.py <name> <von> <bis> [schritt] : startet die Testanlage einmal. X = weitere -D Angaben, T = Zeitgrenze
import json,sys,os,re,glob,subprocess,shutil,zipfile,time
name,a,b=sys.argv[1:4]; step=sys.argv[4] if len(sys.argv)>4 else '1'
v='26.4.1'; S='@ABLAGE@'; P='/home/user/allah-client'; G=os.path.expanduser('~/.gradle/caches/modules-2/files-2.1')
d=f'{S}/run/bench-{name}'; shutil.rmtree(d,ignore_errors=True); os.makedirs(d+'/mods'); os.makedirs(d+'/assets/indexes'); os.makedirs(d+'/natives')
j=json.load(open(f'{S}/mc/{v}/version.json')); ai=j['assetIndex']['id']; open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}')
src=os.environ.get('JAR') or sorted(glob.glob(f'{P}/dist/mods/method-client-*+{v}.jar'))[-1]
shutil.copy(src,d+'/mods/method.jar'); shutil.copy(os.environ.get('BENCHJAR') or f'{P}/build/bench/bench.jar',d+'/mods/bench.jar'); shutil.copy(f'{S}/mc/{v}/fabric-api.jar',d+'/mods/')
g=[x for x in glob.glob(f'{G}/net.fabricmc.fabric-api/fabric-client-gametest-api-v1/6.0.27+*/*/*.jar') if 'sources' not in x][0]; shutil.copy(g,d+'/mods/')
open(d+'/options.txt','w').write('renderDistance:2\nsimulationDistance:5\nmaxFps:260\nenableVsync:false\nentityShadows:false\nparticles:2\nbiomeBlendRadius:0\nmipmapLevels:0\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\nonboardAccessibility:false\n')
lj=json.load(open(S+'/fl/loader.json')); cp=[]
for n in [l['name'] for s in('client','common') for l in lj['libraries'].get(s,[])]+['net.fabricmc:fabric-loader:0.20.1']:
    _,q,c=n.split(':'); cp.append(f'{S}/fl/{q}-{c}.jar')
cp+=[x for x in glob.glob(f'{S}/mc/{v}/libs/**/*.jar',recursive=True) if not re.match(r'asm(-\w+)?-\d',os.path.basename(x))]+[f'{S}/mc/{v}/client.jar']
e=dict(os.environ,LIBGL_ALWAYS_SOFTWARE='1',SDL_AUDIODRIVER='dummy',SDL_VIDEO_X11_FORCE_EGL='1',SDL_VIDEO_FORCE_EGL='1',LP_NUM_THREADS='1'); e.pop('JAVA_TOOL_OPTIONS',None)
BILD='bench.bild=true' in os.environ.get('X','') or 'bench.film=' in os.environ.get('X',''); W,H=('854','480') if BILD else ('320','200')
if 'bench.stil=true' in os.environ.get('X',''): W,H='1280','720'
cmd=['xvfb-run','-a','-s',f'-screen 0 {W}x{H}x24','/usr/lib/jvm/java-25-openjdk-amd64/bin/java','-Xmx1100M','-Xms500M','-XX:+UseSerialGC','-XX:TieredStopAtLevel='+os.environ.get('TIER','4'),'-XX:CICompilerCount='+('1' if os.environ.get('TIER')=='1' else '2'),
 '-Dfabric.client.gametest=true','-Dfabric.client.gametest.disableNetworkSynchronizer=true',f'-Dorg.lwjgl.system.SharedLibraryExtractPath={d}/natives','-Dmethodclient.ttapdebug=true',
 f'-Dbench.from={a}',f'-Dbench.to={b}',f'-Dbench.step={step}',*os.environ.get('X','').split(),'--add-opens','java.base/java.lang=ALL-UNNAMED','--enable-native-access=ALL-UNNAMED','-cp',':'.join(cp),
 'net.fabricmc.loader.impl.launch.knot.KnotClient','--username','Test','--version',v,'--gameDir',d,'--assetsDir',d+'/assets','--assetIndex',ai,'--uuid','00000000000000000000000000000000','--accessToken','0','--width',W,'--height',H]
t=time.time()
with open(f'{d}/out.log','w') as o:
    p=subprocess.Popen(cmd,cwd=d,stdout=o,stderr=subprocess.STDOUT,env=e,start_new_session=True)
    try: rc=p.wait(int(os.environ.get('T','600')))
    except subprocess.TimeoutExpired: os.killpg(p.pid,9); rc='timeout'
print(name,'rc',rc,round(time.time()-t),'s')
