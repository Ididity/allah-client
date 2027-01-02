#!/bin/bash
# rest21.sh : erst breite Testkämpfe mit der fertigen 1.9.21, dann alle Freigabe-Prüfungen, dann das Programm. Fortschritt in rest21.txt
S=@ABLAGE@; cd $S; : > rest21.txt; : > alles21.txt
sag() { echo "$(date +%T) $*" >> rest21.txt; }
export JAR=$S/fertig1921/mods/method-client-1.9.21+26.4.1.jar
bash q.sh fR1 1100 1220 -Dbench.nutzer=true -Dmethodclient.fair=true
bash q.sh wR1 2000 2120 -Dbench.nutzer=true -Dmethodclient.fair=true
bash q.sh bR1 5731 5851 -Dmethodclient.fair=true
bash q.sh stR1 0 60 -Dbench.stich=true -Dmethodclient.slamtrace=true -Dmethodclient.fair=true
sleep 5; while ls queue | grep -q .; do sleep 1; done; sag "Testkämpfe fertig"
unset JAR
bash lkvgl.sh R1 $S/fertig1921/live 16 > /dev/null 2>&1; sag "echte Zeit fertig"
bash alles21.sh; sag "Prüfungen fertig"
bash exe21.sh > exe21.txt 2>&1; bash gotest21.sh > gotest21.txt 2>&1; sag "Programm fertig"
python3 tools/exepruef.py /home/user/allah-client/dist/MethodInjector.exe $S/fertig1921/live > exepruef21.txt 2>&1
sag ENDE; cat rest21.txt alles21.txt relF.txt relL.txt; tail -3 exe21.txt gotest21.txt exepruef21.txt
