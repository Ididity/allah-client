# tot.py : Einstellungen, die nirgends eine Wirkung haben (nur im Konstruktor oder in Bedingungen anderer Einstellungen benutzt)
import re,glob
for p in sorted(glob.glob('/home/user/allah-client/src/main/java/methodclient/modules/*.java')):
    s=open(p).read()
    parts=re.split(r'(?=\n   (?:public |private |protected )?(?:abstract )?(?:static )?(?:abstract |final )*class )',s)
    for q in parts[1:]:
        cls=re.search(r'class (\w+)',q).group(1)
        for m in re.finditer(r'\n      (?:public |private |protected )?(?:static )?(?:final )?Setting\.(Num|Bool|Mode|Color|Str|Listing|Pick|Key)(\[\])? (\w+)',q):
            f=m.group(3)
            body=re.sub(r'\.when\(.*?\)(?=[;.\n])','',q)
            uses=re.findall(r'\b'+f+r'\b(?:\[[^\]]*\])?\.(?!when|tip|more|main|lv|van|zero)(\w+)',body)
            out=len(re.findall(r'\.'+f+r'\b',s))+0
            if not uses:
                other=sum(len(re.findall(r'\.'+f+r'\.(?:value|get|is|i|f|down|has|ids)\b',open(x).read())) for x in glob.glob('/home/user/allah-client/src/main/java/methodclient/**/*.java',recursive=True))
                print(p.split('/')[-1],cls,f,'in anderen Dateien:',other, 'im Modul:',len(re.findall(r'\b'+f+r'\b',q)))
