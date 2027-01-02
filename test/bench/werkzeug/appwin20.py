# appwin20.py exe : Fenster vom Method Client unter Wine. Bilder beim Öffnen und danach, Farbe wechseln wie der Client es tut, Mausklick auf den rechten Reiter, zweiter Start holt das Fenster nach vorne
import os,subprocess,time,random,sys,glob
S='@ABLAGE@'; W=S+'/wine.sh'; exe=sys.argv[1]; U=glob.glob('/root/wtest/p/drive_c/users/root')[0]; os.makedirs(S+'/ui',exist_ok=True)
disp=':'+str(random.randint(2000,2900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0','1000x760x24'],stderr=subprocess.DEVNULL); time.sleep(1)
e=dict(os.environ,DISPLAY=disp)
def shot(n): subprocess.run(['import','-window','root',f'{S}/ui/m-{n}.png'],env=e)
def x(*a): return subprocess.run(['xdotool',*map(str,a)],env=e,capture_output=True,text=True).stdout.strip()
def style(s):
    d=U+'/.method-client'; os.makedirs(d,exist_ok=True); f=d+'/stil.txt'
    if s is None: os.path.exists(f) and os.remove(f)
    else: open(f,'w').write(s)
style(None); t0=time.time(); g=subprocess.Popen([W,exe],env=e)
try:
    while time.time()-t0<30 and not x('search','--name','Method Client'): time.sleep(.05)
    print('Fenster nach',round(time.time()-t0,1),'s'); 
    for i in range(4): shot(f'wachs{i}'); time.sleep(.12)
    time.sleep(2); shot('offen'); print('läuft',g.poll() is None)
    style('method #164383'); time.sleep(3); shot('blau'); style('wueste'); time.sleep(3); shot('allah'); style('method #6D3301'); time.sleep(2.6)
    w=x('search','--name','Method Client').split()[0]; q=dict(l.split('=') for l in x('getwindowgeometry','--shell',w).splitlines() if '=' in l); print(q.get('X'),q.get('Y'),q.get('WIDTH'),q.get('HEIGHT'))
    x('mousemove','--window',w,550,190); time.sleep(.4); x('click',1); time.sleep(.8); shot('afk')
    t=time.time(); r=subprocess.run([W,exe],env=e,timeout=20); print('zweiter Start',r.returncode,round(time.time()-t,1),'s')
finally:
    g.kill(); subprocess.run([W,'wineboot','-k'],env=e,timeout=20); X.kill()
