#!/bin/bash
# rest21b.sh : Prüfungen für die neu gebaute 1.9.21, eine nach der anderen auf ruhigem Rechner. Fortschritt in rest21.txt
S=/tmp/claude-0/s/299574093942/scratchpad; cd $S; : > rest21.txt; : > alles21.txt
sag() { echo "$(date +%T) $*" >> rest21.txt; }
bash lkvgl.sh R2 $S/fertig1921/live 16 > /dev/null 2>&1; sag "echte Zeit fertig"
JAR=$S/fertig1921/mods/method-client-1.9.21+26.4.1.jar bash q.sh stR2 0 60 -Dbench.stich=true -Dmethodclient.slamtrace=true -Dmethodclient.fair=true
sleep 5; while ls queue | grep -q .; do sleep 1; done; sag "Spear fertig"
bash alles21.sh; sag "Prüfungen fertig"
bash exe21.sh > exe21.txt 2>&1; bash gotest21.sh > gotest21.txt 2>&1; sag "Programm fertig"
python3 tools/exepruef.py /home/user/allah-client/dist/MethodInjector.exe $S/fertig1921/live > exepruef21.txt 2>&1
sag ENDE; cat rest21.txt alles21.txt relF.txt relL.txt; tail -3 exe21.txt gotest21.txt exepruef21.txt
