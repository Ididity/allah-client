# Bedient den MethodAFK-Reiter unter Wine mit Maus und Tastatur gegen einen echten Server
import os,subprocess,time,random,sys,threading
S='@ABLAGE@'; W=S+'/wine.sh'; exe='/home/user/allah-client/dist/MethodInjector.exe'; d=S+'/srv/26.4.1/wx'
os.makedirs(S+'/ui',exist_ok=True); os.makedirs(d,exist_ok=True); open(d+'/eula.txt','w').write('eula=true')
open(d+'/server.properties','w').write('online-mode=false\nserver-port=25751\nlevel-type=minecraft\\:flat\nview-distance=3\nsimulation-distance=3\nenforce-secure-profile=false\nwhite-list=false\n')
env=dict(os.environ); env.pop('JAVA_TOOL_OPTIONS',None)
srv=subprocess.Popen(['/usr/lib/jvm/java-25-openjdk-amd64/bin/java','-Xmx900M','-jar','../server.jar','nogui'],cwd=d,env=env,stdin=subprocess.PIPE,stdout=open(d+'/out.log','w'),stderr=subprocess.STDOUT)
disp=':'+str(random.randint(3000,3900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x800x24'],stderr=subprocess.DEVNULL); time.sleep(1)
e=dict(os.environ,DISPLAY=disp)
def shot(n): subprocess.run(['import','-window','root',f'{S}/ui/a-{n}.png'],env=e)
def x(*a): subprocess.run(['xdotool',*map(str,a)],env=e)
r=subprocess.run([W,S+'/seal.exe','-test.run','TestSeal','-test.v'],env=e,capture_output=True,text=True,timeout=40); print(r.stdout[-300:])
g=subprocess.Popen([W,exe],env=e); ox,oy=[int(i) for i in (sys.argv[1:3] or ['260','70'])]
def click(a,b): x('mousemove',ox+a,oy+b); time.sleep(.3); x('mousedown',1); time.sleep(.1); x('mouseup',1); time.sleep(.5)
try:
    time.sleep(7); shot(0); click(560,188); shot(1)
    click(200,306); x('type','--delay','40','127.0.0.1:25751'); time.sleep(.5)
    click(200,478); x('type','--delay','40','Wuestenkind'); shot(2); x('key','Return'); time.sleep(.6); shot(3)
    while 'Done (' not in open(d+'/out.log').read(): time.sleep(.5)
    click(510,256); time.sleep(9); shot(4)
    click(660,392); time.sleep(.5); shot(5); [x('click',5) for _ in range(3)]; time.sleep(.5); shot(7); click(200,450); x('type','--delay','40','hallo aus der app'); time.sleep(.3); x('key','Return'); time.sleep(1.5); shot(6)
finally:
    g.kill(); subprocess.run([W,'wineboot','-k'],env=e,timeout=20); X.kill(); srv.communicate(b'stop\n',timeout=20)
print(*[l.strip()[:150] for l in open(d+'/out.log') if 'uesten' in l],sep='\n')
