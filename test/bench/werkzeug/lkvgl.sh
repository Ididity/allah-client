# lkvgl.sh <name> <liveordner> [kämpfe] : echte Triples in echter Zeit gegen den Übungs-Bot, Log nach lk-<name>.log
S=/tmp/claude-0/s/299574093942/scratchpad; cd $S; N=$1
KAMPFZEIT=170 XD="-Dmethodclient.ttaptrace=true -Dmethodclient.ttapdebug=true -Dmethodtest.runden=${3:-12} -Dmethodtest.nurbot=true -Dmethodtest.ping=20 $MEHR" LO=$2 bash livekampf.sh 26.4.1 vanilla > lk-$N.kurz 2>&1
cp live/26.4.1-vanilla/out.log lk-$N.log; echo ende >> lk-$N.kurz
