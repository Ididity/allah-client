# natursprache.py <stimme…> : hilft es dem Verstehen, wenn die Sprache dabeisteht? Mit natürlichen Stimmen
import sys,glob,os; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask,ton
W='@ABLAGE@/ki/natur/'
O=" Only output the transcription, with no newlines."
P={"alt":"Transcribe the following speech segment in its original language."+O,
   "deutsch":"Transcribe the following speech segment in German into German text."+O}
for v in sys.argv[1:]:
    for f in sorted(glob.glob(W+v+'-*.wav')):
        for name,p in P.items():
            a,t,x=ask([{"role":"user","content":[ton(f),{"type":"text","text":p}]}],temperature=0.0)
            print(os.path.basename(f)[:-4],'|',name,'|',t,'|',a,flush=True)
print('ENDE')
