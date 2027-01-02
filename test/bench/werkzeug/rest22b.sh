#!/bin/bash
# rest22b.sh : Prüfungen für die neu gebaute 1.9.22, eine nach der anderen auf ruhigem Rechner. Fortschritt in rest22.txt
S=@ABLAGE@; cd $S; : > rest22.txt; : > alles22.txt
sag() { echo "$(date +%T) $*" >> rest22.txt; }
bash lkvgl.sh R22 $S/fertig1922/live 16 > /dev/null 2>&1; sag "echte Zeit fertig"
JAR=$S/fertig1922/mods/method-client-1.9.22+26.4.1.jar bash q.sh st22 0 60 -Dbench.stich=true -Dmethodclient.slamtrace=true -Dmethodclient.fair=true
sleep 5; while ls queue | grep -q .; do sleep 1; done; sag "Spear fertig"
bash alles22.sh; sag "Prüfungen fertig"
bash exe22.sh > exe22.txt 2>&1; bash gotest22.sh > gotest22.txt 2>&1; sag "Programm fertig"
python3 tools/exepruef.py /home/user/allah-client/dist/MethodInjector.exe $S/fertig1922/live > exepruef22.txt 2>&1
sag ENDE; cat rest22.txt alles22.txt relF.txt relL.txt; tail -3 exe22.txt gotest22.txt exepruef22.txt
