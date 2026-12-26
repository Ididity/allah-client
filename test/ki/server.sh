#!/bin/bash
# server.sh [weitere Angaben] : startet das Sprachmodell zum Ausprobieren auf 127.0.0.1:8099
S=@ABLAGE@; cd $S/kirun/programm-b13705
exec nice -n 19 ./llama-server --host 127.0.0.1 --port 8099 -m $S/kirun/klein.gguf --mmproj $S/kirun/klein-ohren.gguf --no-ui --offline -np 2 -c 16384 --reasoning off --cache-ram 0 --threads 2 --device none --no-mmproj-offload "$@"
