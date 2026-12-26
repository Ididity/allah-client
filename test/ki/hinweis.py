# Prüft, ob eine Namensliste beim Verstehen hilft
import sys; sys.path.insert(0,'@ABLAGE@/ki')
from frag import ask,ton
W='@ABLAGE@/ki/wav/'
P="Transcribe the following speech segment in its original language. Only output the transcription, with no newlines."
H=" The speaker plays Minecraft. These names may occur: Fullbright, Kill Aura, X-Ray, ESP, T-Tap, D-Tap, Stun Slam, Fullbox, Crystal, Totem, Baritone, Scaffold, Freecam."
for n in sys.argv[1:]:
    for name,p in (("ohne",P),("mit",P+H)):
        a,t,x=ask([{"role":"user","content":[ton(W+n+'.wav'),{"type":"text","text":p}]}],temperature=0.0)
        print(n,name,t,'s',repr(a),flush=True)
