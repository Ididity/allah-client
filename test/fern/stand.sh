#!/bin/bash
# stand.sh : letzter Lauf auf GitHub
cd /home/user/allah-client; gh api 'repos/Ididity/allah-client/actions/runs?per_page=1' --jq '.workflow_runs[0] | "\(.id) \(.status) \(.conclusion) \(.created_at)"' 2>&1 | cut -c1-200
