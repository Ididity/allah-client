# Fenster der App unter Wine: Bild, Klick auf "Als App ablegen", Verknüpfungen, zweiter Start
import os,subprocess,time,random,sys,glob
S='@ABLAGE@'; W=S+'/wine.sh'; exe=sys.argv[1]
disp=':'+str(random.randint(2000,2900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x800x24'],stderr=subprocess.DEVNULL); time.sleep(1)
e=dict(os.environ,DISPLAY=disp)
def shot(n): subprocess.run(['import','-window','root',f'{S}/ui/w-{n}.png'],env=e)
def x(*a): subprocess.run(['xdotool',*map(str,a)],env=e)
g=subprocess.Popen([W,exe],env=e)
try:
    time.sleep(9); shot(1); print('läuft',g.poll())
    if len(sys.argv)>3:
        x('mousemove',sys.argv[2],sys.argv[3]); time.sleep(.7); shot(2); x('mousedown',1); time.sleep(.2); x('mouseup',1); time.sleep(5); shot(3)
        t=time.time(); r=subprocess.run([W,exe],env=e,timeout=20); print('zweiter Start',r.returncode,round(time.time()-t,1),'s')
    x('key','Tab'); time.sleep(.5); shot(4)
finally:
    g.kill(); subprocess.run([W,'wineboot','-k'],env=e,timeout=20); X.kill()
print(*glob.glob('/root/wtest/p/drive_c/users/*/Desktop/*'),*glob.glob('/root/wtest/p/drive_c/users/*/AppData/Local/Programs/*/*'),*glob.glob('/root/wtest/p/drive_c/users/*/AppData/Roaming/Microsoft/Windows/Start Menu/Programs/Allah*'),sep='\n')
