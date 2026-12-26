# sprache.py <wav-namen…> : hilft es dem Verstehen, wenn die Sprache dabeisteht?
import sys; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask,ton
W='@ABLAGE@/ki/wav/'
O=" Only output the transcription, with no newlines."
P={"alt":"Transcribe the following speech segment in its original language."+O,
   "deutsch":"Transcribe the following speech segment in German into German text."+O,
   "oder":"Transcribe the following speech segment in its original language, which is German or English."+O}
for n in sys.argv[1:]:
    for name,p in P.items():
        a,t,x=ask([{"role":"user","content":[ton(W+n+'.wav'),{"type":"text","text":p}]}],temperature=0.0)
        print(n,name,t,'s',repr(a),flush=True)
