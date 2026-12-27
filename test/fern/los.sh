#!/bin/bash
# los.sh <was> [Ablauf als JSON-Stück] : löst den Test auf GitHub aus. Das Wort für die Anmeldung kommt aus der Datei wort
S=@ABLAGE@; W=$(cat $S/fern/wort)
cd /home/user/allah-client; echo "{\"event_type\":\"servertest\",\"client_payload\":{\"server\":\"@SERVER@\",\"ich\":\"@ICH@\",\"gegner\":\"@GEGNER@\",\"wort\":\"$W\",\"was\":\"$1\",\"plan\":{${2}}}}" | gh api -X POST repos/Ididity/allah-client/dispatches --input - 2>&1 | cut -c1-300
