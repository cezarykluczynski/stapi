#!/bin/bash
# Opens a pull request with a correction of the ETL that Claude wrote: publish.sh RUN_ID NUMBER DIRECTORY
# DIRECTORY holds fix.json and fix.patch of a proven correction, see "Corrections" in etl/CLAUDE.md, and gets pull-request.json.
# Used on CodeBuild, see terraform/README.md. Needs git, curl, jq and openssl. This script may push to the repository, and the
# task that made the patch ran code written by Claude. So it checks the patch again, and never runs or builds anything from it.
# When started again, it goes on with the branch and the pull request that already exist.
set -euo pipefail
export LC_ALL=C.UTF-8

usage="Usage: publish.sh RUN_ID NUMBER DIRECTORY"
run_id=${1:?$usage}
number=${2:?$usage}
directory=$(cd "${3:?$usage}" && pwd)
: "${STAPI_GITHUB_APP_CLIENT_ID:?}" "${STAPI_GITHUB_APP_KEY:?}"
# texts that must not become public, one per line, for example the name of the bucket
private_texts=${STAPI_PRIVATE_TEXTS:-}
repository=${STAPI_GITHUB_REPOSITORY:-cezarykluczynski/stapi}
github_url=${STAPI_GITHUB_URL:-https://github.com}
api_url=${STAPI_GITHUB_API_URL:-https://api.github.com}
base_branch=master
max_patch_size=200000

# the same rules as in FixPathValidator
path_pattern='^(etl/src|model/src/main/java|model/src/test|util/src)(/[A-Za-z0-9_-]+)+\.(java|groovy|json|txt|xml|html)$'
forbidden_path_pattern='/step/(check|fix)/|/step-(check|fix)/|/StepSuccessParametersProvider'
secret_pattern='(AKIA|ASIA)[A-Z0-9]{16}|sk-ant-|gh[a-z]_[A-Za-z0-9]{20}|github_pat_|dckr_pat_|PRIVATE KEY'
# added lines worth a closer look before the merge; only a help for the reader, as it is easy to get around
risky_pattern='getenv|getProperty|Environment\b|ProcessBuilder|ProcessHandle|Runtime\b|\bexec\(|["\x27\]]\.execute\(|java\.(net|io|nio)\b|\bnew (File|URL|URI)\b|\b(Files|Path|Paths)\.|Socket|URLConnection|Http[A-Z]?[a-z]*Client|Rest(Template|Client)|WebClient|https?://|S3Client|awssdk|anthropic|[Cc]redential|[Pp]assword|[Ss]ecret|[Aa]pi_?[Kk]ey|@Value|\$\{[a-z]+[.-]|Class\.forName|ClassLoader|java\.lang\.(reflect|invoke)|\bset(Accessible|Property)\b|ScriptEngine|GroovyShell|\bEval\.|ObjectInputStream|Base64|JdbcTemplate|createNativeQuery|System\.(exit|load)|\\u+[0-9A-Fa-f]{4}|[\x{AD}\x{200B}-\x{200F}\x{202A}-\x{202E}\x{2060}-\x{206F}\x{FEFF}]'
max_risky_lines=40
email_pattern='[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}'

fail() {
  echo "$1" >&2
  exit 1
}

read_fix() {
  jq -er "$1" "$directory/fix.json"
}

[[ $run_id =~ ^[A-Za-z0-9-]+$ && $number =~ ^[0-9]+$ ]] || fail "$usage"
[[ $(read_fix .successful) == true ]] || fail "This correction was not proven."
commit=$(read_fix .commit)
step_name=$(read_fix .stepName)
step_order=$(read_fix .stepOrder)
[[ $commit =~ ^[0-9a-f]{40}$ && $step_name =~ ^[A-Z_]+$ && $step_order =~ ^[0-9]+$ ]] || fail "fix.json is not valid."
cause="the check of step $step_name"
[[ $(read_fix '.proof.stepFailed // false') != true ]] || cause="an error in step $step_name"
branch=etl-fix/$run_id-step-$step_order-$number
(($(wc -c < "$directory/fix.patch") <= max_patch_size)) || fail "The patch is too large."

temporary_directory=$(mktemp -d)
token=
cleanup() {
  [[ -z $token ]] || call_api DELETE /installation/token "$token" > /dev/null || true
  rm -rf "${temporary_directory:?}"
}
trap cleanup EXIT

# METHOD PATH TOKEN, and for POST the body on standard input; the token does not show up in the arguments of a process
call_api() {
  local response=$temporary_directory/response.json status
  local arguments=(--silent --show-error --max-time 60 --request "$1" --output "$response" --write-out '%{http_code}')
  [[ $1 != POST ]] || arguments+=(--data-binary @-)
  status=$(curl "${arguments[@]}" --header 'Accept: application/vnd.github+json' --header 'X-GitHub-Api-Version: 2022-11-28' \
    --header @<(echo "Authorization: Bearer $3") "$api_url$2")
  [[ $status == 2* ]] || { echo "GitHub answered $1 $2 with $status: $(jq -r '.message?' "$response" 2> /dev/null)" >&2; return 1; }
  [[ ! -s $response ]] || cat "$response"
}

echo "Checking the patch."
clone=$temporary_directory/stapi
git clone --quiet "$github_url/$repository.git" "$clone"
cd "$clone"
git merge-base --is-ancestor "$commit" "origin/$base_branch" || fail "Commit $commit is not in $base_branch."
git checkout --quiet -b "$branch" "$commit"
git apply --index --whitespace=nowarn "$directory/fix.patch"
changed_files=()
while IFS=' ' read -r -d '' old_mode new_mode _ _ status && IFS= read -r -d '' path; do
  [[ $status == [AM] && $new_mode == 100644 && $old_mode == :@(000000|100644) ]] || fail "$path is not a normal change of a file."
  [[ $path =~ $path_pattern && ! $path =~ $forbidden_path_pattern ]] || fail "$path cannot be changed."
  changed_files+=("$path")
done < <(git diff --cached --raw --no-renames --no-abbrev -z)
((${#changed_files[@]})) || fail "The patch changes nothing."
[[ $'\n'$(git diff --cached --numstat) != *$'\n-'* ]] || fail "The patch has binary files."
[[ $(printf '%s\n' "${changed_files[@]}" | sort) == "$(read_fix '.changedFiles[]' | sort)" ]] || fail "The patch and fix.json name different files."

# PATH:LINE and the text of each added line, with a tab in between; by the numbers in the hunk headers, as a line can look like a header
git diff --cached --unified=0 --no-renames --no-color --no-ext-diff | awk '
  added > 0 && /^\+/ { print path ":" line++ "\t" substr($0, 2); added--; next }
  removed > 0 && /^-/ { removed--; next }
  /^\+\+\+ b\// { path = substr($0, 7); sub(/\t$/, "", path) }
  /^@@ / {
    split(substr($2, 2), old, ","); split(substr($3, 2), new, ",")
    removed = old[2] == "" ? 1 : old[2]; line = new[1]; added = new[2] == "" ? 1 : new[2]
  }' > "$temporary_directory/added.txt"
grep -aP "\t.*($risky_pattern)" "$temporary_directory/added.txt" > "$temporary_directory/risky.txt" || [[ $? == 1 ]]
risky_count=$(wc -l < "$temporary_directory/risky.txt")
if ((risky_count)); then
  echo "Lines to look at closely: $risky_count."
  {
    echo "> [!WARNING]"
    echo "> $risky_count added lines may use the network, files, settings, keys or other programs, or hide something. After the merge, this code" \
      "runs with the keys of the ETL, so look at them closely."
    echo
    echo "~~~~text"
    # invisible characters are shown as their code
    head -n "$max_risky_lines" "$temporary_directory/risky.txt" | cut -c 1-300 | tr '\t' ' ' |
      perl -CS -pe 's/([\x{AD}\x{200B}-\x{200F}\x{202A}-\x{202E}\x{2060}-\x{206F}\x{FEFF}])/sprintf("<U+%04X>", ord($1))/ge'
    echo "~~~~"
    ((risky_count <= max_risky_lines)) || echo "The list has only the first $max_risky_lines."
    echo
  } > "$temporary_directory/body.md"
else
  : > "$temporary_directory/body.md"
fi

# shellcheck disable=SC2016 # not for the shell, but for jq
read_fix '
  def short: tostring | gsub("\\s+"; " ") | if length > 200 then .[:200] + "..." else . end;
  def show: "- \(.entityType) \(.name // .uid | short)"
    + (if .field then ", \(.field)" else "" end) + ": \(.kind)"
    + (if .oldValue != null or .newValue != null then ", from \(.oldValue | short) to \(.newValue | short)" else "" end);
  def list($title): if length == 0 then empty else "", "\($title), \(length) in total:", "", (.[:30][] | show) end;
  .description,
  "",
  "## Proof",
  "",
  if .proof.stepFailed then
    "The steps \(.proof.firstStep) to \(.stepName) ran twice: they failed without this change, and finished with it. Tests and static "
      + "checks of the changed modules passed. The check of the step runs after the merge, when the ETL goes on.",
    (.proof.otherChanges | list("Data of the step that is different from stapi.co, for example because the wiki was edited"))
  else
    "The steps \(.proof.firstStep) to \(.stepName) ran without and with this change, and all records were compared with stapi.co. "
      + "Differences corrected: \(.proof.correctedCount). Nothing was lost elsewhere. Tests and static checks of the changed modules passed.",
    (.proof.otherChanges | list("Other data that is different with this change"))
  end,
  (.proof.otherCorrections | list("Other differences that are gone with this change")),
  (if .notCorrected == [] then empty else "", "## Not corrected", "", (.notCorrected[] | "- \(.group): \(.reason | short)") end)
' >> "$temporary_directory/body.md"
((risky_count)) || cat >> "$temporary_directory/body.md" <<< "
A simple search for added lines that use the network, files, settings, keys or other programs found none. It does not replace reading the change."
cat >> "$temporary_directory/body.md" <<< "
---
Written by Claude after $cause stopped the ETL run $run_id ($(read_fix '"\(.requests) requests, \(.cost * 100 | round / 100) USD"')). The proof was made by a script, not by Claude."

title=$(read_fix '.title | gsub("\\s+"; " ") | .[:100]')
[[ $title =~ [A-Za-z] ]] || fail "The title is empty."

echo "Looking for texts that must not become public."
{ git diff --cached | grep '^+'; echo "$title"; cat "$temporary_directory/body.md"; } > "$temporary_directory/public.txt"
! grep -qaE "$secret_pattern" "$temporary_directory/public.txt" || fail "The change or its description looks like it has a key."
! grep -qaE "$email_pattern" "$temporary_directory/public.txt" || fail "The change or its description has an email address."
while IFS= read -r private_text; do
  [[ -z $private_text ]] || ! grep -qaiF -- "$private_text" "$temporary_directory/public.txt" || fail "The change or its description has a private text."
done <<< "$private_texts"

# Text written by Claude can repeat text of the wikis. It must not notify people, close issues or hide something.
no_break=$'\xe2\x80\x8b' # takes no space, but ends a name
make_harmless() {
  sed -E "s/@/@$no_break/g; s/#([0-9])/#$no_break\1/g; s/\b(GH-)([0-9])/\1$no_break\2/gI; s/(github\.com)\//\1$no_break\//gI; s/<!--/\&lt;!--/g"
}
title=$(make_harmless <<< "$title")
make_harmless < "$temporary_directory/body.md" > "$temporary_directory/harmless-body.md"

echo "Signing in to GitHub."
encode() {
  openssl base64 -A | tr '/+' '_-' | tr -d '='
}
now=$(date +%s)
unsigned="$(echo -n '{"alg":"RS256","typ":"JWT"}' | encode).$(jq -cnj --arg id "$STAPI_GITHUB_APP_CLIENT_ID" --argjson now "$now" \
  '{iat: ($now - 60), exp: ($now + 300), iss: $id}' | encode)"
app_token=$unsigned.$(echo -n "$unsigned" | openssl dgst -sha256 -sign <(echo "$STAPI_GITHUB_APP_KEY") | encode)
app_name="$(call_api GET /app "$app_token" | jq -er .slug)[bot]"
installation=$(call_api GET "/repos/$repository/installation" "$app_token" | jq -er .id)
# no more rights than needed, whatever the app has
token=$(jq -n --arg name "${repository#*/}" '{repositories: [$name], permissions: {contents: "write", pull_requests: "write"}}' |
  call_api POST "/app/installations/$installation/access_tokens" "$app_token" | jq -er .token)
app_user_id=$(call_api GET "/users/$(jq -rn --arg name "$app_name" '$name | @uri')" "$token" | jq -er .id)

git -c user.name="$app_name" -c user.email="$app_user_id+$app_name@users.noreply.github.com" commit --quiet --no-verify --message "$title

Written by Claude after $cause stopped an ETL run.

Co-Authored-By: Claude <noreply@anthropic.com>"

if git fetch --quiet origin "refs/heads/$branch" 2> /dev/null; then
  [[ $(git rev-parse 'FETCH_HEAD^{tree}') == $(git rev-parse 'HEAD^{tree}') ]] || fail "Branch $branch exists with another change."
  echo "Branch $branch already exists."
else
  # shellcheck disable=SC2016 # expanded by the shell that git starts, to keep the token out of the arguments
  STAPI_PUSH_TOKEN=$token git -c credential.helper= \
    -c credential.helper='!f() { echo username=x-access-token; echo "password=$STAPI_PUSH_TOKEN"; }; f' \
    push --quiet origin "HEAD:refs/heads/$branch"
  echo "Pushed $branch."
fi

pull_request=$(call_api GET "/repos/$repository/pulls?state=all&head=${repository%/*}:$branch" "$token" | jq -c '.[0] // empty')
if [[ -z $pull_request ]]; then
  pull_request=$(jq -n --arg title "$title" --arg head "$branch" --arg base "$base_branch" --rawfile body "$temporary_directory/harmless-body.md" \
    '{title: $title, head: $head, base: $base, body: $body[:60000]}' | call_api POST "/repos/$repository/pulls" "$token")
fi
jq --arg branch "$branch" --argjson risky "$risky_count" '{number, url: .html_url, branch: $branch, linesToCheck: $risky}' <<< "$pull_request" > "$directory/pull-request.json"
echo "Pull request: $(jq -r .url "$directory/pull-request.json")"
