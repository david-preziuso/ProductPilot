#!/usr/bin/env bash
# Checks that guard-git.sh blocks what it should and allows the /ship flow's own commands.
set -u
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../../.." && pwd)"
fail=0
check() {
  local want="$1" cmd="$2" got
  printf '{"tool_name":"Bash","tool_input":{"command":%s}}' "$(jq -Rn --arg c "$cmd" '$c')" \
    | CLAUDE_PROJECT_DIR="$root" "$here/guard-git.sh" >/dev/null 2>&1
  got=$?
  if [ "$got" = "$want" ]; then echo "ok   ($got) $cmd"; else echo "FAIL (want $want, got $got) $cmd"; fail=1; fi
}
check 0 "git push -u origin pp/ENG-42-csv-export"
check 0 "gh pr create --draft --base main --head pp/ENG-42 --title x --body-file b.md"
check 0 "git push origin pp/maintenance-fix"
check 0 "mvn -B -ntp verify"
check 2 "git push origin main"
check 2 "git status && git push origin HEAD:main"
check 2 "git push origin HEAD:refs/heads/master"
check 2 "git push --force origin pp/x"
check 2 "cd x && git push -f"
check 2 "git push --delete origin pp/x"
check 2 "gh pr merge 7 --squash"
check 2 "gh pr ready 7"
exit $fail
