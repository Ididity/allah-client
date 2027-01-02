#!/bin/bash
# zweig.sh : legt die gerade gebaute Fassung für 26.2 auf einen eigenen Zweig, nur für den Servertest. main und die Updates bleiben unberührt
cd /home/user/allah-client || exit 1
J=dist/mods/method-client-$(sed -n 's/^version *= *"\(.*\)".*/\1/p' mod.gradle | head -1)+26.2.jar; [ -s "$J" ] || J=$(ls -t dist/mods/method-client-*+26.2.jar | head -1)
b=$(git hash-object -w "$J"); t=$(printf '100644 blob %s\tmethod-client-test+26.2.jar\n' "$b" | git mktree)
c=$(git -c user.name=Claude -c user.email=noreply@anthropic.com commit-tree "$t" -m "Nur für den Servertest, keine Veröffentlichung")
echo "$J $(sha256sum "$J" | cut -c1-16) $c"; git push -f origin "$c:refs/heads/servertest-mod" 2>&1 | tail -1
