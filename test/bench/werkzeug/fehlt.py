# fehlt.py : deutsche Texte im Quelltext ohne englische Übersetzung
import re,glob,json
en=json.load(open('/home/user/allah-client/src/main/resources/assets/methodclient/sprache/en.json'))
seen={}
calls=r'(?:super|header|num|bool|mode|list|bind|color|str|pick|action|tip|abort|retry|zero|good|warn|bad|info|t|f)'
for p in sorted(glob.glob('/home/user/allah-client/src/main/java/methodclient/**/*.java',recursive=True)):
    s=open(p).read()
    s=re.sub(r'/\*.*?\*/','',s,flags=re.S); s=re.sub(r'(?m)^\s*//.*$','',s)
    # Anweisungen einzeln
    for st in re.split(r';\s*\n',s):
        if re.search(r'\blog\(|LOG\.|System\.out|RuntimeException|getBoolean\(|getInteger\(',st) and not re.search(r'abort\(|Notify|\.tip\(',st): continue
        for m in re.finditer(r'"((?:[^"\\]|\\.)*)"',st):
            x=m.group(1).replace('\\"','"').replace('\\n','\n')
            if x in en or len(x)<3 or not re.search(r'[a-zäöüß]{2}',x): continue
            pre=st[:m.start()].rstrip()
            if re.search(r'log\($',pre): continue
            if re.search(r'[äöüßÄÖÜ]',x) or re.search(r'\b(der|die|das|und|nicht|ist|ein|eine|mit|von|zu|Nur|nur|Nach|Auch|bis|wenn|Kein|kein|Blöcke|Ticks|dich|dein|du|Er|er|am|im|den|dem|hin|weg|Weg|Tempo|Taste|Farbe|zeigen|Aus|An)\b',x) and ' ' in x or re.search(calls+r'\($',pre) and not re.match(r'^[a-z_:./%-]+$',x):
                seen.setdefault(x,p.split('/')[-1])
for x,f in seen.items(): print(f'{f:18} {x!r}')
print(len(seen),'ohne Englisch')
