#!/bin/bash
# Wine mit leerer Umgebung, sonst bricht es hier gleich beim Start ab
exec env -i HOME=/root PATH=/usr/bin:/bin LANG=C.UTF-8 DISPLAY=${DISPLAY:-} WINEPREFIX=${WP:-/root/wtest/p} WINEARCH=win64 WINEDEBUG=-all ${WE:-} /usr/lib/wine/wine64 "$@"
