# updwin.py <altes programm> <neues programm> : aktualisiert sich eine ältere App unter Wine von selbst auf die hochgeladene Fassung?
import os,subprocess,time,random,sys,hashlib
S='@ABLAGE@'; W=S+'/wine.sh'; alt,neu=sys.argv[1:3]
h=lambda f: hashlib.sha256(open(f,'rb').read()).hexdigest()[:16]
disp=':'+str(random.randint(3000,3900)); X=subprocess.Popen(['Xvfb',disp,'-screen','0','1280x800x24'],stderr=subprocess.DEVNULL); time.sleep(1)
p=os.environ.get('HTTPS_PROXY') or os.environ.get('https_proxy') or ''
e=dict(os.environ,DISPLAY=disp); p and e.update(WE='HTTPS_PROXY='+p)
print('vorher',h(alt),'soll',h(neu),flush=True); t=time.time(); g=subprocess.Popen([W,alt],env=e)
try:
    while time.time()-t<50 and h(alt)!=h(neu): time.sleep(.5)
    print('nachher',h(alt),f'{time.time()-t:.0f} s','AKTUALISIERT' if h(alt)==h(neu) else 'NICHT AKTUALISIERT',flush=True)
    time.sleep(6); subprocess.run(['import','-window','root',S+'/ui/upd.png'],env=e)
finally:
    subprocess.run([W,'wineboot','-k'],env=e,timeout=20); g.poll() is None and g.kill(); X.kill()
