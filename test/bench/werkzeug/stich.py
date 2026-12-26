#!/usr/bin/env python3
# stich.py <datei.jfr> <thread> [zeilen] : wo der Rechner in diesem Thread seine Zeit lässt, einmal genau die Stelle, einmal alles darunter mitgezählt
import subprocess,sys,re,collections,os
f,th=sys.argv[1],sys.argv[2]; top=int(sys.argv[3]) if len(sys.argv)>3 else 25
e=dict(os.environ); e.pop('JAVA_TOOL_OPTIONS',None); e.pop('_JAVA_OPTIONS',None)
t=subprocess.run(['/usr/lib/jvm/java-25-openjdk-amd64/bin/jfr','print','--stack-depth','40','--events','jdk.ExecutionSample',f],capture_output=True,text=True,env=e).stdout
n=0; own=collections.Counter(); inc=collections.Counter(); line=collections.Counter()
for b in t.split('\n}\n'):
    m=re.search(r'sampledThread = "([^"]*)"',b)
    if not m or th not in m[1]: continue
    s=re.findall(r'^\s+([\w.$]+\([^)]*\))\s+line: (\d+)',b,re.M) or []
    if not s: continue
    n+=1; own[s[0][0].split('(')[0]]+=1; line[s[0][0].split('(')[0]+':'+s[0][1]]+=1
    for x in {a.split('(')[0] for a,_ in s}: inc[x]+=1
print(n,'Stiche')
print('--- genau hier'); [print(f'{100*c/n:5.1f} % {k}') for k,c in own.most_common(top)]
print('--- mit allem darunter'); [print(f'{100*c/n:5.1f} % {k}') for k,c in inc.most_common(top)]
print('--- Zeilen'); [print(f'{100*c/n:5.1f} % {k}') for k,c in line.most_common(top)]
