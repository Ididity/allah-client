import json,sys,os,re,glob,subprocess,shutil,zipfile,time
v=sys.argv[1]; strict=len(sys.argv)<3 or sys.argv[2]!='lax'
S='@ABLAGE@'; P='/home/user/allah-client'; G=os.path.expanduser('~/.gradle/caches/modules-2/files-2.1')
d=f'{S}/run/{v}'+os.environ.get('D',''); shutil.rmtree(d,ignore_errors=True); os.makedirs(d+'/mods'); os.makedirs(d+'/assets/indexes'); os.makedirs(d+'/natives')
j=json.load(open(f'{S}/mc/{v}/version.json')); ai=j['assetIndex']['id']; open(f'{d}/assets/indexes/{ai}.json','w').write('{"objects":{}}')
VER=re.search(r'^version = "([\d.]+)',open(P+'/mod.gradle').read(),re.M)[1]
src=os.environ.get('MODS',P+'/dist/mods')+f'/method-client-{VER}+{v}.jar'; dst=f'{d}/mods/method.jar'
with zipfile.ZipFile(src) as a, zipfile.ZipFile(dst,'w') as b:
    for n in a.namelist():
        x=a.read(n)
        if n=='methodclient.mixins.json' and strict: x=x.replace(b'"defaultRequire": 0',b'"defaultRequire": 1').replace(b'"required": false',b'"required": true')
        b.writestr(n,x)
shutil.copy((os.environ.get('PROBE') or f'{P}/versions/{v}/build/probe')+f'/method-client-{VER}+{v}-probe.jar',d+'/mods/probe.jar'); shutil.copy(f'{S}/mc/{v}/fabric-api.jar',d+'/mods/')
gv={'1.21.11':'4.3.5','26.2':'6.0.4','26.3':'6.0.17','26.4':'6.0.26','26.4.1':'6.0.27'}[v]
g=[x for x in glob.glob(f'{G}/net.fabricmc.fabric-api/fabric-client-gametest-api-v1/{gv}+*/*/*.jar') if 'sources' not in x][0]; shutil.copy(g,d+'/mods/')
cp=[]
lj=json.load(open(S+'/fl/loader.json'))
names=[l['name'] for s in('client','common') for l in lj['libraries'].get(s,[])]+['net.fabricmc:fabric-loader:0.20.1']+(['net.fabricmc:intermediary:'+v] if v[0]=='1' else [])
for n in names:
    a,b,c=n.split(':'); f=f'{S}/fl/{b}-{c}.jar'
    if not os.path.exists(f): subprocess.check_call(['curl','-sSfo',f,f'https://maven.fabricmc.net/{a.replace(".","/")}/{b}/{c}/{b}-{c}.jar'])
    cp.append(f)
inj=len(sys.argv)>2 and sys.argv[2]=='inj'; extra=os.environ.get('X','').split()
if inj:
    h=f'{d}/home'; os.makedirs(h+'/.minecraft'); open(h+'/.minecraft/launcher_profiles.json','w').write('{"profiles":{}}')
    subprocess.check_call([P+'/dist/MethInjector-linux','-minecraft',h+'/.minecraft','-install',v])
    vj=json.load(open(f'{h}/.minecraft/versions/method-client-{v}/method-client-{v}.json')); assert vj['inheritsFrom']==v and vj['mainClass'].endswith('KnotClient')
    n2=[f"{S}/fl/{l['name'].split(':')[1]}-{l['name'].split(':')[2]}.jar" for l in vj['libraries']]; assert sorted(n2)==sorted(cp),(n2,cp); cp=n2
    extra=vj['arguments']['jvm']+['-Dfabric.addMods='+d+'/mods/probe.jar:'+d+'/mods/'+os.path.basename(g),'-Dprobe.sky=true']
cp+=[x for x in glob.glob(f'{S}/mc/{v}/libs/**/*.jar',recursive=True) if not re.match(r'asm(-\w+)?-\d',os.path.basename(x))]+[f'{S}/mc/{v}/client.jar']
java='/usr/lib/jvm/java-'+('21' if v[0]=='1' else '25')+'-openjdk-amd64/bin/java'
e=dict(os.environ,LIBGL_ALWAYS_SOFTWARE='1',SDL_AUDIODRIVER='dummy',SDL_VIDEO_X11_FORCE_EGL='1',SDL_VIDEO_FORCE_EGL='1'); e.pop('JAVA_TOOL_OPTIONS',None)
cmd=['xvfb-run','-a','-s','-screen 0 %sx24'%os.environ.get('GROSS','1280x720'),java,'-Xmx2500M','-Dfabric.client.gametest=true','-Dfabric.client.gametest.disableNetworkSynchronizer=true',f'-Dorg.lwjgl.system.SharedLibraryExtractPath={d}/natives','-Dmixin.debug.verbose=false',*extra,'--enable-native-access=ALL-UNNAMED','-cp',':'.join(cp),'net.fabricmc.loader.impl.launch.knot.KnotClient','--username','Test','--version',v,'--gameDir',d,'--assetsDir',d+'/assets','--assetIndex',ai,'--uuid','00000000000000000000000000000000','--accessToken','0','--width',os.environ.get('GROSS','854x480').split('x')[0],'--height',os.environ.get('GROSS','854x480').split('x')[1]]
t=time.time()
with open(f'{d}/out.log','w') as o:
    p=subprocess.Popen(cmd,cwd=d,stdout=o,stderr=subprocess.STDOUT,env=e,start_new_session=True)
    try: rc=p.wait(int(os.environ.get('T','200')))
    except subprocess.TimeoutExpired: os.killpg(p.pid,9); rc='timeout'
print(v,'rc',rc,round(time.time()-t),'s')
