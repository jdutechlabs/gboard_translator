#!/usr/bin/env bash
set -u
REPO="jdutechlabs/gboard_translator"
TOKEN="${GITHUB_TOKEN:-}"
if [ -z "$TOKEN" ]; then
  TOKEN=$(grep -rhoE 'ghp_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{20,}' /root/.git_env /root/.git-credentials 2>/dev/null | head -1)
fi
if [ -z "$TOKEN" ]; then echo "CI_WAIT: no token"; exit 2; fi
SHA=$(git -C ~/gboard_translator rev-parse HEAD)
for i in $(seq 1 20); do
  OUT=$(curl -s -H "Authorization: token $TOKEN" "https://api.github.com/repos/$REPO/actions/runs?head_sha=$SHA&per_page=1")
  RUN=$(printf '%s' "$OUT" | python3 -c "import sys,json; d=json.load(sys.stdin); r=d.get('workflow_runs',[]); print(r[0]['id'] if r else '')")
  if [ -n "$RUN" ]; then break; fi
  sleep 5
done
if [ -z "$RUN" ]; then echo "CI_WAIT: no run for $SHA"; exit 3; fi
for i in $(seq 1 120); do
  ST=$(curl -s -H "Authorization: token $TOKEN" "https://api.github.com/repos/$REPO/actions/runs/$RUN" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('status',''), d.get('conclusion',''))")
  STATUS=$(echo "$ST" | awk '{print $1}')
  CONC=$(echo "$ST" | awk '{print $2}')
  if [ "$STATUS" = "completed" ]; then
    echo "CI_WAIT: run $RUN status=completed conclusion=$CONC"
    if [ "$CONC" != "success" ]; then
      rm -rf /tmp/ci_logs /tmp/ci_logs.zip
      curl -sL -H "Authorization: token $TOKEN" "https://api.github.com/repos/$REPO/actions/runs/$RUN/logs" -o /tmp/ci_logs.zip
      mkdir -p /tmp/ci_logs && unzip -qo /tmp/ci_logs.zip -d /tmp/ci_logs 2>/dev/null || true
      echo "--- ERRORS ---"
      grep -rhiE "error:|e: |Unresolved reference|Execution failed|FAILED|No such file|Could not|compilation" /tmp/ci_logs 2>/dev/null | tail -60
      exit 1
    fi
    exit 0
  fi
  sleep 5
done
echo "CI_WAIT: timeout"
exit 4
