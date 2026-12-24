#!/bin/bash
# st.sh : was läuft gerade, was wartet
S=@ABLAGE@; date +%T; for f in $S/queue/*.laeuft; do [ -f "$f" ] && N=$(basename $f .laeuft) && echo -n "$N: " && for k in 0 1 2 3 4 5; do echo -n "$(grep -c ERGEBNIS $S/run/bench-$N-$k/out.log 2>/dev/null) "; done; done; echo; echo "wartet: $(cat $S/queue/*.job 2>/dev/null | cut -d'|' -f1-3 | tr '\n' ' ')"
