import re,glob,sys
# sets.py <datei> [klasse...] : Einstellungen eines Moduls mit Vorgabe und Merkmalen
p='/home/user/allah-client/src/main/java/methodclient/modules/%s.java'%sys.argv[1]
s=open(p).read()
parts=re.split(r'\n   public (?:abstract )?static (?:final )?class ',s)
want=sys.argv[2:]
for q in parts[1:]:
    name=re.match(r'\w+',q).group(0)
    if want and name not in want: continue
    m=re.search(r'super\("([^"]+)"',q)
    if not m: continue
    print(f'== {name}: {m.group(1)}')
    # Anweisungen, die Einstellungen anlegen
    for t in re.finditer(r'(?:this\.)?(header|num|bool|mode|list|bind|color|str|pick|action)\("([^"]+)"(.*?);\n',q,re.S):
        rest=re.sub(r'\s+',' ',t.group(3))
        flags=''.join([' MEHR' if '.more()' in rest or 'more()' in rest else '',' wenn' if '.when(' in rest else '',' lv' if '.lv(' in rest or 'lv(' in rest else '',' van' if 'van(' in rest else ''])
        d=rest.split(').')[0][:70]
        print(f'   {"--- " if t.group(1)=="header" else ""}{t.group(2)} [{t.group(1)}]{d if t.group(1)!="header" else ""}{flags}')
