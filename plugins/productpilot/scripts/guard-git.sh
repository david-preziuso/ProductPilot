#!/usr/bin/env bash
# Blocks git and gh commands that would change main, merge a pull request, or
# rewrite shared history. People merge; agents stop at a draft pull request.
# Only active inside the ProductPilot repository, so the plugin never gets in the
# way in other projects. Exit code 2 tells Claude Code to block the command.
set -u

project="${CLAUDE_PROJECT_DIR:-$PWD}"
grep -qs '"productpilot-tools"' "$project/.claude-plugin/marketplace.json" || exit 0

input="$(cat)"
if command -v jq >/dev/null 2>&1; then
  cmd="$(printf '%s' "$input" | jq -r '.tool_input.command // empty')"
else
  cmd="$input"
fi
[ -n "$cmd" ] || exit 0

block() {
  echo "Blocked by the ProductPilot plugin: $1 Open or update a draft pull request instead; a person merges it." >&2
  exit 2
}

# Look at each command in a chain separately.
while IFS= read -r part; do
  part="$(printf '%s' "$part" | sed -E 's/^[[:space:]]+//')"
  case "$part" in
    "gh pr merge"*) block "agents don't merge pull requests." ;;
    "gh pr ready"*) block "pull requests stay drafts until a person marks them ready." ;;
  esac
  if printf '%s' "$part" | grep -Eq '^git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push\b'; then
    printf '%s' "$part" | grep -Eq '(^|[[:space:]])(--force|-f|--force-with-lease[^[:space:]]*|--mirror|--delete|-d)([[:space:]]|$)' \
      && block "force pushes and remote deletes aren't allowed."
    printf '%s' "$part" | grep -Eq '(^|[[:space:]:+])(refs/heads/)?(main|master)([[:space:]]|$)' \
      && block "agents don't push to main."
    # A bare 'git push' pushes the current branch; refuse it when that is main.
    branch="$(git -C "$project" rev-parse --abbrev-ref HEAD 2>/dev/null || true)"
    if printf '%s' "$part" | grep -Eq '^git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push([[:space:]]+(-u|--set-upstream|origin))*[[:space:]]*$' \
       && { [ "$branch" = main ] || [ "$branch" = master ]; }; then
      block "the current branch is $branch."
    fi
  fi
done < <(printf '%s\n' "$cmd" | sed -E 's/(&&|\|\||;|\|)/\n/g')

exit 0
