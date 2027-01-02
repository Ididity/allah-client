# beide.py version : erst den alten Allah Client (1.9.23) ins laufende Spiel, dann den neuen dazu. Der neue muss das ablehnen, nach dem Entfernen des alten muss er gehen.
import os,subprocess,sys,time
S='@ABLAGE@'; v=sys.argv[1]; NEU=sys.argv[2]; ALT=S+'/fertig1923/live'; n='beide'+v.replace('.','')
p=subprocess.Popen(['python3',S+'/tools/offen.py',v,n,ALT,'allahlive.Attach'],env=dict(os.environ,TITEL='1',MAX='170'),stdout=subprocess.PIPE,text=True)
d=f'{S}/live/offen-{n}'; t=time.time()
time.sleep(3)
while not os.path.exists(d+'/bereit') and time.time()-t<110 and p.poll() is None: time.sleep(.5)
pid=open(d+'/pid').read(); java='/usr/lib/jvm/java-'+('21' if v[0]=='1' else '25')+'-openjdk-amd64/bin/java'; e=dict(os.environ); e.pop('JAVA_TOOL_OPTIONS',None); e.pop('_JAVA_OPTIONS',None)
def att(ordner,klasse,op):
    r=subprocess.run([java,'-cp',ordner+'/agent.jar',klasse,op,pid,ordner+'/agent.jar',ordner],env=e,capture_output=True,text=True,timeout=60).stdout.strip(); print(f'{time.time()-t:5.1f}s',klasse,op,'->',r,flush=True); return r
a=att(NEU,'methodlive.Attach','inject'); b=att(ALT,'allahlive.Attach','eject'); time.sleep(2); c=att(NEU,'methodlive.Attach','inject'); time.sleep(6)
subprocess.run(['bash',S+'/taste.sh',n,'bild','neu']); f=att(NEU,'methodlive.Attach','eject')
open(d+'/ende','w').write('x'); print(p.communicate(timeout=20)[0])
print('BEIDE',v,'GUT' if a.startswith('off') and 'Allah Client' in a and b.startswith('off') and c.startswith('on') and f.startswith('off') else 'SCHLECHT')
